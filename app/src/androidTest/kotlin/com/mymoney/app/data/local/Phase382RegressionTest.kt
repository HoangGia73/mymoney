package com.mymoney.app.data.local

import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.platform.app.InstrumentationRegistry
import com.mymoney.app.data.local.dao.TransactionRecord
import com.mymoney.app.data.local.database.MyMoneyDatabase
import com.mymoney.app.data.local.entity.LedgerEntryEntity
import com.mymoney.app.data.local.entity.TransactionEntity
import com.mymoney.app.data.local.seed.DatabaseSeed
import com.mymoney.app.data.repository.AccountRepository
import com.mymoney.app.data.repository.FinancialRepository
import com.mymoney.app.domain.account.*
import com.mymoney.app.domain.finance.*
import com.mymoney.app.domain.model.*
import com.mymoney.app.model.TransactionType
import com.mymoney.app.ui.account.AccountDetailViewModel
import com.mymoney.app.ui.overview.OverviewViewModel
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.junit.*
import org.junit.Assert.*
import java.time.*
import java.util.UUID

class Phase382RegressionTest {
  private val context = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
  private val at = Instant.parse("2026-12-09T17:00:00Z")
  private val clock = Clock.fixed(at.plusSeconds(86400), ZoneOffset.UTC)
  private val salary = DatabaseSeed.accountId("salary")
  private val cash = DatabaseSeed.accountId("cash")
  private val pay = DatabaseSeed.categoryId(CategoryType.INCOME, "salary")
  private val food = DatabaseSeed.categoryId(CategoryType.EXPENSE, "food")
  private lateinit var db: MyMoneyDatabase
  private lateinit var engine: FinancialEngine
  private lateinit var accounts: AccountManagementUseCase

  @Before fun open() {
    db = MyMoneyDatabase.configure(Room.inMemoryDatabaseBuilder(context, MyMoneyDatabase::class.java)).build()
    engine = FinancialEngine(FinancialRepository(db), clock)
    accounts = AccountManagementUseCase(AccountRepository(db), engine, clock)
    runBlocking { DatabaseSeed.apply(db, at.minusSeconds(86400)) }
  }

  @After fun close() = db.close()

  private fun <T> ok(value: FinancialResult<T>) = (value as FinancialResult.Success).value

  private suspend fun pages(limit: Int): List<String> {
    val ids = mutableListOf<String>()
    var cursor: TransactionRecord? = null
    do {
      val rows = db.transactions().observeHistory(null, null, null, null, null, "", limit,
        cursor?.occurredAt?.toEpochMilli() ?: Long.MAX_VALUE,
        cursor?.createdAt?.toEpochMilli() ?: Long.MAX_VALUE, cursor?.id).first()
      ids.addAll(rows.map { it.id })
      assertEquals(ids.size, ids.distinct().size)
      cursor = rows.lastOrNull()
    } while (rows.size == limit)
    return ids
  }

  private suspend fun tied(count: Int) = db.withTransaction {
    repeat(count) { i ->
      val id = UUID(0, i.toLong()).toString()
      db.transactions().insert(TransactionEntity(id, TransactionType.INCOME, 2, pay, at, createdAt = at, updatedAt = at))
      db.ledger().insertAll(listOf(LedgerEntryEntity(transactionId = id, accountId = salary,
        direction = LedgerDirection.IN, amount = 2, createdAt = at)))
    }
  }

  @Test fun emptySingleAndExactEnd() = runBlocking {
    assertTrue(pages(1).isEmpty())
    assertTrue((accounts.observeDetail(salary).first() as AccountResult.Success).value.canEditFinancialFields)
    tied(1)
    assertEquals(listOf(UUID(0, 0).toString()), pages(1))
    assertEquals(2L, ok(engine.getOverview()).totalAssets)
  }

  @Test fun equalKeysTransfersAndMutationsMatchFullOracle() = runBlocking {
    tied(8)
    suspend fun compare() {
      val expected = db.transactions().listAllChronological().asReversed().map { it.id }
      assertEquals(expected, pages(3))
      assertEquals(expected.take(5), ok(engine.getOverview()).recentTransactions.map { it.id })
    }
    compare()
    val transfer = ok(engine.transfer(UUID.randomUUID(), salary, cash, 3, at)).operationId.toString()
    compare()
    val filtered = db.transactions().observeHistory("TRANSFER", cash, null, at.toEpochMilli(),
      at.toEpochMilli() + 1, db.accounts().findById(salary)!!.name).first().single()
    assertEquals(transfer, filtered.id)
    assertEquals(cash, filtered.destinationId)
    assertEquals(salary, filtered.accountId)
    val credit = ok(engine.recordIncome(UUID.randomUUID(), salary, pay, 4, at.plusMillis(1))).operationId.toString()
    compare()
    val edited = ok(engine.editTransaction(credit, db.transactions().findById(credit)!!.updatedAt,
      salary, pay, 7, at.minusMillis(1)))
    compare()
    assertEquals(16L, ok(engine.getOverview()).income)
    ok(engine.deleteTransaction(credit, edited.updatedAt))
    compare()
    assertEquals(16L, ok(engine.getOverview()).totalAssets)
  }

