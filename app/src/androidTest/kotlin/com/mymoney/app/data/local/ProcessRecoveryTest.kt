package com.mymoney.app.data.local

import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.platform.app.InstrumentationRegistry
import com.mymoney.app.data.local.database.MyMoneyDatabase
import com.mymoney.app.data.local.seed.DatabaseSeed
import com.mymoney.app.data.repository.FinancialRepository
import com.mymoney.app.domain.finance.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import java.time.*
import java.util.UUID

/** Host must kill the actual instrumented process at the durable marker, then invoke verify. */
class ProcessRecoveryTest {
  private val instrumentation=InstrumentationRegistry.getInstrumentation()
  private val ctx=instrumentation.targetContext.applicationContext
  private val args=InstrumentationRegistry.getArguments()
  private val file="phase37-process-recovery.db"
  private val at=Instant.parse("2026-11-15T00:00:00Z")
  private val a=DatabaseSeed.accountId("salary")
  private val b=DatabaseSeed.accountId("cash")
  private val id=UUID.fromString("0e71c972-8785-478c-9ff4-72db7e887000")
  private fun open()=MyMoneyDatabase.configure(Room.databaseBuilder(ctx,MyMoneyDatabase::class.java,file)).build()
  private fun engine(d:MyMoneyDatabase)=FinancialEngine(FinancialRepository(d),Clock.fixed(at.plusSeconds(1),ZoneOffset.UTC))
  @Test fun recoveryProtocol()=runBlocking {
    org.junit.Assume.assumeTrue("Requires host process-kill protocol", args.containsKey("recoveryPhase"))
    val phase=checkNotNull(args.getString("recoveryPhase"))
    if(phase=="prepare") {
      ctx.deleteDatabase(file)
      val d=open(); val e=engine(d)
      DatabaseSeed.apply(d,at.minusSeconds(86400))
      val row=checkNotNull(d.accounts().findById(a)); d.accounts().update(row.copy(openingBalance=1000))
      Phase383PageRecovery.prepare(ctx, at)
      val after=args.getString("afterCommit")=="true"
      d.withTransaction {
        assertTrue(e.transfer(id,a,b,300,at) is FinancialResult.Success)
        if(!after) { ctx.openFileOutput("phase37-ready",0).use { it.write("before".toByteArray()); it.fd.sync() }; awaitCancellation() }
      }
      ctx.openFileOutput("phase37-ready",0).use { it.write("after".toByteArray()); it.fd.sync() }
      awaitCancellation()
    } else {
      val committed=args.getString("afterCommit")=="true"
      val d=open()
      try {
        val e=engine(d)
        fun <T> value(r:FinancialResult<T>)=(r as FinancialResult.Success).value
        assertEquals(if(committed) 1 else 0,d.transactions().countAll())
        assertEquals(if(committed) 2 else 0,d.ledger().listTimeline().size)
        assertEquals(if(committed) 700L else 1000L,value(e.getBalance(a)))
        assertEquals(if(committed) 300L else 0L,value(e.getBalance(b)))
        assertFalse(d.transactions().hasInvalidLedger())
        Phase383PageRecovery.verify(ctx, at)
        val restored = value(e.getOverview())
        assertEquals(1000L, restored.totalAssets)
        assertEquals(if (committed) listOf(id.toString()) else emptyList<String>(), restored.recentTransactions.map { it.id })
        assertTrue(e.transfer(id,a,b,300,at) is FinancialResult.Success)
        assertEquals(1,d.transactions().countAll()); assertEquals(2,d.ledger().listTimeline().size)
        d.openHelper.writableDatabase.query("PRAGMA integrity_check").use { assertTrue(it.moveToFirst()); assertEquals("ok",it.getString(0)) }
        d.openHelper.writableDatabase.query("PRAGMA foreign_key_check").use { assertEquals(0,it.count) }
      } finally { d.close() }
    }
  }
}
