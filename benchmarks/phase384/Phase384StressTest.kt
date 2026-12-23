package com.mymoney.app.data.local

import android.os.Debug
import android.os.Process
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.view.inspector.WindowInspector
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.AnnotatedString
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.mymoney.app.MainActivity
import com.mymoney.app.Probe
import com.mymoney.app.data.local.database.MyMoneyDatabase
import com.mymoney.app.data.local.seed.DatabaseSeed
import com.mymoney.app.data.repository.FinancialRepository
import com.mymoney.app.domain.finance.*
import com.mymoney.app.domain.model.FinancialWindow
import com.mymoney.app.model.asVnd
import java.io.File
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.UUID
import kotlinx.coroutines.Job
import kotlinx.coroutines.runBlocking
import org.junit.Test

/** Run only in the instrumented lab copy with its separate Room singleton. */
class Phase384StressTest {
  private val inst = InstrumentationRegistry.getInstrumentation()
  private val ctx = inst.targetContext.applicationContext
  private val args = InstrumentationRegistry.getArguments()
  private lateinit var scenario: ActivityScenario<MainActivity>
  private var other: ActivityScenario<com.mymoney.app.Phase38BenchmarkActivity>? = null
  private lateinit var db: MyMoneyDatabase
  private val output = File(ctx.filesDir, "phase384.csv")
  private val zone = ZoneId.of("Asia/Ho_Chi_Minh")
  private val start = LocalDate.now(zone).let { it.withDayOfMonth(10).minusMonths(if (it.dayOfMonth < 10) 1 else 0) }
  private val salary = DatabaseSeed.accountId("salary")
  private val savings = DatabaseSeed.accountId("savings")
  private var round = 0
  private var screens = 0
  private var longest = 0L
  private var maxGap = 0L
  private var delayed = 0
  private var stalled = 0
  private var lastBeat = 0L
  private val handler = android.os.Handler(android.os.Looper.getMainLooper())
  private val traces = File(ctx.filesDir, "phase384-main.txt")
  private val sampler = Thread({
    val main = handler.looper.thread
    try {
      while (!Thread.currentThread().isInterrupted) {
        Thread.sleep(500)
        val previous = synchronized(beat) { lastBeat }
        val ms = SystemClock.uptimeMillis()
        if (previous!=0L && ms-previous>=1000) {
          val frames = main.stackTrace.take(45).joinToString("\n")
          traces.appendText("uptime_ms=$ms gap_ms=${ms-previous}\n$frames\n\n")
        }
      }
    } catch (_: InterruptedException) {
      // End of the test.
    }
  }, "phase384-sampler")
  private val beat = object : Runnable {
    override fun run() {
      val now = SystemClock.uptimeMillis()
      synchronized(this) {
        if (lastBeat != 0L) {
          maxGap = maxOf(maxGap, now-lastBeat)
          if (now-lastBeat>=700) delayed++
          if (now-lastBeat>=5000) stalled++
        }
        lastBeat = now
      }
      handler.postDelayed(this, 100)
    }
  }

  private fun sample(group: String, retired: Int = -1) {
    val info = Debug.MemoryInfo()
    Debug.getMemoryInfo(info)
    val runtime = Runtime.getRuntime()
    val rss = File("/proc/self/status").useLines { lines ->
      lines.first { it.startsWith("VmRSS:") }.filter { it.isDigit() }
    }
    val row = listOf(SystemClock.elapsedRealtime(), Process.getElapsedCpuTime(), group, round, screens,
      rss, info.totalPss, (runtime.totalMemory()-runtime.freeMemory())/1024, Debug.getNativeHeapAllocatedSize()/1024,
      Debug.getRuntimeStat("art.gc.bytes-allocated"), Debug.getRuntimeStat("art.gc.gc-count"),
      Probe.queries.get(), Probe.compositions.get(), File("/proc/self/fd").list()?.size,
      File("/proc/self/task").list()?.size, retired, longest) + synchronized(beat) { listOf(maxGap,delayed,stalled) }
    output.appendText(row.joinToString(",")+"\n")
  }

  private fun nodes() = buildList {
    fun visit(node: SemanticsNode) {
      add(node)
      node.children.forEach(::visit)
    }
    fun root(v: View) {
      if (v is RootForTest) visit(v.semanticsOwner.rootSemanticsNode)
      else if (v is ViewGroup) for (i in 0 until v.childCount) root(v.getChildAt(i))
    }
    WindowInspector.getGlobalWindowViews().forEach(::root)
  }

