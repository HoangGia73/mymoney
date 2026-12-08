package com.mymoney.app.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mymoney.app.data.local.database.MyMoneyDatabase
import com.mymoney.app.data.local.seed.DatabaseSeed
import com.mymoney.app.data.repository.AccountRepository
import com.mymoney.app.data.repository.FinancialRepository
import com.mymoney.app.domain.account.AccountDraft
import com.mymoney.app.domain.account.AccountError
import com.mymoney.app.domain.account.AccountManagementUseCase
import com.mymoney.app.domain.account.AccountResult
import com.mymoney.app.domain.finance.FinancialEngine
import com.mymoney.app.domain.finance.FinancialError
import com.mymoney.app.domain.finance.FinancialResult
import com.mymoney.app.domain.model.AccountType
import com.mymoney.app.domain.model.CategoryType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class AccountManagementTest {
  private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
  private val now = Instant.parse("2026-12-02T04:00:00Z")
  private val clock = Clock.fixed(now, ZoneOffset.UTC)
  private val opened = LocalDate.of(2026, 12, 1)
  private val salary = DatabaseSeed.accountId("salary")
  private val cash = DatabaseSeed.accountId("cash")
  private val incomeCategory = DatabaseSeed.categoryId(CategoryType.INCOME, "salary")
  private val expenseCategory = DatabaseSeed.categoryId(CategoryType.EXPENSE, "food")
  private lateinit var db: MyMoneyDatabase
  private lateinit var engine: FinancialEngine
  private lateinit var useCase: AccountManagementUseCase

  @Before
  fun setUp() {
    db = MyMoneyDatabase.configure(Room.inMemoryDatabaseBuilder(context, MyMoneyDatabase::class.java)).build()
    val financialRepository = FinancialRepository(db)
    engine = FinancialEngine(financialRepository, clock)
    useCase = AccountManagementUseCase(AccountRepository(db), engine, clock)
    runBlocking { DatabaseSeed.apply(db, now) }
  }

  @After
  fun tearDown() = db.close()

  @Test
  fun setupIsAtomicPersistentAndDoesNotCreateIncome() = runBlocking {
    val balances = defaultBalances(salaryAmount = 1_500L)
    assertEquals(AccountResult.Success(Unit), useCase.setupDefaultAccounts(balances, opened))
    assertTrue(checkNotNull(db.appState().get()).accountSetupComplete)
    assertEquals(1_500L, checkNotNull(db.accounts().findById(salary)).openingBalance)
    assertEquals(0, db.transactions().countAll())
    assertEquals(0L, (engine.getCycleTotals() as FinancialResult.Success).value.income)
    assertEquals(true, useCase.observeSetupComplete().first())

    assertEquals(AccountError.SETUP_ALREADY_COMPLETE, (useCase.setupDefaultAccounts(defaultBalances(), opened) as AccountResult.Failure).error)
    assertEquals(1_500L, checkNotNull(db.accounts().findById(salary)).openingBalance)
  }

  @Test
  fun setupAcceptsAllZeroAndRejectsNegativeOrOverflowWithoutPartialWrites() = runBlocking {
    val negative = defaultBalances().toMutableMap().also { it[salary] = -1L }
    assertEquals(AccountError.INVALID_OPENING_BALANCE, (useCase.setupDefaultAccounts(negative, opened) as AccountResult.Failure).error)
    assertFalse(checkNotNull(db.appState().get()).accountSetupComplete)

    val overflow = defaultBalances().toMutableMap().also {
      it[salary] = Long.MAX_VALUE
      it[cash] = 1L
    }
    assertEquals(AccountError.AMOUNT_OVERFLOW, (useCase.setupDefaultAccounts(overflow, opened) as AccountResult.Failure).error)
    assertTrue(db.accounts().listAll().all { it.openingBalance == 0L })

    assertEquals(AccountResult.Success(Unit), useCase.setupDefaultAccounts(defaultBalances(), opened))
  }

  @Test
  fun addEditOrderArchiveRestoreAndWalletFlowUseRealBalances() = runBlocking {
    useCase.setupDefaultAccounts(defaultBalances(), opened)
    val draft = AccountDraft("Quỹ dự phòng", "Tiết kiệm", AccountType.SAVINGS, 250L, opened, "savings", 0xFF442B56.toInt())
    val added = (useCase.addAccount(draft) as AccountResult.Success).value
    assertEquals(250L, (useCase.observeWallet().first() as AccountResult.Success).value.totalAssets)

    val edited = draft.copy(name = "Quỹ khẩn cấp", color = 0xFF104437.toInt(), icon = "bank", openingBalance = 300L)
    assertEquals(AccountResult.Success(Unit), useCase.updateAccount(added, edited))
    assertEquals(300L, (engine.getBalance(added) as FinancialResult.Success).value)
    assertEquals(AccountResult.Success(Unit), useCase.move(added, -1))
    assertTrue(db.accounts().listActive().indexOfFirst { it.id == added } < db.accounts().listActive().lastIndex)

    assertEquals(AccountError.NON_ZERO_BALANCE, (useCase.archive(added) as AccountResult.Failure).error)
    assertEquals(AccountResult.Success(Unit), useCase.archive(cash))
    assertFalse(checkNotNull(db.accounts().findById(cash)).isActive)
    assertEquals(AccountResult.Success(Unit), useCase.restore(cash))
    assertTrue(checkNotNull(db.accounts().findById(cash)).isActive)
  }

  @Test
  fun historyLocksOpeningBalanceAndArchivedAccountRejectsNewPosting() = runBlocking {
    useCase.setupDefaultAccounts(defaultBalances(), opened)
    val occurred = Instant.parse("2026-12-01T05:00:00Z")
    assertTrue(engine.recordIncome(UUID.randomUUID(), cash, incomeCategory, 100L, occurred) is FinancialResult.Success)
    assertTrue(engine.recordExpense(UUID.randomUUID(), cash, expenseCategory, 100L, occurred.plusMillis(1)) is FinancialResult.Success)
    val cashAccount = checkNotNull(db.accounts().findById(cash))
    val draft = AccountDraft(cashAccount.name, null, cashAccount.type, 1L, opened, cashAccount.icon, cashAccount.color)
    assertEquals(AccountError.ACCOUNT_HAS_HISTORY, (useCase.updateAccount(cash, draft) as AccountResult.Failure).error)

    assertEquals(AccountResult.Success(Unit), useCase.archive(cash))
    assertEquals(2, db.ledger().countForAccount(cash))
    val rejected = engine.recordIncome(UUID.randomUUID(), cash, incomeCategory, 10L, occurred.plusMillis(2))
    assertEquals(FinancialError.ACCOUNT_INACTIVE, (rejected as FinancialResult.Failure).error)
  }

  private fun defaultBalances(salaryAmount: Long = 0L) = mapOf(
    DatabaseSeed.accountId("salary") to salaryAmount,
    DatabaseSeed.accountId("savings") to 0L,
    DatabaseSeed.accountId("spending") to 0L,
    DatabaseSeed.accountId("cash") to 0L,
  )
}
