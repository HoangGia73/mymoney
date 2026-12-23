package com.mymoney.app.data.local

import android.content.Context
import androidx.room.Room
import androidx.room.withTransaction
import com.mymoney.app.data.local.database.MyMoneyDatabase
import com.mymoney.app.data.local.entity.LedgerEntryEntity
import com.mymoney.app.data.local.entity.TransactionEntity
import com.mymoney.app.data.local.seed.DatabaseSeed
import com.mymoney.app.data.repository.AccountRepository
import com.mymoney.app.data.repository.FinancialRepository
import com.mymoney.app.domain.account.AccountManagementUseCase
import com.mymoney.app.domain.account.AccountResult
import com.mymoney.app.domain.finance.FinancialEngine
import com.mymoney.app.domain.model.CategoryType
import com.mymoney.app.domain.model.LedgerDirection
import com.mymoney.app.model.TransactionType
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID

/** Independent of the transfer being killed. No process-local cursor or snapshot survives the host kill. */
internal object Phase383PageRecovery {
  private const val FILE = "phase383-page-recovery.db"
  private val id = DatabaseSeed.accountId("salary")
  private fun open(context: Context) = MyMoneyDatabase.configure(
    Room.databaseBuilder(context, MyMoneyDatabase::class.java, FILE),
  ).build()

  suspend fun seed(db: MyMoneyDatabase, at: Instant, count: Int) = db.withTransaction {
    repeat(count) { index ->
      val key = UUID(0, index.toLong()).toString()
      db.transactions().insert(TransactionEntity(key, TransactionType.INCOME, 1,
        DatabaseSeed.categoryId(CategoryType.INCOME, "salary"), at, "fixture-$index", createdAt = at, updatedAt = at))
      db.ledger().insertAll(listOf(LedgerEntryEntity(transactionId = key, accountId = id,
        direction = LedgerDirection.IN, amount = 1, createdAt = at)))
    }
  }

  suspend fun prepare(context: Context, at: Instant) {
    context.deleteDatabase(FILE)
    val db = open(context)
    try {
      DatabaseSeed.apply(db, at.minusSeconds(3600))
      seed(db, at, 251)
      assertEquals(250, db.transactions().observeHistory(null,id,null,null,null,"fixture").first().size)
    } finally { db.close() }
  }

  suspend fun verify(context: Context, at: Instant) {
    val db = open(context)
    try {
      val engine = FinancialEngine(FinancialRepository(db), Clock.fixed(at, ZoneOffset.UTC))
      val use = AccountManagementUseCase(AccountRepository(db), engine)
      val first = (use.observeDetail(id).first() as AccountResult.Success).value
      val last = (use.observeDetail(id, checkNotNull(first.next)).first() as AccountResult.Success).value
      assertEquals((250 downTo 0).map { UUID(0, it.toLong()).toString() }, (first.history + last.history).map { it.id })
      assertNull(last.next)
      assertEquals(251L, last.incomeInCycle)
      assertEquals(251L, first.account.balance)
    } finally { db.close() }
  }
}
