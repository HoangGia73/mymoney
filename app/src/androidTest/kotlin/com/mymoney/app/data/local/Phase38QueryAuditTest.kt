package com.mymoney.app.data.local

import androidx.room.Room
import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.test.platform.app.InstrumentationRegistry
import com.mymoney.app.data.local.database.MyMoneyDatabase
import com.mymoney.app.data.local.seed.DatabaseSeed
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.json.*
import org.junit.Assert.*
import org.junit.Test

class Phase38QueryAuditTest {
  @Test fun actualAndroidQueryPlans()=runBlocking {
    org.junit.Assume.assumeTrue("Generate QA datasets and run explicitly",InstrumentationRegistry.getArguments().getString("phase38")=="true")
    val ctx=InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
    val result=JSONArray()
    for(n in listOf(0,1000,10000,50000,100000)) {
      assertTrue("Generate benchmark dataset first",ctx.getDatabasePath("phase38-baseline-$n.db").exists())
      val queries = java.util.concurrent.ConcurrentHashMap<String, List<Any?>>()
      val d=MyMoneyDatabase.configure(Room.databaseBuilder(ctx,MyMoneyDatabase::class.java,"phase38-baseline-$n.db"))
        .setQueryCallback({ sql, args ->
          if (sql.trimStart().startsWith("SELECT") && sql.contains("transactions")) queries[sql] = args.toList()
        }, java.util.concurrent.Executor { it.run() }).build()
      try {
        val plans=JSONObject().put("dataset",n)
        fun plan(name:String,sql:String,bind:Array<out Any?> = emptyArray()) {
          val rows=JSONArray();d.openHelper.writableDatabase.query(SimpleSQLiteQuery("EXPLAIN QUERY PLAN $sql",bind)).use { c -> while(c.moveToNext()) rows.put(c.getString(3)) };plans.put(name,rows)
        }
        plan("invalid_ledger",PHASE38_INVALID_LEDGER)
        val account=DatabaseSeed.accountId("salary");val bound=mutableListOf<Any?>()
        val sql=Regex(":accountId").replace(PHASE38_ACCOUNT_HISTORY) { bound+=account;"?" }
        plan("account_history",sql,bound.toTypedArray())
        plan("latest_booking","SELECT MAX(created_at) FROM transactions WHERE occurred_at=?",arrayOf(1794000000000L))
        val info=JSONArray();d.openHelper.writableDatabase.query("PRAGMA index_list('transactions')").use { c -> while(c.moveToNext()) info.put(JSONObject().put("name",c.getString(1)).put("unique",c.getInt(2))) }; plans.put("transaction_indexes",info)
        d.openHelper.writableDatabase.query("SELECT sqlite_version()").use { assertTrue(it.moveToFirst()); plans.put("sqlite_version",it.getString(0)) }
        assertFalse(d.transactions().hasInvalidLedger())
        val dao = d.transactions()
        dao.observeHistory(null, null, null, null, null, "").first()
        dao.observeRecord("qa").first()
        dao.accountPage(account, 251, Long.MAX_VALUE, Long.MAX_VALUE, null)
        dao.accountAmounts(account, java.time.Instant.EPOCH, java.time.Instant.ofEpochMilli(1800000000000))
        dao.categoryIds()
        dao.recent()
        dao.proposed("qa")
        dao.reporting(0L, 1800000000000L)
        assertTrue(queries.size >= 9)
        val actual = JSONObject()
        for ((statement, args) in queries) {
          val rows = JSONArray()
          d.openHelper.writableDatabase.query(SimpleSQLiteQuery("EXPLAIN QUERY PLAN $statement", args.toTypedArray())).use { c ->
            while (c.moveToNext()) rows.put(c.getString(3))
          }
          actual.put(statement, rows)
        }
        plans.put("phase382_room_sql", actual)
        result.put(plans)
      } finally { d.close() }
    }
    ctx.openFileOutput("phase38-extra-query-plans.json",0).use { it.write(result.toString(2).toByteArray()) }
  }
}
