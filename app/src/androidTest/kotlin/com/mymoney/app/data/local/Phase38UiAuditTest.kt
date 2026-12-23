package com.mymoney.app.data.local

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.mymoney.app.data.local.database.MyMoneyDatabase
import com.mymoney.app.data.repository.FinancialRepository
import com.mymoney.app.domain.finance.*
import com.mymoney.app.model.TransactionType
import com.mymoney.app.domain.model.LedgerDirection
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.time.*
import java.math.BigInteger

/** Post-UI audit and cleanup of the explicitly tagged QA probe, never the application DB. */
class Phase38UiAuditTest {
  @Test fun validateAndRemoveProbe()=runBlocking {
    val args=InstrumentationRegistry.getArguments()
    org.junit.Assume.assumeTrue("Host UI profiling protocol only",args.containsKey("phase38Size"))
    val n=checkNotNull(args.getString("phase38Size")).toInt(); require(n in listOf(0,1000,10000,50000,100000))
    val ctx=InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
    val d=MyMoneyDatabase.configure(Room.databaseBuilder(ctx,MyMoneyDatabase::class.java,"phase38-baseline-$n.db")).build()
    try {
      val engine=FinancialEngine(FinancialRepository(d),Clock.systemUTC())
      val headers=d.transactions().listAllChronological(); val probe=headers.filter { it.note=="phase38-ui-probe" }
      assertEquals(1,probe.size); assertEquals(n+1,headers.size)
      assertEquals(TransactionType.INCOME,probe.single().type); assertEquals(1L,probe.single().amount)
      val accounts=d.accounts().listAll(); val balances=accounts.associate { it.id to BigInteger.valueOf(it.openingBalance) }.toMutableMap()
      val groups=d.ledger().listTimeline().groupBy { it.transactionId }
      headers.forEach { h ->
        val legs=groups.getValue(h.id); assertEquals(if(h.type==TransactionType.TRANSFER)2 else 1,legs.size)
        legs.forEach { leg -> assertEquals(h.amount,leg.amount); balances[leg.accountId]=balances.getValue(leg.accountId)+BigInteger.valueOf(leg.amount)*(if(leg.direction==LedgerDirection.IN)BigInteger.ONE else BigInteger.valueOf(-1)); assertTrue(balances.getValue(leg.accountId).signum()>=0); balances.getValue(leg.accountId).longValueExact() }
      }
      fun <T> value(r:FinancialResult<T>)=(r as FinancialResult.Success).value
      accounts.forEach { a -> assertEquals(balances.getValue(a.id).longValueExact(),value(engine.getBalance(a.id))); if(!a.isActive) assertEquals(0L,value(engine.getBalance(a.id))) }
      assertEquals(balances.values.reduce(BigInteger::add).longValueExact(),value(engine.getTotalAssets()))
      val h=probe.single(); value(engine.deleteTransaction(h.id,h.updatedAt))
      d.openHelper.writableDatabase.execSQL("DELETE FROM operation_tombstones WHERE operation_id=?",arrayOf(h.id))
      assertEquals(n,d.transactions().countAll()); assertFalse(d.transactions().hasInvalidLedger())
      d.openHelper.writableDatabase.query("PRAGMA integrity_check").use { assertTrue(it.moveToFirst()); assertEquals("ok",it.getString(0)) }
      d.openHelper.writableDatabase.query("PRAGMA foreign_key_check").use { assertEquals(0,it.count) }
      ctx.openFileOutput("phase38-ui-validation-$n.json",0).use { it.write(JSONObject().put("dataset",n).put("probe_removed",true).put("status","PASS").toString().toByteArray()) }
    } finally { d.close() }
  }
}
