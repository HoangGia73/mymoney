package com.mymoney.app.data.local

import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.platform.app.InstrumentationRegistry
import com.mymoney.app.data.local.database.MyMoneyDatabase
import com.mymoney.app.data.local.seed.DatabaseSeed
import com.mymoney.app.data.repository.*
import com.mymoney.app.domain.account.*
import com.mymoney.app.domain.finance.*
import com.mymoney.app.domain.model.CategoryType
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import java.time.*
import java.util.UUID

class FinancialAcceptanceTest {
  private val ctx=InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
  private val at=Instant.parse("2026-11-15T00:00:00Z")
  private val clock=Clock.fixed(at.plusSeconds(86400),ZoneOffset.UTC)
  private val a=DatabaseSeed.accountId("salary")
  private val b=DatabaseSeed.accountId("cash")
  private val pay=DatabaseSeed.categoryId(CategoryType.INCOME,"salary")
  private fun db()=MyMoneyDatabase.configure(Room.inMemoryDatabaseBuilder(ctx,MyMoneyDatabase::class.java)).build()
  private fun engine(d:MyMoneyDatabase)=FinancialEngine(FinancialRepository(d),clock)
  private fun <T> value(r:FinancialResult<T>)=(r as FinancialResult.Success).value
  private suspend fun seed(d:MyMoneyDatabase) {
    DatabaseSeed.apply(d,at.minusSeconds(86400))
    val row=checkNotNull(d.accounts().findById(a)); d.accounts().update(row.copy(openingBalance=1000))
  }
  private suspend fun integrity(d:MyMoneyDatabase,e:FinancialEngine) {
    assertFalse(d.transactions().hasInvalidLedger())
    d.openHelper.writableDatabase.query("PRAGMA integrity_check").use { assertTrue(it.moveToFirst()); assertEquals("ok",it.getString(0)) }
    d.openHelper.writableDatabase.query("PRAGMA foreign_key_check").use { assertEquals(0,it.count) }
    val accounts=d.accounts().listAll()
    val balances=accounts.map { value(e.getBalance(it.id)).also { n -> assertTrue(n>=0); if(!it.isActive) assertEquals(0L,n) } }
    assertEquals(balances.fold(0L,Math::addExact),value(e.getTotalAssets()))
  }
  @Test fun cancellationRollsBackCreateEditAndDelete()=runBlocking {
    for(mode in 0..2) {
      val d=db()
      try {
        seed(d); val e=engine(d); val id=UUID.randomUUID()
        if(mode>0) value(e.recordIncome(id,a,pay,100,at))
        val before=d.transactions().listAllChronological(); val legs=d.ledger().listTimeline()
        val reached=CompletableDeferred<Unit>()
        val job=launch(Dispatchers.IO) {
          d.withTransaction {
            when(mode) {
              0 -> value(e.transfer(id,a,b,100,at))
              1 -> { val h=checkNotNull(d.transactions().findById(id.toString())); value(e.editTransaction(h.id,h.updatedAt,a,pay,200,at)) }
              else -> { val h=checkNotNull(d.transactions().findById(id.toString())); value(e.deleteTransaction(h.id,h.updatedAt)) }
            }
            reached.complete(Unit); awaitCancellation()
          }
        }
        withTimeout(10000) { reached.await() }; job.cancelAndJoin()
        assertEquals(before,d.transactions().listAllChronological()); assertEquals(legs,d.ledger().listTimeline())
        assertNull(d.tombstones().findById(id.toString()))
        if(mode==0) value(e.transfer(id,a,b,100,at)) // cancelled UUID is reusable
        integrity(d,e)
      } finally { d.close() }
    }
  }
  @Test fun accountAndTransactionRacesSerialize()=runBlocking {
    repeat(10) {
      for(mode in 0..6) {
        val d=db()
        try {
          seed(d); val e=engine(d); val use=AccountManagementUseCase(AccountRepository(d),e,clock)
          val id=UUID.randomUUID()
          if(mode>=3) value(e.recordIncome(id,a,pay,100,at))
          val h=d.transactions().findById(id.toString())
          val row=checkNotNull(d.accounts().findById(if(mode<2) b else a))
          val draft=AccountDraft(row.name,row.description,row.type,2000,row.openingAt.atZone(com.mymoney.app.domain.model.FinanceZone).toLocalDate(),row.icon,row.color)
          val gate=CompletableDeferred<Unit>()
          val first=async(Dispatchers.IO) { gate.await(); when(mode) {
            0,1 -> use.archive(b)
            2,3 -> use.updateAccount(a,draft)
            4,5 -> e.editTransaction(checkNotNull(h).id,h.updatedAt,a,pay,150,at)
            else -> e.deleteTransaction(checkNotNull(h).id,h.updatedAt)
          } }
          val second=async(Dispatchers.IO) { gate.await(); when(mode) {
            0 -> e.recordIncome(id,b,pay,100,at)
            1 -> e.transfer(id,a,b,100,at)
            2 -> e.recordIncome(id,a,pay,100,at)
            3,5 -> e.editTransaction(checkNotNull(h).id,h.updatedAt,a,pay,200,at)
            else -> e.deleteTransaction(checkNotNull(h).id,h.updatedAt)
          } }
          gate.complete(Unit); val results=listOf(first.await(),second.await())
          assertTrue(results.any { it is FinancialResult.Success<*> || it is AccountResult.Success<*> })
          results.forEach { r ->
            if(r is FinancialResult.Failure) assertTrue(r.error in listOf(FinancialError.ACCOUNT_INACTIVE,FinancialError.STALE_TRANSACTION,FinancialError.UNSUPPORTED_TRANSACTION))
            if(r is AccountResult.Failure) assertTrue(r.error in listOf(AccountError.NON_ZERO_BALANCE,AccountError.ACCOUNT_HAS_HISTORY))
          }
          when(mode) {
            0,1 -> assertEquals(1,results.count { it is FinancialResult.Success<*> || it is AccountResult.Success<*> })
            2 -> { assertEquals(1,d.transactions().countAll()); assertEquals(if(results[0] is AccountResult.Success<*>) 2100L else 1100L,value(e.getBalance(a))) }
            3 -> { assertTrue(results[0] is AccountResult.Failure); assertEquals(1200L,value(e.getBalance(a))) }
          }
          if(mode>=4) assertEquals(1,results.count { it is FinancialResult.Success<*> })
          integrity(d,e)
        } finally { d.close() }
      }
    }
  }
}
