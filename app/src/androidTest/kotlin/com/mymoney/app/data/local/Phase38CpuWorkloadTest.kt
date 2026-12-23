package com.mymoney.app.data.local

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.mymoney.app.data.local.database.MyMoneyDatabase
import com.mymoney.app.data.repository.FinancialRepository
import com.mymoney.app.domain.finance.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.time.*

/** Separate CPU tracing workload. No timing samples from this test enter the baseline CSV. */
class Phase38CpuWorkloadTest {
  @Test fun overviewForSampling()=runBlocking {
    org.junit.Assume.assumeTrue("Explicit profiler workload",InstrumentationRegistry.getArguments().getString("phase38")=="true")
    val ctx=InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
    val file="phase38-baseline-50000.db";assertTrue(ctx.getDatabasePath(file).exists())
    val d=MyMoneyDatabase.configure(Room.databaseBuilder(ctx,MyMoneyDatabase::class.java,file)).build()
    try {
      val e=FinancialEngine(FinancialRepository(d),Clock.fixed(Instant.parse("2026-12-08T00:00:00Z"),ZoneOffset.UTC))
      val kind=InstrumentationRegistry.getArguments().getString("phase38CpuKind")?:"overview"
      require(kind in listOf("overview","edit"))
      val before=(e.getTotalAssets() as FinancialResult.Success).value
      val id=java.util.UUID.nameUUIDFromBytes("phase38-cpu-probe".toByteArray())
      val account=com.mymoney.app.data.local.seed.DatabaseSeed.accountId("salary")
      val category=com.mymoney.app.data.local.seed.DatabaseSeed.categoryId(com.mymoney.app.domain.model.CategoryType.INCOME,"salary")
      val at=Instant.parse("2026-12-08T00:00:00Z")
      if(kind=="edit") assertTrue(e.recordIncome(id,account,category,1,at,"phase38-cpu-probe") is FinancialResult.Success)
      val deadline=android.os.SystemClock.elapsedRealtime()+45000;var count=0
      try {
        while(android.os.SystemClock.elapsedRealtime()<deadline) {
          if(kind=="overview") assertTrue(e.getOverview() is FinancialResult.Success)
          else { val h=checkNotNull(d.transactions().findById(id.toString())); assertTrue(e.editTransaction(h.id,h.updatedAt,account,category,if(count%2==0)2 else 1,at,"phase38-cpu-probe") is FinancialResult.Success) }
          count++
        }
      } finally {
        if(kind=="edit") { val h=checkNotNull(d.transactions().findById(id.toString())); assertTrue(e.deleteTransaction(h.id,h.updatedAt) is FinancialResult.Success); d.openHelper.writableDatabase.execSQL("DELETE FROM operation_tombstones WHERE operation_id=?",arrayOf(id.toString())) }
      }
      assertEquals(50000,d.transactions().countAll());assertFalse(d.transactions().hasInvalidLedger())
      assertEquals(before,(e.getTotalAssets() as FinancialResult.Success).value)
      println("PHASE38 CPU_WORKLOAD kind=$kind operations=$count dataset=50000")
    } finally {d.close()}
  }
}