  private fun SemanticsNode.labels() = config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
    config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()

  private fun waitFor(step: String, action: (List<SemanticsNode>) -> Boolean) {
    val begin = SystemClock.uptimeMillis()
    do {
      var ready = false
      other?.onActivity { ready = action(nodes()) } ?: scenario.onActivity { ready = action(nodes()) }
      val ms = SystemClock.uptimeMillis()-begin
      check(ms < 20000) { "Timeout $step at round $round after $screens screens" }
      if (ready) {
        longest = maxOf(longest, ms)
        return
      }
      SystemClock.sleep(32)
    } while (true)
  }

  private fun see(label: String, vararg amounts: Long) {
    waitFor("screen $label") { list ->
      val values = list.flatMap { it.labels() }.toMutableList()
      label in values && amounts.all { values.remove(it.asVnd()) }
    }
  }

  private fun tap(label: String, times: Int = 1) {
    waitFor("click $label") { list ->
      val action = list.lastOrNull { label in it.labels() && SemanticsProperties.Disabled !in it.config &&
        SemanticsActions.OnClick in it.config }?.config?.getOrNull(SemanticsActions.OnClick)?.action ?: return@waitFor false
      repeat(times) { check(action()) }
      true
    }
  }

  private fun input(value: String, last: Boolean = false) {
    waitFor("editable") { list ->
      val fields = list.filter { SemanticsActions.SetText in it.config }
      if (fields.isEmpty()) return@waitFor false
      val field = if (last) fields.last() else fields.first()
      check(field.config[SemanticsActions.SetText].action!!(AnnotatedString(value)))
      true
    }
  }

  private fun scroll(index: Int) {
    waitFor("scroll") { list ->
      val node = list.firstOrNull { SemanticsActions.ScrollToIndex in it.config } ?: return@waitFor false
      check(node.config[SemanticsActions.ScrollToIndex].action!!(index))
      true
    }
  }

  private fun back() = scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
  private fun choose(field: String, option: String) {
    tap(field)
    tap(option)
    waitFor("selection $field") { list ->
      list.any { field in it.labels() && option in it.labels() } &&
        list.none { option in it.labels() && field !in it.labels() && SemanticsActions.OnClick in it.config }
    }
  }
  private fun tab(label: String, ready: String) {
    tap(label)
    see(ready)
    screens++
  }

  private data class Totals(val assets: Long, val bank: Long, val income: Long, val expense: Long,
    val bankIncome: Long, val bankExpense: Long, val label: String)

