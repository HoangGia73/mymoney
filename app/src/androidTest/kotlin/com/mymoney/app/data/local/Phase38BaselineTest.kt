package com.mymoney.app.data.local

import android.os.Debug
import android.os.Process
import androidx.room.Room
import androidx.room.withTransaction
import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.test.platform.app.InstrumentationRegistry
import com.mymoney.app.data.local.database.MyMoneyDatabase
import com.mymoney.app.data.local.entity.*
import com.mymoney.app.data.local.seed.DatabaseSeed
import com.mymoney.app.data.repository.*
import com.mymoney.app.domain.account.*
import com.mymoney.app.domain.finance.*
import com.mymoney.app.domain.model.*
import com.mymoney.app.model.TransactionType
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.json.*
import org.junit.Assert.*
import org.junit.Test
import java.time.*
import java.util.UUID
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.ceil

/** Diagnostic benchmark only. All files are phase38 QA files, never the application singleton. */
class Phase38BaselineTest {
  private val ctx=InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
  private val args=InstrumentationRegistry.getArguments()
  private val now=Instant.parse("2026-12-08T00:00:00Z")
  private val start=Instant.parse("2022-01-09T17:00:00Z")
  private val opened=Instant.parse("2021-01-01T00:00:00Z")
  private val clock=Clock.fixed(now,ZoneOffset.UTC)
  private val ids=listOf("salary","savings","spending","cash").map(DatabaseSeed::accountId)
  private val zero=UUID.nameUUIDFromBytes("phase38/zero".toByteArray()).toString()
  private val pay=DatabaseSeed.categoryId(CategoryType.INCOME,"salary")
  private val food=DatabaseSeed.categoryId(CategoryType.EXPENSE,"food")
  private val queries=AtomicInteger()
  private val histogram=linkedMapOf<String,Int>()
  private fun open(file:String)=MyMoneyDatabase.configure(Room.databaseBuilder(ctx,MyMoneyDatabase::class.java,file))
    .setQueryCallback({ sql,_ -> queries.incrementAndGet(); synchronized(histogram) { histogram[sql]=1+(histogram[sql]?:0) } },Executor { it.run() }).build()
  private fun <T> ok(result:FinancialResult<T>):T=(result as? FinancialResult.Success)?.value ?: error("Financial failure: $result")
  private fun uid(key:String)=UUID.nameUUIDFromBytes("phase38/seed381/$key".toByteArray()).toString()
  private suspend fun generate(d:MyMoneyDatabase,n:Int) {
    DatabaseSeed.apply(d,opened)
    d.withTransaction {
      ids.take(3).forEach { id -> val a=checkNotNull(d.accounts().findById(id)); d.accounts().update(a.copy(openingBalance=1_000_000_000)) }
      val template=checkNotNull(d.accounts().findById(ids[0])); d.accounts().insert(template.copy(id=zero,name="QA zero",openingBalance=0,sortOrder=4))
      repeat(n) { i ->
        val t=start.plusMillis((now.minusSeconds(86400).toEpochMilli()-start.toEpochMilli())*i/maxOf(1,n-1))
        val k=(i-2).mod(5)
        val type=if(i==0) TransactionType.INCOME else if(i==1) TransactionType.EXPENSE else when(k) {0,4->TransactionType.INCOME;1->TransactionType.EXPENSE;else->TransactionType.TRANSFER}
        val amount=if(i<2) 10L else if(k==4) 1L else if(type==TransactionType.TRANSFER) 10L else 100L
        val from=if(i<2) ids[3] else if(k==3) ids[1] else if(k==4) ids[2] else ids[0]
        val to=if(k==3) ids[0] else ids[1]
        val category=when(type) {
          TransactionType.INCOME -> DatabaseSeed.categoryId(CategoryType.INCOME,listOf("salary","bonus","side-income")[i%3])
          TransactionType.EXPENSE -> DatabaseSeed.categoryId(CategoryType.EXPENSE,listOf("food","coffee","transport")[i%3])
          else -> null
        }
        val id=uid("$n/$i")
        d.transactions().insert(TransactionEntity(id,type,amount,category,t,"QA seed381 $i",createdAt=t,updatedAt=t))
        val first=LedgerEntryEntity(id=uid("leg/$n/$i/0"),transactionId=id,accountId=from,direction=if(type==TransactionType.INCOME) LedgerDirection.IN else LedgerDirection.OUT,amount=amount,createdAt=t)
        d.ledger().insertAll(if(type==TransactionType.TRANSFER) listOf(first,first.copy(id=uid("leg/$n/$i/1"),accountId=to,direction=LedgerDirection.IN)) else listOf(first))
      }
      val cash=checkNotNull(d.accounts().findById(ids[3])); d.accounts().update(cash.copy(isActive=false))
      val state=checkNotNull(d.appState().get()); d.appState().update(state.copy(accountSetupComplete=true))
    }
  }
  /** Independent exact replay, including each historical prefix and report windows. */
  private suspend fun validate(d:MyMoneyDatabase,e:FinancialEngine,n:Int):JSONObject {
    val accounts=d.accounts().listAll(); val balances=accounts.associate { it.id to java.math.BigInteger.valueOf(it.openingBalance) }.toMutableMap()
    val monthly=e.cycles.current(); val year=FinancialWindow(Instant.parse("2025-12-31T17:00:00Z"),Instant.parse("2026-12-31T17:00:00Z"))
    var income=0L; var expense=0L; var yi=0L; var ye=0L; var legs=0
    val headers=d.transactions().listAllChronological(); assertEquals(n,headers.size)
    // One joined timeline instead of N+1 validation queries in the benchmark harness.
    val timeline=d.ledger().listTimeline().groupBy { it.transactionId }
    headers.forEach { h ->
      val entries=timeline.getValue(h.id); legs+=entries.size
      assertEquals(if(h.type==TransactionType.TRANSFER) 2 else 1,entries.size)
      if(h.type==TransactionType.TRANSFER) { assertEquals(2,entries.map { it.accountId }.distinct().size); assertEquals(setOf(LedgerDirection.IN,LedgerDirection.OUT),entries.map { it.direction }.toSet()) }
      entries.forEach { leg ->
        assertTrue(leg.amount>0); assertEquals(h.amount,leg.amount)
        val account=accounts.single { it.id==leg.accountId }; assertTrue(h.occurredAt>=account.openingAt)
        val delta=java.math.BigInteger.valueOf(leg.amount)*(if(leg.direction==LedgerDirection.IN) java.math.BigInteger.ONE else java.math.BigInteger.valueOf(-1))
        balances[leg.accountId]=balances.getValue(leg.accountId)+delta
        assertTrue(balances.getValue(leg.accountId).signum()>=0); balances.getValue(leg.accountId).longValueExact()
      }
      if(h.type==TransactionType.INCOME) { if(h.occurredAt in monthly) income=Math.addExact(income,h.amount); if(h.occurredAt in year) yi=Math.addExact(yi,h.amount) }
      if(h.type==TransactionType.EXPENSE) { if(h.occurredAt in monthly) expense=Math.addExact(expense,h.amount); if(h.occurredAt in year) ye=Math.addExact(ye,h.amount) }
    }
    accounts.forEach { a -> assertEquals(balances.getValue(a.id).longValueExact(),ok(e.getBalance(a.id))); if(!a.isActive) assertEquals(0L,balances.getValue(a.id).longValueExact()) }
    assertEquals(balances.values.reduce(java.math.BigInteger::add).longValueExact(),ok(e.getTotalAssets()))
    assertEquals(income,ok(e.getCycleTotals(monthly)).income); assertEquals(expense,ok(e.getCycleTotals(monthly)).expense)
    assertEquals(yi,ok(e.getCycleTotals(year)).income); assertEquals(ye,ok(e.getCycleTotals(year)).expense)
    assertFalse(d.transactions().hasInvalidLedger())
    d.openHelper.writableDatabase.query("PRAGMA integrity_check").use { assertTrue(it.moveToFirst()); assertEquals("ok",it.getString(0)) }
    d.openHelper.writableDatabase.query("PRAGMA foreign_key_check").use { assertEquals(0,it.count) }
    return JSONObject().put("logical_transactions",n).put("physical_ledger_rows",legs).put("status","PASS").put("monthly_income",income).put("monthly_expense",expense)
  }
  @Test fun mixedDatasetBaseline()=runBlocking {
    org.junit.Assume.assumeTrue("Explicit phase38 benchmark run only",args.getString("phase38")=="true")
    val sizes=args.getString("phase38Size")?.let { listOf(it.toInt()) } ?: listOf(0,1000,10000,50000,100000)
    val samples=(args.getString("phase38Samples")?:"30").toInt(); require(samples>=30)
    for(n in sizes) {
      require(n in listOf(0,1000,10000,50000,100000))
      val file="phase38-baseline-$n.db"; ctx.deleteDatabase(file)
      var d=open(file)
      val report=JSONObject().put("seed",381).put("dataset",n).put("samples",samples).put("warmups",3).put("build","debug").put("query_callback",true)
      val metrics=JSONArray(); report.put("metrics",metrics)
      fun persist() { ctx.openFileOutput("phase38-results-$n.json",0).use { it.write(report.toString(2).toByteArray()) } }
      try {
        generate(d,n); var e=FinancialEngine(FinancialRepository(d),clock)
        report.put("before",validate(d,e,n)); persist()
        suspend fun bench(name:String,prepare:suspend ()->Unit={},cleanup:suspend ()->Unit={},block:suspend ()->Unit) {
          val times=mutableListOf<Double>(); val counts=mutableListOf<Int>(); val cpus=mutableListOf<Long>(); val gc=mutableListOf<Long>(); val heaps=mutableListOf<Long>(); var sql:Map<String,Int> = emptyMap()
          repeat(samples+3) { i ->
            prepare(); queries.set(0); synchronized(histogram) { histogram.clear() }
            val cpu=Process.getElapsedCpuTime(); val gcBefore=Debug.getRuntimeStat("art.gc.gc-count")?.toLongOrNull()?:-1
            val begin=System.nanoTime(); block(); val elapsed=(System.nanoTime()-begin)/1e6
            val count=queries.get(); val cpuDelta=Process.getElapsedCpuTime()-cpu
            if(i>=3) { times+=elapsed; counts+=count; cpus+=cpuDelta; gc+=(Debug.getRuntimeStat("art.gc.gc-count")?.toLongOrNull()?:-1)-gcBefore; heaps+=Runtime.getRuntime().totalMemory()-Runtime.getRuntime().freeMemory(); sql=synchronized(histogram) { histogram.toMap() } }
            cleanup()
          }
          val sorted=times.sorted(); val metric=JSONObject().put("operation",name).put("samples_ms",JSONArray(times)).put("query_counts",JSONArray(counts)).put("cpu_ms",JSONArray(cpus)).put("gc_counts",JSONArray(gc)).put("heap_endpoint_bytes",JSONArray(heaps))
            .put("min_ms",sorted.first()).put("p50_ms",sorted[sorted.size/2]).put("p95_ms",sorted[ceil(.95*sorted.size).toInt()-1]).put("max_ms",sorted.last()).put("query_histogram_last_sample",JSONObject(sql))
          metrics.put(metric); persist(); println("PHASE38 size=$n op=$name p95=${metric.getDouble("p95_ms")}")
        }
        bench("dashboard_snapshot") { ok(e.getOverview()) }
        bench("all_account_balances") { ok(e.observeBalances().first()) }
        bench("net_worth") { ok(e.getTotalAssets()) }
        bench("account_balance") { ok(e.getBalance(ids[0])) }
        bench("monthly_statistics") { ok(e.getCycleTotals()) }
        bench("yearly_statistics") { ok(e.getCycleTotals(FinancialWindow(Instant.parse("2025-12-31T17:00:00Z"),Instant.parse("2026-12-31T17:00:00Z")))) }
        bench("history_latest_250") { d.transactions().observeHistory(null,null,null,null,null,"").first() }
        bench("history_search") { d.transactions().observeHistory(null,null,null,null,null,"seed381 42").first() }
        bench("history_account") { d.transactions().observeHistory(null,ids[0],null,null,null,"").first() }
        bench("history_category") { d.transactions().observeHistory(null,null,food,null,null,"").first() }
        bench("history_dates") { d.transactions().observeHistory(null,null,null,e.cycles.current().startInclusive.toEpochMilli(),e.cycles.current().endExclusive.toEpochMilli(),"").first() }
        bench("transaction_detail",block={ d.transactions().observeRecord(uid("$n/0")).first() })
        val mutation=UUID.fromString(uid("mutation/$n"))
        suspend fun cleanup() { d.withTransaction { d.transactions().deleteById(mutation.toString()); d.openHelper.writableDatabase.execSQL("DELETE FROM operation_tombstones WHERE operation_id=?",arrayOf(mutation.toString())) } }
        bench("create_income",cleanup={cleanup()}) { ok(e.recordIncome(mutation,ids[0],pay,1,now)) }
        bench("create_expense",cleanup={cleanup()}) { ok(e.recordExpense(mutation,ids[0],food,1,now)) }
        bench("transfer",cleanup={cleanup()}) { ok(e.transfer(mutation,ids[0],ids[1],1,now)) }
        var target:TransactionEntity?=null
        suspend fun prepare() { ok(e.recordIncome(mutation,ids[0],pay,1,now)); target=d.transactions().findById(mutation.toString()) }
        bench("edit_transaction",prepare={prepare()},cleanup={cleanup()}) { ok(e.editTransaction(checkNotNull(target).id,target!!.updatedAt,ids[0],pay,2,now)) }
        bench("delete_transaction",prepare={prepare()},cleanup={cleanup()}) { ok(e.deleteTransaction(checkNotNull(target).id,target!!.updatedAt)) }
        val use=AccountManagementUseCase(AccountRepository(d),e,clock); val account=checkNotNull(d.accounts().findById(zero))
        val draft=AccountDraft(account.name,account.description,account.type,1,account.openingAt.atZone(FinanceZone).toLocalDate(),account.icon,account.color)
        bench("update_opening",cleanup={d.accounts().update(account)}) { assertTrue(use.updateAccount(zero,draft) is AccountResult.Success) }
        bench("archive_account",cleanup={d.accounts().update(account)}) { assertTrue(use.archive(zero) is AccountResult.Success) }
        report.put("after",validate(d,e,n))
        val plans=JSONObject()
        fun plan(name:String,sql:String,bind:Array<out Any?> = emptyArray()) { val rows=JSONArray(); d.openHelper.writableDatabase.query(SimpleSQLiteQuery("EXPLAIN QUERY PLAN $sql",bind)).use { c -> while(c.moveToNext()) rows.put(c.getString(3)) }; plans.put(name,rows) }
        plan("chronological","SELECT * FROM transactions ORDER BY occurred_at,created_at,id")
        plan("timeline","SELECT e.account_id,t.occurred_at,t.created_at,e.direction,e.amount FROM ledger_entries e JOIN transactions t ON t.id=e.transaction_id")
        plan("range","SELECT * FROM transactions WHERE occurred_at>=? AND occurred_at<? ORDER BY occurred_at DESC,id DESC",arrayOf(e.cycles.current().startInclusive.toEpochMilli(),e.cycles.current().endExclusive.toEpochMilli()))
        for(kind in listOf("unfiltered","account","category","dates","search")) {
          val parameters=mutableListOf<Any?>()
          val sql=Regex(":(type|accountId|categoryId|startMillis|endMillis|search|limit)").replace(PHASE38_HISTORY) { m -> parameters+=when(m.groupValues[1]) { "accountId"->if(kind=="account") ids[0] else null; "categoryId"->if(kind=="category") food else null; "startMillis"->if(kind=="dates") e.cycles.current().startInclusive.toEpochMilli() else null; "endMillis"->if(kind=="dates") e.cycles.current().endExclusive.toEpochMilli() else null; "search"->if(kind=="search") "seed381 42" else ""; "limit"->250; else->null }; "?" }
          plan("history_$kind",sql,parameters.toTypedArray())
        }
        report.put("query_plans",plans)
        val schema=JSONArray(); d.openHelper.writableDatabase.query("SELECT type,name,sql FROM sqlite_master WHERE type IN ('index','trigger','table') ORDER BY type,name").use { c -> while(c.moveToNext()) schema.put(JSONObject().put("type",c.getString(0)).put("name",c.getString(1)).put("sql",c.getString(2))) }; report.put("sqlite_schema",schema)
        val pragmas=JSONObject(); for(p in listOf("journal_mode","synchronous","wal_autocheckpoint","page_size","page_count","user_version")) d.openHelper.writableDatabase.query("PRAGMA $p").use { c -> if(c.moveToFirst()) pragmas.put(p,c.getString(0)) }; report.put("pragmas",pragmas)
        report.put("db_bytes",ctx.getDatabasePath(file).length()).put("wal_bytes",java.io.File(ctx.getDatabasePath(file).path+"-wal").length()).put("pss_kb",Debug.getPss())
        d.close(); bench("reopen_first_overview_os_cache_warm",prepare={d=open(file); e=FinancialEngine(FinancialRepository(d),clock)},cleanup={d.close()}) { ok(e.getOverview()) }
        report.put("completed",true); persist()
      } finally { d.close() }
    }
  }
}
