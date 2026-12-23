package com.mymoney.app.data.local

import android.content.pm.ApplicationInfo
import android.os.Bundle
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.platform.app.InstrumentationRegistry
import com.mymoney.app.data.local.database.MyMoneyDatabase
import com.mymoney.app.data.local.seed.DatabaseSeed
import com.mymoney.app.data.repository.AccountRepository
import com.mymoney.app.data.repository.FinancialRepository
import com.mymoney.app.domain.account.AccountManagementUseCase
import com.mymoney.app.domain.account.AccountResult
import com.mymoney.app.domain.finance.FinancialEngine
import com.mymoney.app.domain.finance.FinancialResult
import com.mymoney.app.domain.model.CategoryType
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Test

// Synthetic Test Data. Host runs prepare on the signed v3 APK, then verify on the signed v5 APK.
// Use only APIs common to both releases. No access to the application's financial database.
class ReleaseMappingUpgradeTest {
  private val runner = InstrumentationRegistry.getInstrumentation()
  private val context = runner.targetContext
  private val clock = Clock.fixed(Instant.parse("2026-12-22T10:00:00Z"), ZoneOffset.UTC)
  private val date = LocalDate.of(2026, 11, 1)
  private val a = DatabaseSeed.accountId("salary")
  private val b = DatabaseSeed.accountId("savings")
  private val c = DatabaseSeed.accountId("spending")
  private val cash = DatabaseSeed.accountId("cash")
  private val tables = listOf("accounts", "app_state", "categories", "transactions", "ledger_entries", "operation_tombstones")

  @Test fun compareAcrossSignedReleases() = runBlocking {
    val args = InstrumentationRegistry.getArguments()
    val phase = args.getString("mappingUpgrade")
    assumeTrue("Requires release upgrade host", phase == "prepare" || phase == "verify")
    check(context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE == 0)
    val id = UUID.fromString(args.getString("mappingRun"))
    val file = "qa-mapping-$id.db"
    val before = phase == "prepare"
    check(context.getDatabasePath(file).exists() == !before)
    val db = MyMoneyDatabase.configure(Room.databaseBuilder(context, MyMoneyDatabase::class.java, file)).build()
    try {
      val sql = db.openHelper.writableDatabase
      val linked = args.getString("linked") == "true"
      check(sql.version == if (!before) 5 else if (linked) 4 else 3)
      val engine = FinancialEngine(FinancialRepository(db), clock)
      if (before) {
        prepare(db, engine)
        if (linked) {
          val accounts = AccountManagementUseCase(AccountRepository(db), engine, clock)
          check(accounts.changeLink(a, com.mymoney.app.domain.account.BankLinkChange(null,
            com.mymoney.app.notification.Bank.TECH, "0012345678", true)) is AccountResult.Success)
        }
      } else {
        check(scalar(sql, "SELECT count(*) FROM bank_account_mappings") == if (linked) "1" else "0")
        check(scalar(sql, "SELECT count(*) FROM bank_imports") == "0")
        // Also exercise the real insert-if-missing initialization after migration.
        DatabaseSeed.apply(db, clock.instant())
      }
      check(scalar(sql, "PRAGMA integrity_check") == "ok")
      sql.query("PRAGMA foreign_key_check").use { check(it.count == 0) }
      check(scalar(sql, "PRAGMA foreign_keys") == "1")
      val balances = (engine.getBalances() as FinancialResult.Success).value
      check(balances.byAccount[a] == 1250L && balances.byAccount[b] == 750L)
      check(balances.byAccount[c] == 200L && balances.byAccount[cash] == 120L)
      check(balances.totalAssets == 2320L)
      val overview = (engine.getOverview() as FinancialResult.Success).value
      check(overview.income == 500L && overview.expense == 100L && overview.totalAssets == balances.totalAssets)
      check(overview.accounts.size == 4 && overview.recentTransactions.isNotEmpty())
      val expected = listOf(5, 1, 15, 4, 5, 1)
      val signatures = tables.mapIndexed { index, table ->
        val count = scalar(sql, "SELECT count(*) FROM $table")
        check(count.toInt() == expected[index])
        val order = if (table == "operation_tombstones") "operation_id" else "id"
        "$table=$count:" + signature(sql, "SELECT * FROM $table ORDER BY $order")
      }
      val objects = signature(sql, "SELECT type,name,tbl_name,sql FROM sqlite_master " +
        "WHERE tbl_name IN (" + tables.joinToString { "'$it'" } + ") ORDER BY type,name")
      val history = signature(sql, "SELECT t.*,e.* FROM transactions t JOIN ledger_entries e ON e.transaction_id=t.id " +
        "ORDER BY t.occurred_at,t.created_at,t.id,e.direction")
      val mapping = if (linked) {
        val accounts = AccountManagementUseCase(AccountRepository(db), engine, clock)
        val row = checkNotNull(db.bankMappings().find(a))
        check(accounts.reveal(a, row.revision) == AccountResult.Success("0012345678"))
        "|mapping=" + signature(sql, "SELECT * FROM bank_account_mappings")
      } else ""
      val result = signatures.joinToString("|") + "|objects=$objects|history=$history" + mapping
      val snapshot = context.getFileStreamPath("qa-mapping-$id.sha256")
      if (before) {
        check(snapshot.createNewFile())
        snapshot.writeText(result)
      } else {
        check(snapshot.readText() == result)
      }
      runner.sendStatus(0, Bundle().apply {
        putString("qa_version", sql.version.toString())
        putString("qa_snapshot", result)
        putString("qa_checks", "balances,assets,cycle,history,integrity,foreign_keys PASS")
      })
    } finally { db.close() }
  }

