package com.mymoney.app.data.local.database

import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

internal object V1DatabaseGuards : RoomDatabase.Callback() {
  override fun onCreate(db: SupportSQLiteDatabase) {
    install(db)
  }

  // Room's exported table schema does not include callback triggers.
  // A migration that rebuilds these tables must explicitly recreate or replace the affected triggers.
  fun install(db: SupportSQLiteDatabase) {
    for (event in listOf("INSERT", "UPDATE")) {
      val suffix = event.lowercase(java.util.Locale.ROOT)
      db.execSQL("DROP TRIGGER IF EXISTS v1_accounts_$suffix")
      db.execSQL("DROP TRIGGER IF EXISTS v1_categories_$suffix")
      db.execSQL("DROP TRIGGER IF EXISTS v1_transactions_$suffix")
      db.execSQL("DROP TRIGGER IF EXISTS v1_ledger_$suffix")
      db.execSQL(
        """
        CREATE TRIGGER v1_accounts_$suffix BEFORE $event ON accounts
        WHEN typeof(NEW.opening_balance) != 'integer' OR NEW.opening_balance < 0
          OR NEW.type NOT IN ('BANK', 'SAVINGS', 'CASH')
        BEGIN SELECT RAISE(ABORT, 'Invalid account'); END
        """.trimIndent(),
      )
      db.execSQL(
        """
        CREATE TRIGGER v1_categories_$suffix BEFORE $event ON categories
        WHEN NEW.type NOT IN ('INCOME', 'EXPENSE')
          OR EXISTS (SELECT 1 FROM transactions WHERE category_id = NEW.id AND type != NEW.type)
        BEGIN SELECT RAISE(ABORT, 'Invalid category'); END
        """.trimIndent(),
      )
      db.execSQL(
        """
        CREATE TRIGGER v1_transactions_$suffix BEFORE $event ON transactions
        WHEN typeof(NEW.amount) != 'integer' OR NEW.amount <= 0
          OR NEW.type NOT IN ('INCOME', 'EXPENSE', 'TRANSFER', 'ADJUSTMENT')
          OR NEW.source NOT IN ('MANUAL', 'BANK_NOTIFICATION')
          OR (NEW.type IN ('TRANSFER', 'ADJUSTMENT') AND NEW.category_id IS NOT NULL)
          OR (NEW.type IN ('INCOME', 'EXPENSE') AND NEW.category_id IS NULL)
          OR EXISTS (SELECT 1 FROM categories WHERE id = NEW.category_id AND type != NEW.type)
        BEGIN SELECT RAISE(ABORT, 'Invalid transaction'); END
        """.trimIndent(),
      )
      db.execSQL(
        """
        CREATE TRIGGER v1_ledger_$suffix BEFORE $event ON ledger_entries
        WHEN typeof(NEW.amount) != 'integer' OR NEW.amount <= 0
          OR NEW.direction NOT IN ('IN', 'OUT')
          OR EXISTS (
            SELECT 1 FROM transactions AS t WHERE t.id = NEW.transaction_id
              AND (t.amount != NEW.amount OR (t.type = 'INCOME' AND NEW.direction != 'IN')
                OR (t.type = 'EXPENSE' AND NEW.direction != 'OUT'))
          )
        BEGIN SELECT RAISE(ABORT, 'Invalid ledger entry'); END
        """.trimIndent(),
      )
    }
    db.execSQL("DROP TRIGGER IF EXISTS v1_header_financial_fields")
    db.execSQL(
      """
      CREATE TRIGGER v1_header_financial_fields BEFORE UPDATE OF amount, type ON transactions
      WHEN (OLD.amount != NEW.amount OR OLD.type != NEW.type)
        AND EXISTS (SELECT 1 FROM ledger_entries WHERE transaction_id = OLD.id)
      BEGIN SELECT RAISE(ABORT, 'Ledger entries must be rebuilt with the transaction'); END
      """.trimIndent(),
    )
  }
}
