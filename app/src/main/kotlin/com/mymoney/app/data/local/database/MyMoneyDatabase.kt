package com.mymoney.app.data.local.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import com.mymoney.app.data.local.converter.RoomConverters
import com.mymoney.app.data.local.dao.AccountDao
import com.mymoney.app.data.local.dao.AppStateDao
import com.mymoney.app.data.local.dao.CategoryDao
import com.mymoney.app.data.local.dao.LedgerEntryDao
import com.mymoney.app.data.local.dao.OperationTombstoneDao
import com.mymoney.app.data.local.dao.TransactionDao
import com.mymoney.app.data.local.entity.AccountEntity
import com.mymoney.app.data.local.entity.AppStateEntity
import com.mymoney.app.data.local.entity.CategoryEntity
import com.mymoney.app.data.local.entity.LedgerEntryEntity
import com.mymoney.app.data.local.entity.OperationTombstoneEntity
import com.mymoney.app.data.local.entity.TransactionEntity

@Database(
  entities = [AccountEntity::class, AppStateEntity::class, CategoryEntity::class, TransactionEntity::class, LedgerEntryEntity::class, OperationTombstoneEntity::class],
  version = 3,
  exportSchema = true,
)
@TypeConverters(RoomConverters::class)
internal abstract class MyMoneyDatabase : RoomDatabase() {
  abstract fun accounts(): AccountDao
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

  val all: Array<Migration> = arrayOf(migration1To2, migration2To3)
}
