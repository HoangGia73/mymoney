package com.mymoney.app.data.local

import android.content.ContentValues
import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mymoney.app.data.local.database.MyMoneyDatabase
import com.mymoney.app.data.local.database.V1DatabaseGuards
import com.mymoney.app.data.repository.FinancialRepository
import com.mymoney.app.domain.finance.FinancialEngine
import com.mymoney.app.domain.finance.FinancialResult
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class AccountMigrationTest {
  private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext

  @Test
  fun migration1To2PreservesAccountsAndAddsIncompleteSetupStateWithoutHistory() = runBlocking {
    val databaseName = "migration-account-${UUID.randomUUID()}.db"
    context.deleteDatabase(databaseName)
    try {
      createVersionOne(databaseName).use { helper ->
        val db = helper.writableDatabase
        val values = ContentValues().apply {
          put("id", "account-existing")
          put("name", "Tài khoản cũ")
          put("type", "BANK")
          put("opening_balance", 1234L)
          put("opening_at", 1_700_000_000_000L)
          put("icon", "bank")
          put("color", 1)
          put("is_active", 1)
          put("sort_order", 0)
          put("created_at", 1_700_000_000_000L)
          put("updated_at", 1_700_000_000_000L)
        }
        assertTrue(db.insert("accounts", 0, values) != -1L)
      }

      val migrated = MyMoneyDatabase.configure(
        Room.databaseBuilder(context, MyMoneyDatabase::class.java, databaseName),
      ).build()
      try {
        val account = checkNotNull(migrated.accounts().findById("account-existing"))
        assertEquals("Tài khoản cũ", account.name)
        assertEquals(1234L, account.openingBalance)
        assertNull(account.description)
        assertFalse(checkNotNull(migrated.appState().get()).accountSetupComplete)
        assertTrue(migrated.bankMappings().all().isEmpty())
      } finally {
        migrated.close()
      }
    } finally {
      context.deleteDatabase(databaseName)
    }
  }

  @Test
  fun migration2To3PreservesStateAndAddsOperationTombstones() = runBlocking {
    val databaseName = "migration-transaction-${UUID.randomUUID()}.db"
    context.deleteDatabase(databaseName)
    try {
      createVersion(databaseName, 2).use { helper ->
        val db = helper.writableDatabase
        db.execSQL("INSERT INTO app_state VALUES (1, 1, 1700000000000)")
        db.execSQL(
          """
          INSERT INTO accounts (id, name, description, type, opening_balance, opening_at, icon, color,
            is_active, sort_order, created_at, updated_at)
          VALUES ('preserved', 'Giữ nguyên', 'mô tả', 'CASH', 500, 1700000000000, 'cash', 1, 1, 0,
            1700000000000, 1700000000000)
          """.trimIndent(),
        )
      }

      val migrated = MyMoneyDatabase.configure(
        Room.databaseBuilder(context, MyMoneyDatabase::class.java, databaseName),
      ).build()
      try {
        assertEquals(500L, checkNotNull(migrated.accounts().findById("preserved")).openingBalance)
        assertTrue(checkNotNull(migrated.appState().get()).accountSetupComplete)
        assertNull(migrated.tombstones().findById("missing"))
        assertTrue(migrated.bankMappings().all().isEmpty())
      } finally {
        migrated.close()
      }
    } finally {
      context.deleteDatabase(databaseName)
    }
  }

  @Test fun migration3To4KeepsHistoryBalancesAndGuardsWithoutInferringLinks() = runBlocking {
    val file = "mapping-migration-${UUID.randomUUID()}.db"
    val id = UUID.randomUUID().toString()
    val operation = UUID.randomUUID().toString()
    val category = UUID.randomUUID().toString()
    val deleted = UUID.randomUUID().toString()
    val time = 1700000000000L
    try {
      createVersion(file, 3).use { helper ->
        val db = helper.writableDatabase
        V1DatabaseGuards.install(db)
        db.execSQL("INSERT INTO app_state VALUES (1, 1, $time)")
        db.execSQL("INSERT INTO accounts (id,name,type,opening_balance,opening_at,icon,color,is_active,sort_order,created_at,updated_at) " +
          "VALUES ('$id','Techcombank','BANK',500,$time,'bank',1,1,0,$time,$time)")
        db.execSQL("INSERT INTO categories (id,name,type,icon,color,is_active,sort_order,created_at,updated_at) " +
          "VALUES ('$category','QA','INCOME','bank',1,1,0,$time,$time)")
        db.execSQL("INSERT INTO transactions (id,type,amount,category_id,occurred_at,source,created_at,updated_at) " +
          "VALUES ('$operation','INCOME',300,'$category',$time,'MANUAL',$time,$time)")
        db.execSQL("INSERT INTO ledger_entries (id,transaction_id,account_id,direction,amount,created_at) " +
          "VALUES ('${UUID.randomUUID()}','$operation','$id','IN',300,$time)")
        db.execSQL("INSERT INTO operation_tombstones VALUES ('$deleted','INCOME',1,'$category',$time,NULL,'$id:IN',$time)")
      }
      repeat(2) {
        val db = MyMoneyDatabase.configure(Room.databaseBuilder(context, MyMoneyDatabase::class.java, file)).build()
        try {
          assertTrue(db.bankMappings().all().isEmpty())
          assertTrue(checkNotNull(db.appState().get()).accountSetupComplete)
          assertEquals(500L, db.accounts().findById(id)?.openingBalance)
          assertEquals(1, db.transactions().countAll())
          assertEquals(1, db.ledger().countForAccount(id))
          assertEquals(operation, db.ledger().observeForTransaction(operation).first().single().transactionId)
          assertTrue(db.tombstones().findById(deleted) != null)
          val engine = FinancialEngine(FinancialRepository(db))
          assertEquals(FinancialResult.Success(800L), engine.getBalance(id))
          val sql = db.openHelper.readableDatabase
          assertEquals(5, sql.version)
          sql.query("PRAGMA integrity_check").use { assertTrue(it.moveToFirst()); assertEquals("ok", it.getString(0)) }
          sql.query("PRAGMA foreign_key_check").use { assertEquals(0, it.count) }
          sql.query("SELECT name FROM sqlite_master WHERE type='trigger' AND name LIKE 'v1_%'").use {
            assertTrue(it.count >= 8)
          }
        } finally { db.close() }
      }
    } finally { context.deleteDatabase(file) }
  }

  private fun createVersionOne(databaseName: String): SupportSQLiteOpenHelper {
    return createVersion(databaseName, 1)
  }

  private fun createVersion(databaseName: String, version: Int): SupportSQLiteOpenHelper {
    val schema = InstrumentationRegistry.getInstrumentation().context.assets
      .open("com.mymoney.app.data.local.database.MyMoneyDatabase/$version.json")
      .bufferedReader().use { JSONObject(it.readText()).getJSONObject("database") }
    val entities = schema.getJSONArray("entities")
    val setup = schema.getJSONArray("setupQueries")
    val configuration = SupportSQLiteOpenHelper.Configuration.builder(context)
      .name(databaseName)
      .callback(object : SupportSQLiteOpenHelper.Callback(version) {
        override fun onCreate(db: SupportSQLiteDatabase) {
          for (index in 0 until entities.length()) {
            val entity = entities.getJSONObject(index)
            val tableName = entity.getString("tableName")
            db.execSQL(entity.getString("createSql").replace("${'$'}{TABLE_NAME}", tableName))
            val indices = entity.optJSONArray("indices")
            if (indices != null) for (indexIndex in 0 until indices.length()) {
              db.execSQL(indices.getJSONObject(indexIndex).getString("createSql").replace("${'$'}{TABLE_NAME}", tableName))
            }
          }
          for (index in 0 until setup.length()) db.execSQL(setup.getString(index))
        }

        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
      })
      .build()
    return FrameworkSQLiteOpenHelperFactory().create(configuration)
  }
}
