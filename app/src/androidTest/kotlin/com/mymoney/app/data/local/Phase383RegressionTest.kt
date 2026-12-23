package com.mymoney.app.data.local

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.mymoney.app.data.local.database.MyMoneyDatabase
import com.mymoney.app.data.local.seed.DatabaseSeed
import com.mymoney.app.data.repository.*
import com.mymoney.app.domain.account.*
import com.mymoney.app.domain.finance.*
import com.mymoney.app.domain.model.CategoryType
import com.mymoney.app.domain.transaction.*
import com.mymoney.app.model.TransactionType
import com.mymoney.app.model.VietnameseLocale
import com.mymoney.app.model.asVnd
import com.mymoney.app.ui.account.AccountDetailViewModel
import com.mymoney.app.ui.overview.OverviewViewModel
import com.mymoney.app.ui.transaction.TransactionEditorViewModel
import com.mymoney.app.ui.transaction.TransactionHistoryViewModel
import java.text.NumberFormat
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.junit.*
import org.junit.Assert.*

class Phase383RegressionTest {
  private val context = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
  private val salary = DatabaseSeed.accountId("salary")
  private val cash = DatabaseSeed.accountId("cash")
  private val pay = DatabaseSeed.categoryId(CategoryType.INCOME, "salary")
  private val food = DatabaseSeed.categoryId(CategoryType.EXPENSE, "food")
  private lateinit var db: MyMoneyDatabase
  private lateinit var engine: FinancialEngine
  private lateinit var at: Instant
  private lateinit var overview: OverviewViewModel
  private lateinit var accounts: AccountManagementUseCase
  private lateinit var transactions: TransactionManagementUseCase

  @Before fun open() {
    db = MyMoneyDatabase.configure(Room.inMemoryDatabaseBuilder(context, MyMoneyDatabase::class.java)).build()
    engine = FinancialEngine(FinancialRepository(db))
    at = engine.cycles.current().startInclusive
    runBlocking { DatabaseSeed.apply(db, at.minusSeconds(86400)) }
    overview = OverviewViewModel(engine, scope)
    accounts = AccountManagementUseCase(AccountRepository(db), engine, sharedOverview = overview.current)
    transactions = TransactionManagementUseCase(TransactionRepository(db), engine, overview.current)
  }

  @After fun close() {
    runBlocking { scope.coroutineContext.job.cancelAndJoin() }
    db.close()
  }

  private fun <T> ok(result: FinancialResult<T>) = (result as FinancialResult.Success).value

  private suspend fun checkScreens(expected: Long, source: Long, target: Long, income: Long, expense: Long) {
    val current = overview.current.filterIsInstance<FinancialResult.Success<FinancialOverview>>()
      .first { result -> result.value.totalAssets == expected && result.value.accounts.single { it.id == salary }.balance == source }.value
    assertEquals(income, current.income)
    assertEquals(expense, current.expense)
    val wallet = (accounts.observeWallet().first() as AccountResult.Success).value
    val editor = ok(transactions.observeEditorData().first())
    assertEquals(expected, wallet.totalAssets)
    assertEquals(expected, editor.totalAssets)
    for ((id, amount) in mapOf(salary to source, cash to target)) {
      assertEquals(amount, current.accounts.single { it.id == id }.balance)
      assertEquals(amount, wallet.accounts.single { it.id == id }.balance)
      assertEquals(amount, editor.accounts.single { it.id == id }.balance)
      assertEquals(amount, (accounts.observeDetail(id).first() as AccountResult.Success).value.account.balance)
    }
  }

  @Test fun successfulAndFailedCommandsInvalidateConsistently() = runBlocking {
    withTimeout(30000) {
      checkScreens(0,0,0,0,0)
      val id = UUID.randomUUID()
      ok(engine.recordIncome(id,salary,pay,50,at))
      checkScreens(50,50,0,50,0)
      val edited = ok(engine.editTransaction(id.toString(),db.transactions().findById(id.toString())!!.updatedAt,
        salary,pay,70,at))
      checkScreens(70,70,0,70,0)
      val transfer = UUID.randomUUID()
      ok(engine.transfer(transfer,salary,cash,20,at))
      checkScreens(70,50,20,70,0)
      assertEquals(FinancialResult.Failure(FinancialError.INSUFFICIENT_BALANCE),
        engine.recordExpense(UUID.randomUUID(),salary,food,51,at))
      checkScreens(70,50,20,70,0)
      ok(transactions.delete(transfer.toString(),db.transactions().findById(transfer.toString())!!.updatedAt))
      checkScreens(70,70,0,70,0)
      ok(transactions.delete(id.toString(),edited.updatedAt))
      checkScreens(0,0,0,0,0)
    }
  }

