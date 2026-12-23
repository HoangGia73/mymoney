package com.mymoney.app.data.local

import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.platform.app.InstrumentationRegistry
import com.mymoney.app.data.local.database.MyMoneyDatabase
import com.mymoney.app.data.repository.FinancialRepository
import com.mymoney.app.domain.finance.BalanceCalculator
import kotlinx.coroutines.runBlocking
import org.json.*
import org.junit.Assert.*
import org.junit.Test

/** Standalone components, not exclusive spans inside Engine; do not add/subtract their medians. */
class Phase38ComponentProfileTest {
  @Test fun isolateReadAndReplayWork()=runBlocking {
    org.junit.Assume.assumeTrue("Explicit phase38 diagnostic",InstrumentationRegistry.getArguments().getString("phase38")=="true")
    val ctx=InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
    for(n in listOf(0,1000,10000,50000,100000)) {
      assertTrue(ctx.getDatabasePath("phase38-baseline-$n.db").exists())
      val d=MyMoneyDatabase.configure(Room.databaseBuilder(ctx,MyMoneyDatabase::class.java,"phase38-baseline-$n.db")).build()
      try {
        val repository=FinancialRepository(d);val metrics=JSONArray()
        suspend fun measure(name:String,block:suspend ()->Unit) {
          val values=JSONArray()
          repeat(33) { i -> val begin=System.nanoTime();block();val ms=(System.nanoTime()-begin)/1e6;if(i>=3) values.put(ms) }
          metrics.put(JSONObject().put("operation",name).put("samples_ms",values))
        }
        measure("validation_transaction") { d.withTransaction { repository.validateStorage() } }
        measure("timeline_materialization_transaction") { d.withTransaction { assertTrue(repository.timeline().size>=n) } }
        measure("headers_materialization_transaction") { d.withTransaction { assertEquals(n,repository.transactions().size) } }
        val accounts=d.accounts().listAll();val timeline=repository.timeline().groupBy { it.accountId }
        measure("checked_replay_preloaded") { accounts.forEach { a -> assertTrue(BalanceCalculator.balance(a.openingBalance,a.openingAt,timeline[a.id].orEmpty())>=0) } }
        ctx.openFileOutput("phase38-components-$n.json",0).use { it.write(JSONObject().put("dataset",n).put("warmups",3).put("samples",30).put("query_callback",false).put("metrics",metrics).toString(2).toByteArray()) }
      } finally {d.close()}
    }
  }
}
