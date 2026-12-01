package com.mymoney.app.data.local.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import com.mymoney.app.data.local.converter.RoomConverters
import com.mymoney.app.data.local.dao.AccountDao
import com.mymoney.app.data.local.dao.CategoryDao
import com.mymoney.app.data.local.dao.LedgerEntryDao
import com.mymoney.app.data.local.dao.TransactionDao
import com.mymoney.app.data.local.entity.AccountEntity
import com.mymoney.app.data.local.entity.CategoryEntity
import com.mymoney.app.data.local.entity.LedgerEntryEntity
import com.mymoney.app.data.local.entity.TransactionEntity

@Database(
  entities = [AccountEntity::class, CategoryEntity::class, TransactionEntity::class, LedgerEntryEntity::class],
  version = 1,
  exportSchema = true,
)
@TypeConverters(RoomConverters::class)
internal abstract class MyMoneyDatabase : RoomDatabase() {
  abstract fun accounts(): AccountDao
  abstract fun categories(): CategoryDao
  abstract fun transactions(): TransactionDao
  abstract fun ledger(): LedgerEntryDao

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
  // Version 1 is the initial schema. Register each future migration here and verify it against the export.
  val all: Array<Migration> = emptyArray()
}