  // Independent of Engine, DAO ordering, cycle helper and overview. Verify every prefix.
  private suspend fun audit(n: Int, offset: Int = 0): Totals {
    val sql = db.openHelper.writableDatabase
    sql.query("PRAGMA integrity_check").use { check(it.moveToFirst() && it.getString(0)=="ok" && !it.moveToNext()) }
    sql.query("PRAGMA foreign_key_check").use { check(!it.moveToFirst()) }
    val from = start.minusMonths(offset.toLong())
    val until = from.plusMonths(1)
    val window = FinancialWindow(from.atStartOfDay(zone).toInstant(), until.atStartOfDay(zone).toInstant())
    val balances = db.accounts().listAll().associate { a ->
      check(a.openingBalance == if (a.id in listOf(salary, savings, DatabaseSeed.accountId("spending"))) 1000000000L else 0L)
      check(a.openingAt == Instant.parse("2021-01-01T00:00:00Z"))
      a.id to a.openingBalance
    }.toMutableMap()
    check(balances.size == 5)
    var income = 0L
    var expense = 0L
    var bi = 0L
    var be = 0L
    var count = 0
    var legs = 0
    val recent = ArrayDeque<String>()
    sql.query("""SELECT t.id,t.type,t.amount,t.occurred_at,l.account_id,l.direction,l.amount
      FROM transactions t LEFT JOIN ledger_entries l ON t.id=l.transaction_id
      ORDER BY t.occurred_at,t.created_at,t.id,l.direction""").use { c ->
      var last = ""
      var pending: String? = null
      while (c.moveToNext()) {
        val id = c.getString(0)
        val type = c.getString(1)
        val amount = c.getLong(2)
        val account = c.getString(4)
        val incoming = c.getString(5) == "IN"
        check(amount > 0 && c.getLong(6)==amount && c.getString(5) in listOf("IN","OUT"))
        if (id != last) {
          check(pending == null)
          val expected = UUID.nameUUIDFromBytes("phase38/seed381/$n/$count".toByteArray()).toString()
          check(id == expected)
          count++
          recent.addFirst(id)
          if (recent.size > 5) recent.removeLast()
          last=id
          when (type) {
            "TRANSFER" -> { check(incoming); pending=account }
            "INCOME" -> check(incoming)
            "EXPENSE" -> check(!incoming)
            else -> error("Unexpected fixture type")
          }
          val at = Instant.ofEpochMilli(c.getLong(3))
          if (at >= window.startInclusive && at < window.endExclusive) {
            if (type=="INCOME") { income+=amount; if (account==salary) bi+=amount }
            if (type=="EXPENSE") { expense+=amount; if (account==salary) be+=amount }
          }
        } else {
          check(type=="TRANSFER" && pending!=null && pending!=account && !incoming)
          pending=null
        }
        val next = Math.addExact(balances.getValue(account), if (incoming) amount else -amount)
        check(next >= 0)
        balances[account]=next
        legs++
      }
      check(pending == null && count == n && legs == if (n==0) 0 else 14*n/10-1)
    }
    val engine = FinancialEngine(FinancialRepository(db))
    val actual = (engine.getOverview(window) as FinancialResult.Success).value
    val assets = balances.values.reduce(Math::addExact)
    check(actual.totalAssets == assets && actual.income == income && actual.expense == expense)
    check(actual.accounts.size==4 && actual.accounts.all { it.balance==balances[it.id] })
    check(actual.recentTransactions.map { it.id } == recent.toList())
    val fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy")
    return Totals(assets, balances.getValue(salary), income, expense, bi, be,
      "${from.format(fmt)} – ${until.minusDays(1).format(fmt)}")
  }

  private fun stats(t: Totals) {
    // The same date string is also in the dialog, and two cycles can have identical totals.
    waitFor("selected cycle") { list ->
      list.any { t.label in it.labels() && "Chu kỳ tài chính" in it.labels() } &&
        list.none { t.label in it.labels() && SemanticsProperties.Selected in it.config }
    }
    see("Chênh lệch thu chi", t.income, t.expense, t.income-t.expense)
  }

  private fun navigate(t: Totals, previous: Totals, n: Int) {
    see("Xem tất cả", t.assets, t.income, t.expense)
    tab("Ví tiền", "Tổng số dư")
    see("Techcombank", t.assets, t.bank)
    tap("Techcombank")
    see("Số dư khả dụng", t.bank, 1000000000L, t.bankIncome, t.bankExpense)
    back()
    see("Tổng số dư")
    sample("wallet")
    tab("Thống kê", "Chênh lệch thu chi")
    stats(t)
    tap("Chu kỳ tài chính")
    tap(previous.label)
    stats(previous)
    tap("Chu kỳ tài chính")
    tap(t.label)
    stats(t)
    sample("statistics")
    tab("Cài đặt","Giao diện")
    tab("Trang chủ","Xem tất cả")
    tab("Thêm","Số tiền (VND)")
    scenario.onActivity { activity ->
      repeat(2) { activity.onBackPressedDispatcher.onBackPressed() }
    }
    see("Xem tất cả")
    tab("Cài đặt","Giao diện")
    tab("Thêm","Số tiền (VND)")
    back()
    see("Giao diện")
    tab("Trang chủ","Xem tất cả")
    tap("Xem tất cả")
    see("Lịch sử giao dịch")
    tap("Tất cả")
    if (n>0) {
      see("QA seed381 ${n-1}")
      scroll(12)
      waitFor("page moved") { nodes ->
        val labels = nodes.flatMap { it.labels() }
        "QA seed381 ${n-1}" !in labels && labels.any { it.startsWith("QA seed381") }
      }
      scroll(0)
      see("QA seed381 ${n-1}")
    } else see("Chưa có giao dịch")
    tap("Kỳ này")
    see("Chưa có giao dịch")
    tab("Trang chủ","Xem tất cả")
    sample("history")
  }

