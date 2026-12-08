package com.mymoney.app.data.local

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mymoney.app.data.local.database.MyMoneyDatabase
import com.mymoney.app.data.local.seed.DatabaseSeed
import com.mymoney.app.data.repository.AccountRepository
import com.mymoney.app.data.repository.FinancialRepository
import com.mymoney.app.data.repository.TransactionRepository
import com.mymoney.app.domain.account.AccountManagementUseCase
import com.mymoney.app.domain.account.AccountResult
import com.mymoney.app.domain.finance.FinancialEngine
import com.mymoney.app.domain.finance.FinancialOverview
import com.mymoney.app.domain.finance.FinancialResult
import com.mymoney.app.domain.model.CategoryType
import com.mymoney.app.domain.transaction.TransactionManagementUseCase
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FinancialOverviewIntegrationTest {
  private val context = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
  private val opened = Instant.parse("2026-11-10T00:00:00Z")
  private val occurredAt = Instant.parse("2026-11-15T00:00:00Z")
  private val now = Instant.parse("2026-11-20T00:00:00Z")
  private val salary = DatabaseSeed.accountId("salary")
  private val savings = DatabaseSeed.accountId("savings")
  private val spending = DatabaseSeed.accountId("spending")
  private val cash = DatabaseSeed.accountId("cash")
  private val incomeCategory = DatabaseSeed.categoryId(CategoryType.INCOME, "salary")
  private val expenseCategory = DatabaseSeed.categoryId(CategoryType.EXPENSE, "food")
  private lateinit var db: MyMoneyDatabase
  private lateinit var engine: FinancialEngine
  private lateinit var accounts: AccountManagementUseCase
  private lateinit var transactions: TransactionManagementUseCase

  @Before fun setUp() = runBlocking {
    db = MyMoneyDatabase.configure(Room.inMemoryDatabaseBuilder(context, MyMoneyDatabase::class.java)).build()
    DatabaseSeed.apply(db, opened)
    engine = FinancialEngine(FinancialRepository(db), Clock.fixed(now, ZoneOffset.UTC))
    accounts = AccountManagementUseCase(AccountRepository(db), engine, Clock.fixed(now, ZoneOffset.UTC))
    transactions = TransactionManagementUseCase(TransactionRepository(db), engine)
    mapOf(salary to 10_000_000L, savings to 20_000_000L, spending to 2_000_000L, cash to 500_000L).forEach { (id, amount) ->
      val account = checkNotNull(db.accounts().findById(id))
      db.accounts().update(account.copy(openingBalance = amount, openingAt = opened))
    }
  }

  @After fun tearDown() { db.close() }

  @Test fun eightStepOverviewReconcilesWithWalletAccountAndEditor() = runBlocking {
    assertStep(32_500_000L, 10_000_000L, 20_000_000L, 0L, 0L, 0, 0)

    val incomeId = UUID.randomUUID()
    success(engine.recordIncome(incomeId, salary, incomeCategory, 5_000_000L, occurredAt))
    assertStep(37_500_000L, 15_000_000L, 20_000_000L, 5_000_000L, 0L, 1, 1)

    val expenseId = UUID.randomUUID()
    success(engine.recordExpense(expenseId, salary, expenseCategory, 500_000L, occurredAt.plusMillis(1)))
    assertStep(37_000_000L, 14_500_000L, 20_000_000L, 5_000_000L, 500_000L, 2, 2)

    val transferId = UUID.randomUUID()
    success(engine.transfer(transferId, salary, savings, 2_000_000L, occurredAt.plusMillis(2)))
    assertStep(37_000_000L, 12_500_000L, 22_000_000L, 5_000_000L, 500_000L, 3, 4)

    val originalExpense = checkNotNull(db.transactions().findById(expenseId.toString()))
    success(engine.editTransaction(originalExpense.id, originalExpense.updatedAt, salary, expenseCategory,
      800_000L, originalExpense.occurredAt))
    assertStep(36_700_000L, 12_200_000L, 22_000_000L, 5_000_000L, 800_000L, 3, 4)

    val transfer = checkNotNull(db.transactions().findById(transferId.toString()))
    success(engine.deleteTransfer(transfer.id, transfer.updatedAt))
    assertStep(36_700_000L, 14_200_000L, 20_000_000L, 5_000_000L, 800_000L, 2, 2)

    val editedExpense = checkNotNull(db.transactions().findById(expenseId.toString()))
    success(engine.deleteTransaction(editedExpense.id, editedExpense.updatedAt))
    assertStep(37_500_000L, 15_000_000L, 20_000_000L, 5_000_000L, 0L, 1, 1)

    val income = checkNotNull(db.transactions().findById(incomeId.toString()))
    success(engine.deleteTransaction(income.id, income.updatedAt))
    assertStep(32_500_000L, 10_000_000L, 20_000_000L, 0L, 0L, 0, 0)
  }

  private suspend fun assertStep(
    total: Long, salaryBalance: Long, savingsBalance: Long,
    income: Long, expense: Long, headers: Int, legs: Int,
  ) {
    val overview = success(engine.getOverview())
    assertEquals(total, overview.totalAssets)
    assertEquals(salaryBalance, overview.accounts.single { it.id == salary }.balance)
    assertEquals(savingsBalance, overview.accounts.single { it.id == savings }.balance)
    assertEquals(income, overview.income)
    assertEquals(expense, overview.expense)
    assertEquals(Math.subtractExact(income, expense), overview.net)
    assertEquals(expense, overview.expensesByCategory.fold(0L) { sum, item -> Math.addExact(sum, item.amount) })
    assertEquals(minOf(headers, 5), overview.recentTransactions.size)
    assertEquals(headers, db.transactions().countAll())
    assertEquals(legs, db.ledger().listTimeline().size)
    val wallet = (accounts.observeWallet().first() as AccountResult.Success).value
    assertEquals(total, wallet.totalAssets)
    assertEquals(salaryBalance, wallet.accounts.single { it.id == salary }.balance)
    val detail = (accounts.observeDetail(salary).first() as AccountResult.Success).value
    assertEquals(salaryBalance, detail.account.balance)
    val editor = success(transactions.observeEditorData().first())
    assertEquals(salaryBalance, editor.accounts.single { it.id == salary }.balance)
    assertEquals(total, editor.totalAssets)
  }

  private fun <T> success(result: FinancialResult<T>): T =
    (result as? FinancialResult.Success)?.value ?: error("Expected success: $result")
}
