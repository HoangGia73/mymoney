package com.mymoney.app.data.local

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mymoney.app.data.local.database.MyMoneyDatabase
import com.mymoney.app.data.local.entity.AccountEntity
import com.mymoney.app.data.repository.FinancialRepository
import com.mymoney.app.domain.finance.FinancialEngine
import com.mymoney.app.domain.finance.FinancialError
import com.mymoney.app.domain.finance.FinancialResult
import com.mymoney.app.domain.model.AccountType
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TransferQaEmulatorTest {
  private val context = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
  private val now = Instant.parse("2026-12-03T08:00:00Z")
  private val occurredAt = now.minusSeconds(60)

  @Test
  fun qaBalancesSurviveReopenInDedicatedDatabase() = runBlocking {
    val file = "qa-transfer-phase35-${UUID.randomUUID()}.db"
    val sourceId = UUID.randomUUID().toString()
    val destinationId = UUID.randomUUID().toString()
    fun open() = MyMoneyDatabase.configure(Room.databaseBuilder(context, MyMoneyDatabase::class.java, file)).build()
    fun engine(db: MyMoneyDatabase) = FinancialEngine(FinancialRepository(db), Clock.fixed(now, ZoneOffset.UTC))
    fun <T> value(result: FinancialResult<T>): T = (result as FinancialResult.Success).value

    val db = open()
    try {
      val source = AccountEntity(sourceId, "QA Transfer A", null, AccountType.BANK, 10_000_000L,
        now.minusSeconds(86_400), "bank", 0, true, 0, now, now)
      val destination = source.copy(id = destinationId, name = "QA Transfer B", openingBalance = 2_000_000L, sortOrder = 1)
      db.accounts().insert(source)
      db.accounts().insert(destination)
      val finance = engine(db)
      val id = UUID.randomUUID()
      value(finance.transfer(id, sourceId, destinationId, 3_000_000L, occurredAt))
      assertEquals(7_000_000L, value(finance.getBalance(sourceId)))
      assertEquals(5_000_000L, value(finance.getBalance(destinationId)))

      val first = checkNotNull(db.transactions().findById(id.toString()))
      value(finance.editTransfer(first.id, first.updatedAt, sourceId, destinationId, 4_000_000L, occurredAt))
      assertEquals(6_000_000L, value(finance.getBalance(sourceId)))
      assertEquals(6_000_000L, value(finance.getBalance(destinationId)))

      val edited = checkNotNull(db.transactions().findById(id.toString()))
      value(finance.deleteTransfer(edited.id, edited.updatedAt))
      assertEquals(10_000_000L, value(finance.getBalance(sourceId)))
      assertEquals(2_000_000L, value(finance.getBalance(destinationId)))

      value(finance.transfer(UUID.randomUUID(), sourceId, destinationId, 10_000_000L, occurredAt))
      assertEquals(0L, value(finance.getBalance(sourceId)))
      assertEquals(12_000_000L, value(finance.getBalance(destinationId)))
      assertEquals(12_000_000L, value(finance.getTotalAssets()))
      assertEquals(FinancialResult.Failure(FinancialError.INSUFFICIENT_BALANCE),
        finance.transfer(UUID.randomUUID(), sourceId, destinationId, 1L, occurredAt))
    } finally {
      db.close()
    }

    val reopened = open()
    try {
      assertEquals(0L, value(engine(reopened).getBalance(sourceId)))
      assertEquals(12_000_000L, value(engine(reopened).getBalance(destinationId)))
      assertEquals(12_000_000L, value(engine(reopened).getTotalAssets()))
      assertEquals(1, reopened.transactions().countAll())
    } finally {
      reopened.close()
    }
  }
}