  private suspend fun mutate(n: Int, t: Totals) {
    val kind = listOf("Thu nhập","Chi tiêu","Chuyển tiền")[round%3]
    val note = "QA384-$round"
    tab("Thêm","Số tiền (VND)")
    tap(kind)
    input("17")
    choose(if (round%3==2) "Tài khoản nguồn" else "Tài khoản", "Techcombank")
    if (round%3==2) {
      choose("Tài khoản đích","Techcombank tích lũy")
    } else {
      choose("Danh mục",if (round%3==0) "Lương" else "Ăn uống")
    }
    input(note,true)
    tap("Lưu giao dịch", if (round%2==0) 2 else 10)
    see("Lịch sử giao dịch")
    see(note)
    sample("save")
    val first = db.transactions().listAllChronological().last()
    check(first.note==note && first.amount==17L && db.transactions().countAll()==n+1)
    tap(note)
    see("Chỉnh sửa")
    tap("Chỉnh sửa")
    see("Chỉnh sửa giao dịch")
    input("23")
    see("Số tiền (VND)",23L)
    tap("Lưu giao dịch",3)
    see("Chỉnh sửa",23L)
    val changed = checkNotNull(db.transactions().findById(first.id))
    check(changed.amount==23L && changed.note==note)
    val add = if (round%3==0) 23L else 0L
    val sub = if (round%3==1) 23L else 0L
    val delta = if (round%3==2) 23L else 0L
    val engine = FinancialEngine(FinancialRepository(db))
    val view = (engine.getOverview() as FinancialResult.Success).value
    check(view.totalAssets==t.assets+add-sub && view.income==t.income+add && view.expense==t.expense+sub)
    check(view.accounts.single { it.id==salary }.balance==t.bank+add-sub-delta)
    val entries = db.ledger().listTimeline().filter { it.transactionId==first.id }
    check(entries.size==(if (delta==0L) 1 else 2) && entries.all { it.amount==23L })
    check(entries.single { it.accountId==salary }.direction.name==if (add>0) "IN" else "OUT")
    if (delta>0) check(entries.single { it.accountId==savings }.direction.name=="IN")
    sample("edit")
    tab("Trang chủ","Xem tất cả")
    see("Xem tất cả",view.totalAssets,view.income,view.expense)
    tab("Thống kê","Chênh lệch thu chi")
    stats(t.copy(income=t.income+add,expense=t.expense+sub))
    tab("Ví tiền","Tổng số dư")
    see("Techcombank", view.totalAssets, t.bank+add-sub-delta)
    tab("Trang chủ","Xem tất cả")
    tap(note)
    see("Chỉnh sửa")
    tap("Xóa")
    see("Xóa giao dịch?")
    tap("Xóa")
    see("Chưa có giao dịch")
    check(db.transactions().findById(first.id)==null)
    db.openHelper.writableDatabase.query("SELECT count(*) FROM operation_tombstones WHERE operation_id=?", arrayOf(first.id)).use {
      check(it.moveToFirst() && it.getInt(0)==1)
    }
    tab("Trang chủ","Xem tất cả")
    see("Xem tất cả",t.assets,t.income,t.expense)
    sample("delete")
  }

  private fun released(retired: Int) {
    inst.waitForIdleSync()
    repeat(4) {
      Runtime.getRuntime().gc()
      SystemClock.sleep(250)
      val old = Probe.generations.take(retired).flatten()
      check(old.none { (it.get() as? Job)?.isActive == true })
      if (old.none { it.get()!=null }) {
        sample("released",retired)
        return
      }
    }
    sample("retained",retired)
    error("Retained after GC: "+Probe.generations.take(retired).flatten().mapNotNull { it.get()?.javaClass?.simpleName })
  }