  private suspend fun prepare(db: MyMoneyDatabase, engine: FinancialEngine) {
    DatabaseSeed.apply(db, Instant.parse("2026-10-31T17:00:00Z"))
    val accounts = AccountManagementUseCase(AccountRepository(db), engine, clock)
    check(accounts.setupDefaultAccounts(mapOf(a to 1000L, b to 500L, c to 300L, cash to 100L), date)
      is AccountResult.Success)
    val edited = checkNotNull(db.accounts().findById(a)).copy(name = "Ví QA", description = "Synthetic Test Data")
    check(db.accounts().update(edited) == 1)
    db.accounts().insert(edited.copy(id = UUID.randomUUID().toString(), name = "Ví lưu trữ QA",
      isActive = false, openingBalance = 0L, sortOrder = 4))
    val food = DatabaseSeed.categoryId(CategoryType.EXPENSE, "food")
    val salary = DatabaseSeed.categoryId(CategoryType.INCOME, "salary")
    val at = Instant.parse("2026-12-12T09:00:00Z")
    check(engine.recordIncome(UUID.randomUUID(), a, salary, 500L, at, "QA thu") is FinancialResult.Success)
    check(engine.recordExpense(UUID.randomUUID(), c, food, 100L, at, "QA chi") is FinancialResult.Success)
    check(engine.transfer(UUID.randomUUID(), a, b, 250L, at.plusSeconds(5), "QA chuyển") is FinancialResult.Success)
    check(engine.adjustBalance(UUID.randomUUID(), cash, 120L, "QA điều chỉnh") is FinancialResult.Success)
    val deleted = UUID.randomUUID()
    check(engine.recordIncome(deleted, a, salary, 1L, at.plusSeconds(10)) is FinancialResult.Success)
    val row = checkNotNull(db.transactions().findById(deleted.toString()))
    check(engine.deleteTransaction(row.id, row.updatedAt) is FinancialResult.Success)
  }

  private fun scalar(sql: SupportSQLiteDatabase, query: String) = sql.query(query).use {
    check(it.moveToFirst())
    it.getString(0)
  }

  private fun signature(sql: SupportSQLiteDatabase, query: String): String {
    val digest = MessageDigest.getInstance("SHA-256")
    fun add(value: String) {
      val bytes = value.toByteArray()
      digest.update(ByteBuffer.allocate(4).putInt(bytes.size).array())
      digest.update(bytes)
    }
    sql.query(query).use { cursor ->
      cursor.columnNames.forEach(::add)
      while (cursor.moveToNext()) for (index in 0 until cursor.columnCount) {
        digest.update(cursor.getType(index).toByte())
        if (!cursor.isNull(index)) add(cursor.getString(index))
      }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
  }
}
