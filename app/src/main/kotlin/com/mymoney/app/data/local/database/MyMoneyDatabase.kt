package com.mymoney.app.data.local.database

import android.content.Context
import androidx.room.Database
import com.mymoney.app.data.local.dao.BankImportDao
import com.mymoney.app.data.local.entity.BankImport
import com.mymoney.app.data.local.entity.ImportSettings
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import com.mymoney.app.data.local.converter.RoomConverters
import com.mymoney.app.data.local.dao.AccountDao
import com.mymoney.app.data.local.dao.AppStateDao
import com.mymoney.app.data.local.dao.BankMappingDao
import com.mymoney.app.data.local.dao.CategoryDao
import com.mymoney.app.data.local.dao.LedgerEntryDao
import com.mymoney.app.data.local.dao.OperationTombstoneDao
import com.mymoney.app.data.local.dao.TransactionDao
import com.mymoney.app.data.local.entity.AccountEntity
import com.mymoney.app.data.local.entity.AppStateEntity
import com.mymoney.app.data.local.entity.BankAccountMapping
import com.mymoney.app.data.local.entity.CategoryEntity
import com.mymoney.app.data.local.entity.LedgerEntryEntity
import com.mymoney.app.data.local.entity.OperationTombstoneEntity
import com.mymoney.app.data.local.entity.TransactionEntity

@Database(
  entities = [AccountEntity::class, AppStateEntity::class, CategoryEntity::class, TransactionEntity::class,
    LedgerEntryEntity::class, OperationTombstoneEntity::class, BankAccountMapping::class,
    BankImport::class, ImportSettings::class],
  version = 5,
  exportSchema = true,
)
@TypeConverters(RoomConverters::class)
internal abstract class MyMoneyDatabase : RoomDatabase() {
  abstract fun imports(): BankImportDao
  abstract fun accounts(): AccountDao
  abstract fun bankMappings(): BankMappingDao
  abstract fun appState(): AppStateDao
  abstract fun categories(): CategoryDao
  abstract fun transactions(): TransactionDao
  abstract fun ledger(): LedgerEntryDao
  abstract fun tombstones(): OperationTombstoneDao

  companion object {
    private const val DATABASE_NAME = "mymoney.db"

    @Volatile private var instance: MyMoneyDatabase? = null

    fun getInstance(context: Context): MyMoneyDatabase = instance ?: synchronized(this) {
      instance ?: configure(
        Room.databaseBuilder(context.applicationContext, MyMoneyDatabase::class.java, DATABASE_NAME),
      ).build().also { instance = it }
    }

    // Test builders apply the same database constraints to their own isolated database.
    fun configure(builder: Builder<MyMoneyDatabase>): Builder<MyMoneyDatabase> =
      builder.addCallback(V1DatabaseGuards).addMigrations(*DatabaseMigrations.all)
  }
}

internal object DatabaseMigrations {
  val migration1To2 = object : Migration(1, 2) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
      db.execSQL("ALTER TABLE accounts ADD COLUMN description TEXT")
      db.execSQL(
        """
        CREATE TABLE IF NOT EXISTS app_state (
          id INTEGER NOT NULL PRIMARY KEY,
          account_setup_complete INTEGER NOT NULL,
          updated_at INTEGER NOT NULL
        )
        """.trimIndent(),
      )
      db.execSQL(
        """
        INSERT INTO app_state (id, account_setup_complete, updated_at)
        VALUES (1, CASE WHEN EXISTS(SELECT 1 FROM transactions) THEN 1 ELSE 0 END, strftime('%s','now') * 1000)
        """.trimIndent(),
      )
    }
  }

  val migration2To3 = object : Migration(2, 3) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
      db.execSQL(
        """
        CREATE TABLE IF NOT EXISTS operation_tombstones (
          operation_id TEXT NOT NULL PRIMARY KEY,
          type TEXT NOT NULL,
          amount INTEGER NOT NULL,
          category_id TEXT,
          occurred_at INTEGER NOT NULL,
          note TEXT,
          account_directions TEXT NOT NULL,
          deleted_at INTEGER NOT NULL
        )
        """.trimIndent(),
      )
      V1DatabaseGuards.install(db)
    }
  }

  val migration3To4 = object : Migration(3, 4) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
      db.execSQL(
        """
        CREATE TABLE bank_account_mappings (
          wallet_id TEXT NOT NULL PRIMARY KEY,
          bank TEXT NOT NULL,
          account_token TEXT NOT NULL,
          encrypted_number TEXT NOT NULL,
          enabled INTEGER NOT NULL,
          revision TEXT NOT NULL,
          confirmed_at INTEGER NOT NULL,
          FOREIGN KEY(wallet_id) REFERENCES accounts(id) ON DELETE RESTRICT
        )
        """.trimIndent(),
      )
      db.execSQL("CREATE UNIQUE INDEX index_bank_account_mappings_bank_account_token " +
        "ON bank_account_mappings(bank, account_token)")
    }
  }

  val migration4To5 = object : Migration(4, 5) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
      db.execSQL("""
        CREATE TABLE bank_imports (
          id TEXT NOT NULL PRIMARY KEY, fingerprint TEXT NOT NULL, route TEXT, scope TEXT NOT NULL,
          received INTEGER NOT NULL, evidence TEXT NOT NULL, legacy INTEGER NOT NULL,
          state TEXT NOT NULL, processed INTEGER, transactionId TEXT, partner TEXT,
          wallet TEXT, destination TEXT, decision TEXT
        )
      """.trimIndent())
      db.execSQL("CREATE UNIQUE INDEX index_bank_imports_fingerprint ON bank_imports(fingerprint)")
      db.execSQL("CREATE INDEX index_bank_imports_scope ON bank_imports(scope)")
      db.execSQL("CREATE INDEX index_bank_imports_route ON bank_imports(route)")
      db.execSQL("CREATE INDEX index_bank_imports_state_received ON bank_imports(state, received)")
      db.execSQL("CREATE INDEX index_bank_imports_transactionId ON bank_imports(transactionId)")
      db.execSQL("CREATE TABLE bank_import_settings (id INTEGER NOT NULL PRIMARY KEY, start INTEGER NOT NULL)")
    }
  }

  val all: Array<Migration> = arrayOf(migration1To2, migration2To3, migration3To4, migration4To5)
}