  // Host kills the app while a Room callback holds the worker at the specified statement.
  // The marker carries only the checkpoint name, never bind values or SQL.
  @Test fun interruption() = runBlocking {
    val point = checkNotNull(args.getString("point"))
    val verify = args.getString("stage") == "verify"
    val note = "QA384-original"
    val id = UUID.nameUUIDFromBytes(note.toByteArray())
    val committed = point in listOf("saved","edit","delete","history","statistics")
    if (!verify) ctx.deleteDatabase("phase384-stress.db")
    db = MyMoneyDatabase.getInstance(ctx)
    val engine = FinancialEngine(FinancialRepository(db))
    if (!verify) {
      Phase38BaselineTest().generate(db,0)
      if (committed) {
        val pay = DatabaseSeed.categoryId(com.mymoney.app.domain.model.CategoryType.INCOME, "salary")
        val at = Instant.ofEpochMilli(System.currentTimeMillis()).minusSeconds(120)
        check(engine.recordIncome(id, salary, pay, 41, at, note) is FinancialResult.Success)
      }
    }
    scenario = ActivityScenario.launch(MainActivity::class.java)
    try {
      val increment = if (committed) 41L else 0L
      see("Xem tất cả",3000000000L+increment,increment,0L)
      if (committed) see(note)
      if (verify) {
        val sql = db.openHelper.writableDatabase
        sql.query("PRAGMA integrity_check").use { check(it.moveToFirst() && it.getString(0)=="ok" && !it.moveToNext()) }
        sql.query("PRAGMA foreign_key_check").use { check(!it.moveToFirst()) }
        sql.query("SELECT count(*) FROM operation_tombstones").use { check(it.moveToFirst() && it.getInt(0)==0) }
        check(db.transactions().countAll()==if (committed) 1 else 0)
        val legs = db.ledger().listTimeline()
        if (committed) {
          check(db.transactions().findById(id.toString())?.amount==41L)
          check(legs.single().transactionId==id.toString() && legs.single().accountId==salary && legs.single().amount==41L)
        } else check(legs.isEmpty())
        val snapshot = (engine.getOverview() as FinancialResult.Success).value
        check(snapshot.accounts.single { it.id==salary }.balance==1000000000L+increment)
        check(snapshot.accounts.single { it.id==savings }.balance==1000000000L)
        check(snapshot.totalAssets==3000000000L+increment && snapshot.income==increment && snapshot.expense==0L)
        tab("Ví tiền","Tổng số dư")
        see("Techcombank",snapshot.totalAssets,1000000000L+increment)
        tab("Thống kê","Chênh lệch thu chi")
        see("Chênh lệch thu chi",increment,0L,increment)
      } else {
        val gate = java.util.concurrent.CountDownLatch(1)
        fun mark() {
          ctx.openFileOutput("phase384-ready",0).use { it.write(point.toByteArray()); it.fd.sync() }
          gate.countDown()
        }
        fun arm(matches: (String) -> Boolean) {
          Probe.onQuery = { sql ->
            if (matches(sql.lowercase().replace("`",""))) {
              mark()
              Thread.sleep(30000)
              error("Host did not kill at $point")
            }
          }
        }
        fun stopOnLeg() = arm { "insert" in it && "into ledger_entries" in it }
        when (point) {
          "saved" -> mark()
          "draft","save","transfer" -> {
            tab("Thêm","Số tiền (VND)")
            val transfer = point=="transfer"
            tap(if (transfer) "Chuyển tiền" else "Thu nhập")
            input("17")
            see("Số tiền (VND)",17L)
            if (point=="draft") mark() else {
              choose(if (transfer) "Tài khoản nguồn" else "Tài khoản","Techcombank")
              if (transfer) choose("Tài khoản đích","Techcombank tích lũy") else choose("Danh mục","Lương")
              stopOnLeg()
              tap("Lưu giao dịch",3)
            }
          }
          "edit","delete" -> {
            tap(note)
            see("Chỉnh sửa")
            if (point=="edit") {
              tap("Chỉnh sửa")
              see("Chỉnh sửa giao dịch")
              input("73")
              see("Số tiền (VND)",73L)
              stopOnLeg()
              tap("Lưu giao dịch")
            } else {
              tap("Xóa")
              see("Xóa giao dịch?")
              arm { "delete from transactions" in it }
              tap("Xóa")
            }
          }
          "statistics" -> {
            val current = auditLabel(start)
            tab("Thống kê","Chênh lệch thu chi")
            tap(current)
            arm { "as transactionid" in it && "join transactions" in it }
            tap(auditLabel(start.minusMonths(1)))
          }
          "history" -> {
            arm { "as destinationid" in it && "limit" in it }
            tap("Xem tất cả")
          }
          else -> error("Unknown interruption")
        }
        check(gate.await(20,java.util.concurrent.TimeUnit.SECONDS))
        SystemClock.sleep(30000)
        error("Host did not terminate")
      }
    } finally {
      Probe.onQuery = null
      scenario.close()
      db.close()
    }
  }