  @Test fun partialAccountPagesIncludeWholeCycleAndBothTransferDirections() = runBlocking {
    tied(501)
    ok(engine.transfer(UUID.randomUUID(), salary, cash, 5, at))
    ok(engine.recordExpense(UUID.randomUUID(), salary, food, 3, at))
    val expected = db.transactions().listAllChronological().asReversed().map { it.id }
    val ids = mutableListOf<String>()
    var cursor: HistoryCursor? = null
    for (size in listOf(250, 250, 3)) {
      val detail = (accounts.observeDetail(salary, cursor).first() as AccountResult.Success).value
      assertEquals(size, detail.history.size)
      assertEquals(1002L, detail.incomeInCycle)
      assertEquals(3L, detail.expenseInCycle)
      assertEquals(994L, detail.account.balance)
      assertFalse(detail.canEditFinancialFields)
      ids.addAll(detail.history.map { it.id })
      cursor = detail.next
    }
    assertNull(cursor)
    assertEquals(expected, ids)
    val other = (accounts.observeDetail(cash).first() as AccountResult.Success).value
    assertEquals(0L, other.incomeInCycle)
    assertEquals(db.accounts().findById(salary)!!.name, other.history.single().counterpartyName)
  }

  @Test fun invalidationRestartsPageAndRefreshesSharedOverview() = runBlocking {
    tied(251)
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    try {
      withTimeout(15000) {
        val vm = AccountDetailViewModel(salary, accounts, scope)
        val view = OverviewViewModel(engine, scope)
        val job = launch { vm.detail.collect() }
        val states = vm.detail.filterIsInstance<AccountResult.Success<AccountDetail>>().map { it.value }
        val first = states.first()
        vm.next(first.next!!)
        states.first { it.hasPrevious && it.history.size == 1 }
        ok(engine.recordIncome(UUID.randomUUID(), salary, pay, 9, at))
        states.first { !it.hasPrevious && it.incomeInCycle == 511L }
        val selected = view.selected.filterIsInstance<FinancialResult.Success<FinancialOverview>>()
        val fresh = selected.first { it.value.income == 511L }
        assertEquals(fresh, view.current.value)
        view.select(1)
        assertEquals(0L, selected.first { it.value.window != fresh.value.window }.value.income)
        job.cancelAndJoin()
      }
    } finally { scope.cancel() }
  }

  @Test fun consistentConcurrentSnapshotsAndExactBounds() = runBlocking {
    val writer = launch(Dispatchers.Default) {
      repeat(20) { ok(engine.recordIncome(UUID.randomUUID(), salary, pay, 1, at)) }
    }
    repeat(20) {
      val snapshot = ok(engine.getOverview())
      assertEquals(snapshot.income, snapshot.totalAssets)
      assertEquals(snapshot.totalAssets, snapshot.accounts.sumOf { it.balance })
      val detail = (accounts.observeDetail(salary).first() as AccountResult.Success).value
      assertEquals(detail.account.balance, detail.history.size.toLong())
      assertEquals(detail.account.balance, detail.incomeInCycle)
    }
    writer.join()
    assertEquals(20L, ok(engine.getOverview(FinancialWindow(at, at.plusNanos(1)))).income)
    assertEquals(0L, ok(engine.getOverview(FinancialWindow(at.plusNanos(1), at.plusMillis(1)))).income)
  }

  @Test fun appendOverflowAndBackdatedDeficitRemainAtomic() = runBlocking {
    ok(engine.recordIncome(UUID.randomUUID(), salary, pay, Long.MAX_VALUE, at))
    assertEquals(FinancialResult.Failure(FinancialError.AMOUNT_OVERFLOW),
      engine.recordIncome(UUID.randomUUID(), salary, pay, 1, at))
    assertEquals(FinancialResult.Failure(FinancialError.HISTORICAL_NEGATIVE_BALANCE),
      engine.recordExpense(UUID.randomUUID(), salary, food, 1, at.minusMillis(1)))
    assertEquals(1, db.transactions().countAll())
    assertEquals(Long.MAX_VALUE, ok(engine.getOverview()).income)
  }
}
