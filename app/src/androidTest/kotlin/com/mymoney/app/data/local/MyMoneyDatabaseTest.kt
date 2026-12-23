package com.mymoney.app.data.local

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mymoney.app.data.local.dao.LedgerTotals
import com.mymoney.app.data.local.database.MyMoneyDatabase
import com.mymoney.app.data.local.database.insertTransactionWithEntries
import com.mymoney.app.data.local.entity.LedgerEntryEntity
import com.mymoney.app.data.local.entity.TransactionEntity
import com.mymoney.app.data.local.seed.DatabaseSeed
import com.mymoney.app.data.repository.FinancialRepository
import com.mymoney.app.domain.finance.FinancialEngine
import com.mymoney.app.domain.finance.FinancialResult
import com.mymoney.app.domain.model.AccountType
import com.mymoney.app.domain.model.CategoryType
import com.mymoney.app.domain.model.FinancialWindow
import com.mymoney.app.domain.model.LedgerDirection
import com.mymoney.app.domain.model.TransactionSource
import com.mymoney.app.model.TransactionType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class MyMoneyDatabaseTest {
  private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
  private val opened = Instant.parse("2026-10-01T00:00:00Z")
  private val cycleStart = Instant.parse("2026-11-09T17:00:00Z")
  private val salary = DatabaseSeed.accountId("salary")
  private val cash = DatabaseSeed.accountId("cash")
  private val food = DatabaseSeed.categoryId(CategoryType.EXPENSE, "food")
  private val pay = DatabaseSeed.categoryId(CategoryType.INCOME, "salary")
  private lateinit var db: MyMoneyDatabase
  private lateinit var engine: FinancialEngine

  @Before
  fun setUp() {
    db = MyMoneyDatabase.configure(Room.inMemoryDatabaseBuilder(context, MyMoneyDatabase::class.java)).build()
    engine = FinancialEngine(FinancialRepository(db))
    runBlocking { DatabaseSeed.apply(db, opened) }
  }

  @After
  fun tearDown() {
    db.close()
  }

  @Test
  fun opensWithFourZeroBalanceAccountsAndVietnameseCategoriesOnly() = runBlocking {
    val accounts = db.accounts().observeAll().first()
    assertEquals(listOf("Techcombank", "Techcombank tích lũy", "Vietcombank", "Tiền mặt"), accounts.map { it.name })
    assertEquals(listOf(AccountType.BANK, AccountType.SAVINGS, AccountType.BANK, AccountType.CASH), accounts.map { it.type })
    assertTrue(accounts.all { it.openingAt == opened && it.openingBalance == 0L })
    val balances = (engine.observeBalances().first() as FinancialResult.Success).value
    assertEquals(listOf(0L, 0L, 0L, 0L), balances.byAccount.values.toList())
    assertEquals(LedgerTotals(0L, 0L), db.ledger().totalsForAccount(salary))
    assertTrue(db.transactions().observeInRange(opened, cycleStart).first().isEmpty())

    val expenses = db.categories().observeByType(CategoryType.EXPENSE).first()
    val income = db.categories().observeByType(CategoryType.INCOME).first()
    assertEquals(
      listOf("Ăn uống", "Cà phê", "Di chuyển", "Mua sắm", "Hóa đơn", "Giải trí", "Sức khỏe", "Giáo dục", "Gia đình", "Khác"),
      expenses.map { it.name },
    )
    assertEquals(listOf("Lương", "Thưởng", "Thu nhập phụ", "Lãi tiết kiệm", "Khác"), income.map { it.name })
    assertEquals(15, (expenses + income).map { it.id }.toSet().size)
  }

  @Test
  fun repeatedSeedPreservesEditedAndInactiveRows() = runBlocking {
    val account = checkNotNull(db.accounts().findById(salary)).copy(name = "Tài khoản chính", isActive = false)
    val category = checkNotNull(db.categories().findById(food)).copy(name = "Thực phẩm", isActive = false)
    db.accounts().update(account)
    db.categories().update(category)

    DatabaseSeed.apply(db, cycleStart)
    DatabaseSeed.apply(db, cycleStart.plusSeconds(1))

    assertEquals(account, db.accounts().findById(salary))
    assertEquals(category, db.categories().findById(food))
    assertEquals(4, db.accounts().observeAll().first().size)
    assertEquals(10, db.categories().observeByType(CategoryType.EXPENSE).first().size)
    assertEquals(5, db.categories().observeByType(CategoryType.INCOME).first().size)
  }

  @Test
  fun foreignKeysRejectOrphansAndPreserveReferencedMetadata() = runBlocking {
    val income = postIncome()
    val entry = db.ledger().observeForTransaction(income.id).first().single()
    expectConstraint { execute("DELETE FROM accounts WHERE id = ?", salary) }
    expectConstraint { execute("DELETE FROM categories WHERE id = ?", pay) }
    expectConstraint { db.ledger().insertAll(listOf(entry.copy(id = "orphan", transactionId = "missing"))) }
    expectConstraint { db.transactions().insert(income.copy(id = "orphan", categoryId = "missing")) }

    execute("DELETE FROM transactions WHERE id = ?", income.id)

    assertNull(db.transactions().findById(income.id))
    assertNull(db.ledger().findById(entry.id))
    assertEquals(FinancialResult.Success(0L), engine.getBalance(salary))
  }

  @Test
  fun transactionUuidAndExternalReferenceAreUniqueWithoutDeduplicatingManualAmounts() = runBlocking {
    val first = postIncome()
    val second = postIncome()
    assertFalse(first.id == second.id)
    expectConstraint { db.insertTransactionWithEntries(first, listOf(leg(first, salary, LedgerDirection.IN))) }

    val notification = header(TransactionType.INCOME).copy(
      source = TransactionSource.BANK_NOTIFICATION, externalReference = "test-reference",
    )
    db.insertTransactionWithEntries(notification, listOf(leg(notification, salary, LedgerDirection.IN)))
    val duplicate = notification.copy(id = UUID.randomUUID().toString())
    expectConstraint { db.insertTransactionWithEntries(duplicate, listOf(leg(duplicate, salary, LedgerDirection.IN))) }
    val manual = duplicate.copy(source = TransactionSource.MANUAL)
    db.insertTransactionWithEntries(manual, listOf(leg(manual, salary, LedgerDirection.IN)))

    assertEquals(notification, db.transactions().findByExternalReference(notification.source, "test-reference"))
    assertEquals(manual, db.transactions().findByExternalReference(manual.source, "test-reference"))
    assertEquals(4, db.transactions().observeForAccount(salary).first().size)
  }

  @Test
  fun databaseRejectsInvalidAmountsCategoriesAndLedgerDirections() = runBlocking {
    val account = checkNotNull(db.accounts().findById(salary))
    val income = header(TransactionType.INCOME)
    val transfer = header(TransactionType.TRANSFER)
    expectConstraint { db.accounts().update(account.copy(openingBalance = -1L)) }
    expectConstraint { db.transactions().insert(income.copy(amount = 0L)) }
    expectConstraint { db.transactions().insert(income.copy(amount = -1L)) }
    expectConstraint { db.transactions().insert(income.copy(categoryId = null)) }
    expectConstraint { db.transactions().insert(income.copy(categoryId = food)) }
    expectConstraint { db.transactions().insert(transfer.copy(categoryId = pay)) }

    val entry = leg(income, salary, LedgerDirection.IN)
    db.insertTransactionWithEntries(income, listOf(entry))
    expectConstraint { execute("UPDATE ledger_entries SET amount = 0 WHERE id = ?", entry.id) }
    expectConstraint { execute("UPDATE ledger_entries SET amount = 99 WHERE id = ?", entry.id) }
    expectConstraint { execute("UPDATE ledger_entries SET direction = 'OUT' WHERE id = ?", entry.id) }
    expectConstraint { execute("UPDATE ledger_entries SET amount = 7.5 WHERE id = ?", entry.id) }
    expectConstraint { execute("UPDATE transactions SET amount = 200 WHERE id = ?", income.id) }
    expectConstraint { execute("UPDATE categories SET type = 'EXPENSE' WHERE id = ?", pay) }
  }

  @Test
  fun ledgerLimitsEachTransferToDistinctAccountsAndDirections() = runBlocking {
    val transfer = header(TransactionType.TRANSFER)
    val debit = leg(transfer, salary, LedgerDirection.OUT)
    val credit = leg(transfer, cash, LedgerDirection.IN)
    db.insertTransactionWithEntries(transfer, listOf(debit, credit))
    expectConstraint { execute("UPDATE ledger_entries SET account_id = ? WHERE id = ?", salary, credit.id) }
    expectConstraint { execute("UPDATE ledger_entries SET direction = 'OUT' WHERE id = ?", credit.id) }
    assertEquals(listOf(debit, credit), db.ledger().observeForTransaction(transfer.id).first())
  }

  @Test
  fun balanceAndHistoryUseOpeningBalanceAndSignedLedgerEntries() = runBlocking {
    val account = checkNotNull(db.accounts().findById(salary))
    db.accounts().update(account.copy(openingBalance = 1_000L))
    val expense = header(TransactionType.EXPENSE, amount = 100L)
    val transfer = header(TransactionType.TRANSFER, amount = 200L, at = cycleStart.plusSeconds(1))
    db.insertTransactionWithEntries(expense, listOf(leg(expense, salary, LedgerDirection.OUT)))
    db.insertTransactionWithEntries(transfer, listOf(leg(transfer, salary, LedgerDirection.OUT), leg(transfer, cash, LedgerDirection.IN)))
    val income = postIncome(amount = 500L, at = cycleStart.plusSeconds(2))
    val repository = FinancialRepository(db)

    assertEquals(FinancialResult.Success(1_200L), engine.getBalance(salary))
    assertEquals(FinancialResult.Success(200L), engine.getBalance(cash))
    assertEquals(FinancialResult.Success(1_400L), engine.getTotalAssets())
    assertEquals(LedgerTotals(500L, 300L), db.ledger().totalsForAccount(salary))
    assertEquals(LedgerTotals(200L, 0L), db.ledger().totalsForAccount(cash))
    assertEquals(listOf(income, transfer, expense), repository.observeAccountHistory(salary).first())
    assertEquals(listOf(transfer), repository.observeAccountHistory(cash).first())
  }

  @Test
  fun periodQueriesIncludeTheStartAndExcludeTheEnd() = runBlocking {
    val window = FinancialWindow.containing(cycleStart)
    postIncome(at = window.startInclusive.minusMillis(1))
    val first = postIncome(at = window.startInclusive)
    val last = postIncome(at = window.endExclusive.minusMillis(1))
    postIncome(at = window.endExclusive)

    assertEquals(listOf(last, first), FinancialRepository(db).observeTransactions(window).first())
  }

  @Test
  fun balanceFlowEmitsAfterLedgerChanges() = runBlocking {
    val values = Channel<Long>(Channel.UNLIMITED)
    withTimeout(10_000) {
      val observation = launch {
        engine.observeBalances().take(2).collect { result ->
          values.send((result as FinancialResult.Success).value.byAccount.getValue(salary))
        }
      }
      assertEquals(0L, values.receive())
      postIncome(amount = 75L)
      assertEquals(75L, values.receive())
      observation.join()
    }
  }

  @Test
  fun privateTestFileKeepsTransactionsAndBalancesAfterReopen() = runBlocking {
    val file = "mymoney-test-${UUID.randomUUID()}.db"
    fun openTestFile() = MyMoneyDatabase.configure(Room.databaseBuilder(context, MyMoneyDatabase::class.java, file)).build()

    try {
      val income = header(TransactionType.INCOME, 325L)
      val initial = openTestFile()
      try {
        DatabaseSeed.apply(initial, opened)
        initial.insertTransactionWithEntries(income, listOf(leg(income, cash, LedgerDirection.IN)))
      } finally {
        initial.close()
      }
      val reopened = openTestFile()
      try {
        DatabaseSeed.apply(reopened, cycleStart)
        assertEquals(income, reopened.transactions().findById(income.id))
        assertEquals(FinancialResult.Success(325L), FinancialEngine(FinancialRepository(reopened)).getBalance(cash))
        assertEquals(opened, reopened.accounts().findById(cash)?.openingAt)
      } finally {
        reopened.close()
      }
    } finally {
      context.deleteDatabase(file)
    }
    Unit
  }

  @Test
  fun failedSecondLegRollsBackHeaderAndFirstLeg() = runBlocking {
    val transfer = header(TransactionType.TRANSFER)
    val debit = leg(transfer, salary, LedgerDirection.OUT)
    val credit = leg(transfer, "missing-account", LedgerDirection.IN)
    expectConstraint { db.insertTransactionWithEntries(transfer, listOf(debit, credit)) }

    assertNull(db.transactions().findById(transfer.id))
    assertNull(db.ledger().findById(debit.id))
    assertNull(db.ledger().findById(credit.id))
    assertEquals(FinancialResult.Success(0L), engine.getBalance(salary))
  }

  @Test
  fun exportedSchemaMatchesTheOpenedDatabase() = runBlocking {
    val assets = InstrumentationRegistry.getInstrumentation().context.assets
    val export = assets.open("com.mymoney.app.data.local.database.MyMoneyDatabase/5.json")
      .bufferedReader().use { JSONObject(it.readText()).getJSONObject("database") }
    val schema = withContext(Dispatchers.IO) {
      val database = db.openHelper.readableDatabase
      val identity = database.query("SELECT identity_hash FROM room_master_table WHERE id = 42").use {
        check(it.moveToFirst())
        it.getString(0)
      }
      database.version to identity
    }

    assertEquals(5, schema.first)
    assertEquals(export.getInt("version"), schema.first)
    assertEquals(export.getString("identityHash"), schema.second)
    val tables = export.getJSONArray("entities")
    assertEquals(
      setOf("accounts", "app_state", "categories", "transactions", "ledger_entries", "operation_tombstones",
        "bank_account_mappings", "bank_imports", "bank_import_settings"),
      (0 until tables.length()).map { tables.getJSONObject(it).getString("tableName") }.toSet(),
    )
  }

  private suspend fun postIncome(amount: Long = 100L, at: Instant = cycleStart): TransactionEntity {
    val income = header(TransactionType.INCOME, amount, at)
    db.insertTransactionWithEntries(income, listOf(leg(income, salary, LedgerDirection.IN)))
    return income
  }

  private fun header(type: TransactionType, amount: Long = 100L, at: Instant = cycleStart) = TransactionEntity(
    type = type, amount = amount, occurredAt = at, createdAt = at, updatedAt = at,
    categoryId = when (type) {
      TransactionType.INCOME -> pay
      TransactionType.EXPENSE -> food
      TransactionType.TRANSFER, TransactionType.ADJUSTMENT -> null
    },
  )

  private fun leg(header: TransactionEntity, account: String, direction: LedgerDirection) = LedgerEntryEntity(
    transactionId = header.id, accountId = account, direction = direction, amount = header.amount, createdAt = header.createdAt,
  )

  private suspend fun execute(sql: String, vararg args: String) = withContext(Dispatchers.IO) {
    db.openHelper.writableDatabase.execSQL(sql, args)
  }

  private suspend fun expectConstraint(write: suspend () -> Unit) {
    try {
      write()
      fail("Expected a SQLite constraint violation")
    } catch (_: SQLiteConstraintException) {
      // Expected from this isolated database write.
    }
  }
}