  @Test fun repeatedPagesAndWritesRestartAtFreshBoundary() = runBlocking {
    withTimeout(30000) {
      Phase383PageRecovery.seed(db,at,501)
      val vm = AccountDetailViewModel(salary, accounts, scope)
      val stream = vm.detail.filterIsInstance<AccountResult.Success<AccountDetail>>().map { it.value }
      val observer = launch { vm.detail.collect() }
      val first = stream.first()
      repeat(20) { vm.next(first.next!!) }
      val second = stream.first { it.pageStart == first.next }
      assertEquals(250,second.history.size)
      repeat(20) { vm.next(second.next!!) }
      val third = stream.first { it.pageStart == second.next }
      assertEquals(1,third.history.size)
      assertEquals(501,(first.history+second.history+third.history).distinctBy { it.id }.size)
      vm.previous()
      assertEquals(second, stream.first { it.pageStart == first.next })
      val id = UUID.randomUUID()
      ok(engine.transfer(id, salary, cash, 1, at))
      val refreshed = stream.first { !it.hasPrevious && it.account.balance == 500L }
      assertEquals(id.toString(),refreshed.history.first().id)
      assertEquals(501L,refreshed.incomeInCycle)
      vm.next(refreshed.next!!)
      stream.first { it.hasPrevious }
      val edit = ok(engine.editTransfer(id.toString(),db.transactions().findById(id.toString())!!.updatedAt,
        salary,cash,2,at))
      val changed = stream.first { !it.hasPrevious && it.account.balance == 499L }
      vm.next(changed.next!!)
      stream.first { it.hasPrevious }
      ok(engine.deleteTransfer(id.toString(),edit.updatedAt))
      val latest = stream.first { !it.hasPrevious && it.account.balance == 501L }
      assertEquals(first,latest)
      observer.cancelAndJoin()
    }
  }

  @Test fun obsoleteSearchCannotReplaceNewFilter() = runBlocking {
    withTimeout(20000) {
      Phase383PageRecovery.seed(db,at,550)
      val vm = TransactionHistoryViewModel(transactions,scope)
      val all = TransactionFilter(period=HistoryPeriod.ALL)
      val collector = launch { vm.history.collect() }
      vm.updateFilter(all)
      vm.history.first { it is FinancialResult.Success && it.value.sumOf { day -> day.entries.size } == 250 }
      repeat(50) { vm.updateFilter(all.copy(search="fixture-$it")); yield() }
      vm.updateFilter(all.copy(search="fixture-548",accountId=salary,type=TransactionType.INCOME))
      val hits = vm.history.filterIsInstance<FinancialResult.Success<List<com.mymoney.app.ui.transaction.HistoryDay>>>()
      hits.first { it.value.singleOrNull()?.entries?.singleOrNull()?.note == "fixture-548" }
      ok(engine.recordIncome(UUID.randomUUID(),salary,pay,3,at,"fixture-548 new"))
      val result = hits.first { it.value.singleOrNull()?.entries?.size == 2 }
      assertEquals(listOf("fixture-548 new","fixture-548"),result.value.single().entries.map { it.note })
      vm.updateFilter(all.copy(search="fixture-548",type=TransactionType.EXPENSE))
      hits.first { it.value.isEmpty() }
      collector.cancelAndJoin()
    }
  }

  @Test fun concurrentEditorRequestsAndReadersUseOneOperationId() = runBlocking {
    withTimeout(30000) {
      val editor = TransactionEditorViewModel(transactions,scope)
      val key = UUID.randomUUID().toString()
      val draft = TransactionDraft(TransactionType.INCOME, 100, salary, pay, at, "once")
      val gate = CompletableDeferred<Unit>()
      val calls = List(10) { async(Dispatchers.IO) { gate.await(); ok(editor.create(key,draft)) } }
      val readers = List(10) { async(Dispatchers.Default) {
        gate.await()
        val detail = (accounts.observeDetail(salary).first() as AccountResult.Success).value
        assertEquals(detail.history.sumOf { it.amount },detail.account.balance)
        assertEquals(detail.account.balance,detail.incomeInCycle)
      } }
      gate.complete(Unit)
      assertEquals(1,calls.awaitAll().distinct().size)
      readers.awaitAll()
      assertEquals(1,db.transactions().countAll())
      checkScreens(100,100,0,100,0)
    }
  }

  @Test fun vndFormatterRemainsExactAcrossThreads() = runBlocking {
    val amounts = listOf(0L,1L,123456789L,Long.MAX_VALUE,Long.MIN_VALUE)
    val reference = amounts.map { NumberFormat.getCurrencyInstance(VietnameseLocale).format(it) }
    coroutineScope {
      repeat(8) { launch(Dispatchers.Default) { repeat(50) { assertEquals(reference,amounts.map { it.asVnd() }) } } }
    }
  }
}
