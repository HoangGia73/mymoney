package com.mymoney.app.data.local

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.mymoney.app.data.local.database.MyMoneyDatabase
import com.mymoney.app.data.local.seed.DatabaseSeed
import com.mymoney.app.data.repository.*
import com.mymoney.app.domain.account.*
import com.mymoney.app.domain.finance.*
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.json.*
import org.junit.Assert.*
import org.junit.Test
import java.time.*

class Phase38AccountDetailBenchmarkTest {
  @Test fun fullAccountHistoryReadModel()=runBlocking {
    org.junit.Assume.assumeTrue("Generate QA datasets and run explicitly",InstrumentationRegistry.getArguments().getString("phase38")=="true")
    val ctx=InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
    for(n in listOf(0,1000,10000,50000,100000)) {
      val file="phase38-baseline-$n.db";assertTrue(ctx.getDatabasePath(file).exists())
      val d=MyMoneyDatabase.configure(Room.databaseBuilder(ctx,MyMoneyDatabase::class.java,file)).build()
      try {
        val clock=Clock.fixed(Instant.parse("2026-12-08T00:00:00Z"),ZoneOffset.UTC)
        val engine=FinancialEngine(FinancialRepository(d),clock); val use=AccountManagementUseCase(AccountRepository(d),engine,clock)
        val id=DatabaseSeed.accountId("salary"); val count=d.ledger().countForAccount(id)
        val samples=JSONArray()
        repeat(33) { i ->
          val start=System.nanoTime(); val result=use.observeDetail(id).first(); val ms=(System.nanoTime()-start)/1e6
          val detail=(result as AccountResult.Success).value
          assertEquals(minOf(count,250),detail.history.size)
          assertEquals(count>250,detail.next!=null)
          if(i>=3) samples.put(ms)
        }
        // Check the complete ordered result outside the first-emission timer.
        val expected = d.transactions().observeForAccount(id).first().map { it.id }
        val seen = mutableListOf<String>()
        var cursor: HistoryCursor? = null
        do {
          val rows = AccountRepository(d).page(id, cursor, 250)
          seen.addAll(rows.map { it.id })
          cursor = rows.lastOrNull()?.let { HistoryCursor(it.occurredAt, it.createdAt, it.id) }
          assertTrue(seen.size <= count)
        } while (rows.size == 250)
        assertEquals(count, seen.size)
        assertEquals(expected, seen) // seed381 uses distinct occurrence times
        val report=JSONObject().put("dataset",n).put("history_rows",minOf(count,250)).put("total_rows",count).put("samples_ms",samples).put("warmups",3).put("query_callback",false)
        ctx.openFileOutput("phase38-account-detail-$n.json",0).use { it.write(report.toString(2).toByteArray()) }
      } finally {d.close()}
    }
  }
}