  private fun auditLabel(date: LocalDate): String {
    val fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy")
    return "${date.format(fmt)} – ${date.plusMonths(1).minusDays(1).format(fmt)}"
  }

  @Test fun prepareDiagnostics() = runBlocking {
    for (n in listOf(50000,100000)) {
      val file = "phase38-baseline-$n.db"
      ctx.deleteDatabase(file)
      val database = MyMoneyDatabase.configure(androidx.room.Room.databaseBuilder(ctx,MyMoneyDatabase::class.java,file)).build()
      try {
        Phase38BaselineTest().generate(database,n)
        check(database.transactions().countAll()==n && !database.transactions().hasInvalidLedger())
      } finally { database.close() }
    }
  }

  @Test fun saveAuditProbe() {
    val n = checkNotNull(args.getString("size")).toInt()
    check(n in listOf(0,1000,10000) && ctx.getDatabasePath("phase38-baseline-$n.db").exists())
    val intent = android.content.Intent(ctx,com.mymoney.app.Phase38BenchmarkActivity::class.java).putExtra("dataset",n)
    // Run the existing host audit on the original fixture, not the stress copy.
    ActivityScenario.launch<com.mymoney.app.Phase38BenchmarkActivity>(intent).use { qa ->
      // This helper uses the global Compose windows, anchored to the benchmark Activity.
      other = qa
      see("Xem tất cả")
      tap("Thêm")
      tap("Thu nhập")
      input("1")
      choose("Tài khoản","Techcombank")
      choose("Danh mục","Lương")
      input("phase38-ui-probe",true)
      tap("Lưu giao dịch",2)
      see("Lịch sử giao dịch")
      see("phase38-ui-probe")
    }
  }

  @Test fun continuousUse() = runBlocking {
    val n = checkNotNull(args.getString("size")).toInt()
    val seconds = checkNotNull(args.getString("seconds")).toLong()
    check(n in listOf(0,1000,10000) && seconds>=0)
    output.writeText("elapsed_ms,cpu_ms,group,round,tabs,rss_kb,pss_kb,java_kb,native_kb,allocated_bytes,gc,sql,composition,fd,threads,retired,longest_wait_ms,heartbeat_gap_ms,gaps700,gaps5000\n")
    ctx.deleteDatabase("phase384-stress.db")
    db = MyMoneyDatabase.getInstance(ctx)
    Phase38BaselineTest().generate(db,n)
    val current = audit(n)
    val previous = audit(n,1)
    sample("before")
    traces.writeText("Main thread, sampled after a 1 s heartbeat gap\n")
    sampler.start()
    handler.post(beat)
    try {
      scenario=ActivityScenario.launch(MainActivity::class.java)
      see("Xem tất cả")
      sample("startup")
      SystemClock.sleep(2000)
      sample("idle_start")
      SystemClock.sleep(10000)
      sample("idle_end")
      val begin = SystemClock.elapsedRealtime()
      sample("start")
      do {
        navigate(current,previous,n)
        mutate(n,current)
        check(current == audit(n))
        round++
        sample("audit")
        if (round%5==1) {
          scenario.moveToState(Lifecycle.State.CREATED)
          SystemClock.sleep(1000)
          sample("background_start")
          SystemClock.sleep(if (round==1) 10000 else 2000)
          sample("background_end")
          scenario.moveToState(Lifecycle.State.RESUMED)
          see("Xem tất cả",current.assets)
          scenario.recreate()
          see("Xem tất cả",current.assets)
          released(Probe.generations.size-1)
        }
      } while (round<3 || SystemClock.elapsedRealtime()-begin < seconds*1000)
      check(seconds < 900 || screens>=100)
      sample("end")
      check(current == audit(n) && previous==audit(n,1))
      scenario.close()
      released(Probe.generations.size)
      db.close()
      check(!db.isOpen)
      sample("after")
    } finally {
      sampler.interrupt()
      sampler.join()
      handler.removeCallbacks(beat)
      if (::scenario.isInitialized) scenario.close()
      db.close()
    }
  }
}
