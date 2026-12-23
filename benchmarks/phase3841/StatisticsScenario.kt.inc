// Compiled inside the isolated copy of Phase384StressTest only.
  @Test fun cycleStress() = runBlocking {
    val host = checkNotNull(args.getString("gpu")) == "host"
    val reopen = args.getString("reopen") == "true"
    check(!reopen || !host)
    val n = 1000
    val switches = File(ctx.filesDir, "switches.csv")
    switches.writeText("elapsed_ms,batch,index,result,action_ms,cancelled,stats_commits,chart_draws,main_sql\n")
    output.writeText("elapsed_ms,cpu_ms,group,round,tabs,rss_kb,pss_kb,java_kb,native_kb,allocated_bytes,gc,sql,composition,fd,threads,retired,longest_wait_ms,heartbeat_gap_ms,gaps700,gaps5000\n")
    traces.writeText("Main thread, sampled after a 1 s heartbeat gap\n")
    if (reopen) check(ctx.getDatabasePath("phase384-stress.db").isFile)
    else ctx.deleteDatabase("phase384-stress.db")
    db = MyMoneyDatabase.getInstance(ctx)
    if (!reopen) Phase38BaselineTest().generate(db,n)
    val cycles = (0..3).map { audit(n,it) }
    val current = cycles.first()
    var batch = 0
    fun record(index: Int, result: String, since: Long) {
      val now = SystemClock.elapsedRealtime()
      switches.appendText(listOf(now,batch,index,result,now-since,Probe.cancelled.get(),
        Probe.stats.get(),Probe.draws.get(),Probe.mainSql.get()).joinToString(",")+"\n")
    }
    fun select(index: Int): Long {
      val since = SystemClock.elapsedRealtime()
      tap("Chu kỳ tài chính")
      tap(cycles[index].label)
      return since
    }
    fun burst() {
      for (index in 1..3) {
        val since = select(index)
        stats(cycles[index])
        record(index,"verified",since)
      }
      // Keep exactly one query pending on the Room worker until the next UI choice.
      val entered = java.util.concurrent.CountDownLatch(1)
      val release = java.util.concurrent.CountDownLatch(1)
      val onTime = java.util.concurrent.CompletableFuture<Boolean>()
      val seconds = java.util.concurrent.TimeUnit.SECONDS
      Probe.onQuery = { raw ->
        val sql = raw.lowercase().replace("`","")
        if ("as transactionid" in sql && "join transactions" in sql && entered.count==1L) {
          val worker = Thread.currentThread() != handler.looper.thread
          entered.countDown()
          // Report back to JUnit. Throwing in Room's callback crashes the process.
          onTime.complete(worker && release.await(5,seconds))
        }
      }
      val before: Int
      val backAt: Long
      try {
        val since = select(1)
        check(entered.await(5,seconds)) { "No pending ledger query" }
        waitFor("loading without previous totals") { list ->
          list.any { cycles[1].label in it.labels() && "Chu kỳ tài chính" in it.labels() } &&
            list.none { "Chênh lệch thu chi" in it.labels() || SemanticsProperties.Selected in it.config && cycles[1].label in it.labels() }
        }
        before = Probe.cancelled.get()
        record(1,"loading",since)
        backAt = select(0)
      } finally {
        Probe.onQuery = null
        release.countDown()
      }
      check(onTime.get(5,seconds)) { "Selection failed to supersede pending query on worker" }
      stats(current)
      check(Probe.cancelled.get()>before) { "Previous cycle flow did not cancel" }
      record(0,"verified",backAt)
    }
    sampler.start()
    handler.post(beat)
    try {
      scenario = ActivityScenario.launch(MainActivity::class.java)
      see("Xem tất cả",current.assets,current.income,current.expense)
      tab("Thống kê","Chênh lệch thu chi")
      stats(current)
      sample("start")
      val begin = SystemClock.elapsedRealtime()
      var loops = 0
      do {
        if (batch<10 && SystemClock.elapsedRealtime()-begin >= batch*60000L) {
          batch++
          burst()
          sample("burst")
          scenario.moveToState(Lifecycle.State.CREATED)
          sample("background")
          scenario.moveToState(Lifecycle.State.RESUMED)
          stats(current)
          sample("resumed")
        }
        tab("Trang chủ","Xem tất cả")
        see("Xem tất cả",current.assets,current.income,current.expense)
        if (!reopen && loops < (if (host) 3 else 2)) {
          // Include a transfer on each renderer.
          round = if (host) loops else loops+1
          mutate(n,current)
          check(audit(n)==current)
          round = loops+1
          sample("audit")
        }
        tab("Ví tiền","Tổng số dư")
        see("Techcombank",current.assets,current.bank)
        tap("Techcombank")
        see("Số dư khả dụng",current.bank,1000000000L,current.bankIncome,current.bankExpense)
        back()
        see("Tổng số dư")
        tab("Thống kê","Chênh lệch thu chi")
        stats(current)
        if (++loops%10==0) sample("navigate")
      } while (SystemClock.elapsedRealtime()-begin<600000L || batch<10)
      sample("end")
      check(Probe.mainSql.get()==0)
      check(Probe.draws.get()>0)
      check(cycles == (0..3).map { audit(n,it) })
      db.openHelper.writableDatabase.query("SELECT count(*) FROM operation_tombstones").use {
        check(it.moveToFirst() && it.getInt(0)==(if (host) 3 else 2))
      }
      sample("verified")
    } finally {
      sampler.interrupt()
      sampler.join()
      handler.removeCallbacks(beat)
      if (::scenario.isInitialized) scenario.close()
      db.close()
    }
  }
