package com.mymoney.app.data.local

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mymoney.app.data.local.database.MyMoneyDatabase
import com.mymoney.app.data.local.database.insertTransactionWithEntries
import com.mymoney.app.data.local.entity.LedgerEntryEntity
import com.mymoney.app.data.local.entity.TransactionEntity
import com.mymoney.app.data.local.seed.DatabaseSeed
import com.mymoney.app.data.repository.FinancialRepository
import com.mymoney.app.domain.finance.CycleTotals
import com.mymoney.app.domain.finance.FinancialEngine
import com.mymoney.app.domain.finance.FinancialError
import com.mymoney.app.domain.finance.FinancialError.*
import com.mymoney.app.domain.finance.FinancialResult
import com.mymoney.app.domain.model.CategoryType
import com.mymoney.app.domain.model.LedgerDirection
import com.mymoney.app.model.TransactionType
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class FinancialEngineTest {
  private val context = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
  private val opened = Instant.parse("2026-11-01T00:00:00Z")
  private val start = Instant.parse("2026-12-09T17:00:00Z")
  private val end = Instant.parse("2027-01-09T17:00:00Z")
  private val now = Instant.parse("2027-01-20T00:00:00Z")
  private val salary = DatabaseSeed.accountId("salary")
  private val cash = DatabaseSeed.accountId("cash")
  private val savings = DatabaseSeed.accountId("savings")
  private val pay = DatabaseSeed.categoryId(CategoryType.INCOME, "salary")
  private val food = DatabaseSeed.categoryId(CategoryType.EXPENSE, "food")
  private lateinit var db: MyMoneyDatabase
  private lateinit var engine: FinancialEngine

  @Before
  fun setUp() {
    db = MyMoneyDatabase.configure(Room.inMemoryDatabaseBuilder(context, MyMoneyDatabase::class.java)).build()
    engine = engineFor(db)
    runBlocking { DatabaseSeed.apply(db, opened) }
  }

  @After
  fun tearDown() {
    db.close()
  }

  @Test
  fun zeroAndPositiveOpeningsReconcileWithCurrentAndHistoricalBalances() = runBlocking {
    assertBalance(salary, 0L)
    opening(salary, 100L)
    opening(cash, 40L)
    val credit = success(income(70L))
    val debit = success(expense(20L, at = start.plusSeconds(1)))

    assertEquals(0L, success(engine.getBalanceAt(salary, opened.minusMillis(1))))
    assertEquals(100L, success(engine.getBalanceAt(salary, opened)))
    assertEquals(100L, success(engine.getBalanceAt(salary, start.minusMillis(1))))
    assertEquals(170L, success(engine.getBalanceAt(salary, start)))
    assertEquals(150L, success(engine.getBalanceAt(salary, start.plusSeconds(1))))
    assertBalance(salary, 150L)
    assertBalance(cash, 40L)
    assertEquals(190L, success(engine.getTotalAssets()))
    assertPosting(credit.operationId, TransactionType.INCOME, listOf(salary to LedgerDirection.IN), 70L)
    assertPosting(debit.operationId, TransactionType.EXPENSE, listOf(salary to LedgerDirection.OUT), 20L)
    assertCounts(2, 2)
  }

  @Test
  fun incomeRejectsInvalidAmountAccountCategoryAndDateWithoutWriting() = runBlocking {
    assertError(INVALID_AMOUNT, income(0L))
    assertError(INVALID_AMOUNT, income(-1L))
    assertError(ACCOUNT_NOT_FOUND, income(1L, account = "unknown"))
    val cashAccount = checkNotNull(db.accounts().findById(cash))
    db.accounts().update(cashAccount.copy(isActive = false))
    assertError(ACCOUNT_INACTIVE, income(1L, account = cash))
    assertError(CATEGORY_TYPE_MISMATCH, income(1L, category = food))
    assertError(INVALID_CATEGORY, income(1L, category = "unknown"))
    val category = checkNotNull(db.categories().findById(pay))
    db.categories().update(category.copy(isActive = false))
    assertError(INVALID_CATEGORY, income(1L))
    assertError(INVALID_TRANSACTION_DATE, income(1L, at = now.plusMillis(1)))
    assertError(INVALID_TRANSACTION_DATE, income(1L, at = start.plusNanos(1)))
    assertError(INVALID_TRANSACTION_DATE, income(1L, at = Instant.MIN))
    assertError(BEFORE_ACCOUNT_OPENING, income(1L, at = opened.minusMillis(1)))
    assertBalance(salary, 0L)
    assertCounts(0, 0)
  }

  @Test
  fun incomeRejectsAccountAndTotalAssetOverflow() = runBlocking {
    opening(salary, Long.MAX_VALUE - 1L)
    assertError(AMOUNT_OVERFLOW, income(2L))
    assertError(AMOUNT_OVERFLOW, income(2L, account = cash))
    assertBalance(salary, Long.MAX_VALUE - 1L)
    assertBalance(cash, 0L)
    assertCounts(0, 0)

    success(income(1L, account = cash))
    assertEquals(Long.MAX_VALUE, success(engine.getTotalAssets()))
    assertCounts(1, 1)
  }

  @Test
  fun expenseCanUseAllFundsButRejectsOneDongOverAndZeroBalance() = runBlocking {
    opening(salary, 100L)
    success(expense(40L))
    assertBalance(salary, 60L)
    assertError(INSUFFICIENT_BALANCE, expense(61L))
    success(expense(60L))
    assertBalance(salary, 0L)
    assertError(INSUFFICIENT_BALANCE, expense(1L))
    assertCounts(2, 2)
  }

  @Test
  fun backdatedExpenseAndTransferCannotCreateAnIntermediateDeficit() = runBlocking {
    opening(salary, 100L)
    success(expense(80L, at = start.plusSeconds(10)))
    success(income(100L, at = start.plusSeconds(20)))

    assertError(HISTORICAL_NEGATIVE_BALANCE, expense(30L, at = start.plusSeconds(5)))
    assertError(HISTORICAL_NEGATIVE_BALANCE, transfer(30L, at = start.plusSeconds(5)))
    assertEquals(20L, success(engine.getBalanceAt(salary, start.plusSeconds(10))))
    assertBalance(salary, 120L)
    assertBalance(cash, 0L)
    assertCounts(2, 2)
  }

  @Test
  fun equalTimestampsAppendInBookingOrderDespiteReverseUuidOrder() = runBlocking {
    val creditId = UUID.fromString("ffffffff-ffff-4fff-8fff-ffffffffffff")
    val debitId = UUID.fromString("00000000-0000-4000-8000-000000000000")
    success(income(100L, id = creditId))
    success(expense(100L, id = debitId))

    val credit = checkNotNull(db.transactions().findById(creditId.toString()))
    val debit = checkNotNull(db.transactions().findById(debitId.toString()))
    assertEquals(credit.occurredAt, debit.occurredAt)
    assertTrue(debit.createdAt > credit.createdAt)
    assertEquals(0L, success(engine.getBalanceAt(salary, start)))
    assertCounts(2, 2)
  }

  @Test
  fun transfersUseTwoLegsAndPreserveAssetsAndCycleIncomeAndExpense() = runBlocking {
    opening(salary, 100L)
    opening(cash, 20L)
    success(income(40L))
    success(expense(10L))
    val window = engine.cycles.containing(start)
    assertEquals(CycleTotals(40L, 10L), success(engine.getCycleTotals(window)))
    assertEquals(150L, success(engine.getTotalAssets()))

    val first = success(transfer(30L))
    assertBalance(salary, 100L)
    assertBalance(cash, 50L)
    val all = success(transfer(100L))
    assertBalance(salary, 0L)
    assertBalance(cash, 150L)
    assertEquals(150L, success(engine.getTotalAssets()))
    assertEquals(CycleTotals(40L, 10L), success(engine.getCycleTotals(window)))
    val legs = listOf(salary to LedgerDirection.OUT, cash to LedgerDirection.IN)
    assertPosting(first.operationId, TransactionType.TRANSFER, legs, 30L)
    assertPosting(all.operationId, TransactionType.TRANSFER, legs, 100L)
    assertNull(db.transactions().findById(all.operationId.toString())?.categoryId)
    assertCounts(4, 6)
  }

  @Test
  fun editTransferKeepsIdentityAndReplaysBothAccounts() = runBlocking {
    opening(salary, 10_000_000L)
    opening(cash, 2_000_000L)
    val posted = success(transfer(3_000_000L))
    val original = checkNotNull(db.transactions().findById(posted.operationId.toString()))
    val edited = success(engine.editTransfer(original.id, original.updatedAt, salary, cash, 4_000_000L, start, "QA"))
    assertTrue(edited.updatedAt > original.updatedAt)
    assertEquals(original.createdAt, db.transactions().findById(original.id)?.createdAt)
    assertBalance(salary, 6_000_000L)
    assertBalance(cash, 6_000_000L)
    assertEquals(12_000_000L, success(engine.getTotalAssets()))
    assertPosting(posted.operationId, TransactionType.TRANSFER, listOf(salary to LedgerDirection.OUT, cash to LedgerDirection.IN), 4_000_000L)
    assertError(STALE_TRANSACTION, engine.editTransfer(original.id, original.updatedAt, salary, cash, 1L, start))
  }

  @Test
  fun deleteTransferRestoresBalancesAndTombstoneRejectsChangedRetry() = runBlocking {
    opening(salary, 100L)
    opening(cash, 20L)
    val posted = success(transfer(30L))
    val header = checkNotNull(db.transactions().findById(posted.operationId.toString()))
    success(engine.deleteTransfer(header.id, header.updatedAt))
    assertBalance(salary, 100L)
    assertBalance(cash, 20L)
    assertCounts(0, 0)
    assertEquals(posted, success(transfer(30L, id = posted.operationId)))
    assertCounts(0, 0)
    assertError(DUPLICATE_OPERATION_CONFLICT, transfer(31L, id = posted.operationId))
  }

  @Test
  fun deletingTransferRejectsHistoricalDeficitDespitePositiveCurrentBalance() = runBlocking {
    opening(salary, 5_000_000L)
    val posted = success(transfer(2_000_000L, at = start.plusSeconds(1)))
    success(engine.recordExpense(UUID.randomUUID(), cash, food, 1_500_000L, start.plusSeconds(2)))
    success(engine.recordIncome(UUID.randomUUID(), cash, pay, 3_000_000L, start.plusSeconds(3)))
    val header = checkNotNull(db.transactions().findById(posted.operationId.toString()))
    assertError(HISTORICAL_NEGATIVE_BALANCE, engine.deleteTransfer(header.id, header.updatedAt))
    assertBalance(cash, 3_500_000L)
    assertCounts(3, 4)
  }

  @Test
  fun transferHistoryShowsOneRowAndSearchesBothAccounts() = runBlocking {
    opening(salary, 100L)
    success(transfer(50L, note = "test"))
    val rows = db.transactions().observeHistory(null, null, null, null, null, "").first()
    assertEquals(1, rows.size)
    assertEquals(salary, rows.single().accountId)
    assertEquals(cash, rows.single().destinationId)
    assertEquals(1, db.transactions().observeHistory("TRANSFER", cash, null, null, null, "Tiền mặt").first().size)
  }

  @Test
  fun editTransferCanMoveBothAccountsAndRejectIntermediateDeficit() = runBlocking {
    opening(salary, 100L)
    opening(savings, 80L)
    val posted = success(transfer(40L, at = start.plusSeconds(1)))
    success(engine.recordExpense(UUID.randomUUID(), cash, food, 30L, start.plusSeconds(2)))
    val original = checkNotNull(db.transactions().findById(posted.operationId.toString()))
    assertError(HISTORICAL_NEGATIVE_BALANCE,
      engine.editTransfer(original.id, original.updatedAt, savings, cash, 20L, start.plusSeconds(1)))
    assertBalance(salary, 60L)
    assertBalance(cash, 10L)
    val edited = success(engine.editTransfer(original.id, original.updatedAt, savings, cash, 40L, start.plusSeconds(1)))
    assertTrue(edited.updatedAt > original.updatedAt)
    assertBalance(salary, 100L)
    assertBalance(savings, 40L)
    assertBalance(cash, 10L)
  }

  @Test
  fun concurrentTransferAndExpenseCannotSpendSameFunds() = runBlocking {
    opening(salary, 100L)
    val gate = CompletableDeferred<Unit>()
    val transfer = async(Dispatchers.Default) { gate.await(); transfer(70L) }
    val expense = async(Dispatchers.Default) { gate.await(); expense(70L) }
    gate.complete(Unit)
    val results = listOf(transfer.await(), expense.await())
    assertEquals(1, results.count { it is FinancialResult.Success })
    assertEquals(1, results.count { it == FinancialResult.Failure(INSUFFICIENT_BALANCE) })
    assertBalance(salary, 30L)
  }

  @Test
  fun staleDeleteAndEditOfTransferAreRejected() = runBlocking {
    opening(salary, 100L)
    val posted = success(transfer(40L))
    val original = checkNotNull(db.transactions().findById(posted.operationId.toString()))
    success(engine.editTransfer(original.id, original.updatedAt, salary, cash, 30L, start))
    assertError(STALE_TRANSACTION, engine.deleteTransfer(original.id, original.updatedAt))
    assertError(STALE_TRANSACTION, engine.editTransfer(original.id, original.updatedAt, salary, cash, 20L, start))
    assertBalance(salary, 70L)
    assertBalance(cash, 30L)
  }

  @Test
  fun transferRejectsSameAccountInsufficientFundsAndInvalidDestination() = runBlocking {
    opening(salary, 100L)
    assertError(SAME_ACCOUNT_TRANSFER, transfer(100L, destination = salary))
    assertError(INSUFFICIENT_BALANCE, transfer(101L))
    assertError(ACCOUNT_NOT_FOUND, transfer(10L, destination = "missing"))
    val cashAccount = checkNotNull(db.accounts().findById(cash))
    db.accounts().update(cashAccount.copy(openingAt = start.plusMillis(1)))
    assertError(BEFORE_ACCOUNT_OPENING, transfer(10L))
    db.accounts().update(cashAccount.copy(isActive = false))
    assertError(ACCOUNT_INACTIVE, transfer(10L))
    assertBalance(salary, 100L)
    assertBalance(cash, 0L)
    assertCounts(0, 0)
  }

  @Test
  fun transferRejectsHistoricalOverflowOnDestinationEvenWhenCurrentBalanceWouldFit() = runBlocking {
    opening(cash, Long.MAX_VALUE - 1L)
    success(expense(2L, account = cash, at = start.plusSeconds(10)))
    success(income(2L))

    assertError(AMOUNT_OVERFLOW, transfer(2L, at = start.plusSeconds(5)))
    assertBalance(salary, 2L)
    assertBalance(cash, Long.MAX_VALUE - 3L)
    assertCounts(2, 2)
  }

  @Test
  fun failingSecondTransferLegRollsBackTheHeaderAndDebitThroughTheEngine() = runBlocking {
    opening(salary, 100L)
    withContext(Dispatchers.IO) {
      db.openHelper.writableDatabase.execSQL(
        """
        CREATE TRIGGER reject_test_credit BEFORE INSERT ON ledger_entries
        WHEN NEW.direction = 'IN' BEGIN SELECT RAISE(ABORT, 'test credit failure'); END
        """.trimIndent(),
      )
    }
    val id = UUID.randomUUID()
    assertError(DATABASE_ERROR, transfer(60L, id = id))
    assertNull(db.transactions().findById(id.toString()))
    assertTrue(db.ledger().listForTransaction(id.toString()).isEmpty())
    assertBalance(salary, 100L)
    assertBalance(cash, 0L)
    assertCounts(0, 0)
  }

  @Test
  fun concurrentExpensesCannotBothSpendTheSameFunds() = runBlocking {
    opening(salary, 100L)
    val gate = CompletableDeferred<Unit>()
    val first = async(Dispatchers.Default) { gate.await(); expense(70L) }
    val second = async(Dispatchers.Default) { gate.await(); expense(70L) }
    gate.complete(Unit)

    val results = listOf(first.await(), second.await())
    assertEquals(1, results.count { it is FinancialResult.Success })
    assertEquals(1, results.count { it == FinancialResult.Failure(INSUFFICIENT_BALANCE) })
    assertBalance(salary, 30L)
    assertCounts(1, 1)
  }

  @Test
  fun simultaneousRetriesReturnOneReceiptAndRejectChangedPayloads() = runBlocking {
    val id = UUID.randomUUID()
    val gate = CompletableDeferred<Unit>()
    val first = async(Dispatchers.Default) { gate.await(); income(50L, id = id, note = "test") }
    val retry = async(Dispatchers.Default) { gate.await(); income(50L, id = id, note = "test") }
    gate.complete(Unit)
    val recorded = first.await()
    assertEquals(success(recorded), success(retry.await()))
    assertError(DUPLICATE_OPERATION_CONFLICT, income(0L, id = id, note = "test"))
    assertError(DUPLICATE_OPERATION_CONFLICT, income(50L, id = id, note = "changed"))
    assertError(DUPLICATE_OPERATION_CONFLICT, income(50L, id = id, note = "test", account = cash))
    assertError(DUPLICATE_OPERATION_CONFLICT, income(50L, id = id, note = "test", at = start.plusMillis(1)))
    assertError(DUPLICATE_OPERATION_CONFLICT, expense(50L, id = id))
    assertCounts(1, 1)

    success(income(50L, note = "test"))
    val account = checkNotNull(db.accounts().findById(salary))
    db.accounts().update(account.copy(isActive = false))
    assertEquals(recorded, income(50L, id = id, note = "test"))
    assertBalance(salary, 100L)
    assertCounts(2, 2)
  }

  @Test
  fun operationIdIsDurableAcrossDatabaseReopen() = runBlocking {
    val file = "mymoney-engine-test-${UUID.randomUUID()}.db"
    fun open() = MyMoneyDatabase.configure(Room.databaseBuilder(context, MyMoneyDatabase::class.java, file)).build()
    val id = UUID.randomUUID()
    try {
      val initial = open()
      val receipt = try {
        DatabaseSeed.apply(initial, opened)
        success(engineFor(initial).recordIncome(id, salary, pay, 150L, start))
      } finally {
        initial.close()
      }

      val reopened = open()
      try {
        val reloaded = engineFor(reopened)
        assertEquals(receipt, success(reloaded.recordIncome(id, salary, pay, 150L, start)))
        assertEquals(150L, success(reloaded.getBalance(salary)))
        assertEquals(1, reopened.transactions().listInRange(opened, now).size)
        assertEquals(1, reopened.ledger().listTimeline().size)
      } finally {
        reopened.close()
      }
    } finally {
      context.deleteDatabase(file)
    }
    Unit
  }

  @Test
  fun cycleTotalsExcludeOpeningTransfersAndExclusiveEnd() = runBlocking {
    opening(salary, 100L)
    success(income(1L, at = start.minusMillis(1)))
    success(income(10L))
    success(expense(20L, at = end.minusMillis(1)))
    success(transfer(30L, at = end.minusMillis(1)))
    success(income(100L, at = end))

    val totals = success(engine.getCycleTotals(engine.cycles.previous()))
    assertEquals(CycleTotals(10L, 20L), totals)
    assertEquals(-10L, totals.net)
    assertEquals(CycleTotals(100L, 0L), success(engine.getCycleTotals()))
    assertEquals(CycleTotals(0L, 0L), success(engine.getCycleTotals(engine.cycles.next())))
    assertEquals(191L, success(engine.getTotalAssets()))
    assertCounts(5, 6)
  }

  @Test
  fun cycleOverflowIsRejectedAndLifetimeTurnoverDoesNotOverflowBalance() = runBlocking {
    success(income(Long.MAX_VALUE))
    success(expense(Long.MAX_VALUE))
    assertError(AMOUNT_OVERFLOW, income(1L))
    assertCounts(2, 2)

    success(income(1L, at = end))
    assertBalance(salary, 1L)
    assertEquals(CycleTotals(Long.MAX_VALUE, Long.MAX_VALUE), success(engine.getCycleTotals(engine.cycles.previous())))
    assertEquals(CycleTotals(1L, 0L), success(engine.getCycleTotals()))
    assertCounts(3, 3)
  }

  @Test
  fun invalidPersistedBalancesAndIncompleteHeadersReturnIntegrityErrorWithoutRepair() = runBlocking {
    val debit = TransactionEntity(
      type = TransactionType.EXPENSE, amount = 1L, categoryId = food,
      occurredAt = start, createdAt = start, updatedAt = start,
    )
    db.insertTransactionWithEntries(
      debit, listOf(LedgerEntryEntity(transactionId = debit.id, accountId = salary, direction = LedgerDirection.OUT, amount = 1L, createdAt = start)),
    )
    assertError(DATA_INTEGRITY_ERROR, engine.getBalance(salary))
    assertError(DATA_INTEGRITY_ERROR, engine.getTotalAssets())
    assertError(DATA_INTEGRITY_ERROR, income(1L))
    assertCounts(1, 1)

    val header = debit.copy(id = UUID.randomUUID().toString(), type = TransactionType.INCOME, categoryId = pay)
    db.transactions().insert(header)
    assertError(DATA_INTEGRITY_ERROR, engine.getCycleTotals(engine.cycles.previous()))
    assertCounts(2, 1)
  }

  @Test
  fun storedAggregateOverflowReturnsIntegrityErrorRatherThanWrapping() = runBlocking {
    opening(salary, Long.MAX_VALUE)
    opening(cash, 1L)
    assertError(DATA_INTEGRITY_ERROR, engine.getTotalAssets())
    assertBalance(salary, Long.MAX_VALUE)
    assertBalance(cash, 1L)
    assertCounts(0, 0)
  }

  @Test
  fun editExpenseReplaysHistoryMovesAccountAndRejectsStaleUpdate() = runBlocking {
    opening(salary, 1_000L)
    opening(cash, 500L)
    val posted = success(expense(300L))
    val original = checkNotNull(db.transactions().findById(posted.operationId.toString()))

    val edited = success(
      engine.editTransaction(original.id, original.updatedAt, cash, food, 200L, start.plusSeconds(1), "đã sửa"),
    )
    assertTrue(edited.updatedAt > original.updatedAt)
    assertBalance(salary, 1_000L)
    assertBalance(cash, 300L)
    val stored = checkNotNull(db.transactions().findById(original.id))
    assertEquals("đã sửa", stored.note)
    assertEquals(200L, stored.amount)
    assertEquals(cash, db.ledger().listForTransaction(original.id).single().accountId)
    assertError(STALE_TRANSACTION, engine.editTransaction(original.id, original.updatedAt, cash, food, 100L, start, null))
    assertCounts(1, 1)
  }

  @Test
  fun editAndDeleteRejectHistoriesThatWouldBecomeNegative() = runBlocking {
    opening(salary, 100L)
    val income = success(income(100L, at = start.plusSeconds(1)))
    val expense = success(expense(150L, at = start.plusSeconds(2)))
    val incomeHeader = checkNotNull(db.transactions().findById(income.operationId.toString()))
    val expenseHeader = checkNotNull(db.transactions().findById(expense.operationId.toString()))

    assertError(
      HISTORICAL_NEGATIVE_BALANCE,
      engine.editTransaction(expenseHeader.id, expenseHeader.updatedAt, salary, food, 150L, start.minusSeconds(1), null),
    )
    assertError(HISTORICAL_NEGATIVE_BALANCE, engine.deleteTransaction(incomeHeader.id, incomeHeader.updatedAt))
    assertBalance(salary, 50L)
    assertCounts(2, 2)
  }

  @Test
  fun deleteExpenseIsAtomicAndDeletedOperationRetryDoesNotResurrectIt() = runBlocking {
    opening(salary, 100L)
    val id = UUID.randomUUID()
    success(expense(40L, id = id))
    val header = checkNotNull(db.transactions().findById(id.toString()))
    success(engine.deleteTransaction(header.id, header.updatedAt))

    assertBalance(salary, 100L)
    assertNull(db.transactions().findById(header.id))
    assertTrue(db.ledger().listForTransaction(header.id).isEmpty())
    assertEquals(id, success(expense(40L, id = id)).operationId)
    assertNull(db.transactions().findById(header.id))
    assertError(DUPLICATE_OPERATION_CONFLICT, expense(41L, id = id))
    assertCounts(0, 0)
  }

  @Test
  fun adjustmentChangesAssetsButNotCycleTotalsAndRejectsArchivedAccount() = runBlocking {
    opening(salary, 100L)
    val raised = success(engine.adjustBalance(UUID.randomUUID(), salary, 250L, "Đối chiếu sao kê"))
    assertEquals(150L, raised.difference)
    assertBalance(salary, 250L)
    assertEquals(CycleTotals(0L, 0L), success(engine.getCycleTotals()))
    val lowered = success(engine.adjustBalance(UUID.randomUUID(), salary, 0L, "Kiểm kê"))
    assertEquals(-250L, lowered.difference)
    assertBalance(salary, 0L)
    assertEquals(null, success(engine.adjustBalance(UUID.randomUUID(), salary, 0L, "Đã khớp")).transactionId)

    val account = checkNotNull(db.accounts().findById(salary))
    db.accounts().update(account.copy(isActive = false))
    assertError(ACCOUNT_INACTIVE, engine.adjustBalance(UUID.randomUUID(), salary, 1L, "Không hợp lệ"))
    assertCounts(2, 2)
  }

  @Test
  fun failedLedgerReplacementRollsBackHeaderAndOriginalEntry() = runBlocking {
    opening(salary, 100L)
    val posted = success(expense(20L))
    val original = checkNotNull(db.transactions().findById(posted.operationId.toString()))
    withContext(Dispatchers.IO) {
      db.openHelper.writableDatabase.execSQL(
        """
        CREATE TRIGGER reject_test_edit BEFORE INSERT ON ledger_entries
        WHEN NEW.transaction_id = '${original.id}' BEGIN SELECT RAISE(ABORT, 'test edit failure'); END
        """.trimIndent(),
      )
    }
    assertError(DATABASE_ERROR, engine.editTransaction(original.id, original.updatedAt, salary, food, 10L, start, "fail"))
    assertEquals(original, db.transactions().findById(original.id))
    assertEquals(20L, db.ledger().listForTransaction(original.id).single().amount)
    assertBalance(salary, 80L)
  }

  @Test
  fun historyQueryCombinesTypeAccountCategoryRangeAndSearchFilters() = runBlocking {
    opening(salary, 100L)
    success(income(50L, note = "Lương tháng"))
    success(expense(20L, at = start.plusSeconds(1)))
    success(income(10L, account = cash, at = start.plusSeconds(2), note = "Thưởng"))

    val rows = db.transactions().observeHistory(
      type = TransactionType.INCOME.name,
      accountId = salary,
      categoryId = pay,
      startMillis = start.toEpochMilli(),
      endMillis = start.plusSeconds(2).toEpochMilli(),
      search = "Lương",
    ).first()
    assertEquals(1, rows.size)
    assertEquals("Lương tháng", rows.single().note)
    assertEquals(salary, rows.single().accountId)
  }

  private fun engineFor(database: MyMoneyDatabase) = FinancialEngine(FinancialRepository(database), Clock.fixed(now, ZoneOffset.UTC))

  private suspend fun opening(accountId: String, amount: Long) {
    val account = checkNotNull(db.accounts().findById(accountId))
    db.accounts().update(account.copy(openingBalance = amount))
  }

  private suspend fun income(
    amount: Long, id: UUID = UUID.randomUUID(), account: String = salary,
    category: String = pay, at: Instant = start, note: String? = null,
  ) = engine.recordIncome(id, account, category, amount, at, note)

  private suspend fun expense(amount: Long, id: UUID = UUID.randomUUID(), account: String = salary, at: Instant = start) =
    engine.recordExpense(id, account, food, amount, at)

  private suspend fun transfer(amount: Long, id: UUID = UUID.randomUUID(), destination: String = cash, at: Instant = start, note: String? = null) =
    engine.transfer(id, salary, destination, amount, at, note)

  private suspend fun assertBalance(accountId: String, expected: Long) {
    assertEquals(FinancialResult.Success(expected), engine.getBalance(accountId))
  }

  private suspend fun assertCounts(transactions: Int, legs: Int) {
    assertEquals(transactions, db.transactions().listInRange(opened, now.plusMillis(1)).size)
    assertEquals(legs, db.ledger().listTimeline().size)
  }

  private suspend fun assertPosting(id: UUID, type: TransactionType, directions: List<Pair<String, LedgerDirection>>, amount: Long) {
    val header = checkNotNull(db.transactions().findById(id.toString()))
    val entries = db.ledger().listForTransaction(header.id)
    assertEquals(type, header.type)
    assertEquals(amount, header.amount)
    assertEquals(directions, entries.map { it.accountId to it.direction })
    assertTrue(entries.all { it.amount == amount })
  }

  private fun assertError(error: FinancialError, result: FinancialResult<*>) {
    assertEquals(FinancialResult.Failure(error), result)
  }

  private fun <T> success(result: FinancialResult<T>): T =
    (result as? FinancialResult.Success)?.value ?: error("Expected success, got $result")
}
