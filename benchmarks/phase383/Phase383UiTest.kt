package com.mymoney.app.data.local

import android.content.Intent
import android.os.Debug
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.view.FrameMetrics
import android.view.View
import android.view.ViewGroup
import android.view.Window
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.AnnotatedString
import androidx.test.platform.app.InstrumentationRegistry
import com.mymoney.app.Phase38BenchmarkActivity
import java.util.concurrent.FutureTask
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test

class Phase383UiTest {
  private val inst = InstrumentationRegistry.getInstrumentation()
  private val ctx = inst.targetContext
  private lateinit var activity: Phase38BenchmarkActivity
  private val args = InstrumentationRegistry.getArguments()
  private val size = args.getString("size")!!.toInt()
  private val rounds = args.getString("rounds")!!.toInt()
  private val results = JSONArray()
  private val frames = JSONArray()
  private val callbacks = HandlerThread("qa-frame")
  private val listener = Window.OnFrameMetricsAvailableListener { _, f, lost ->
    synchronized(frames) {
      frames.put(JSONArray(listOf(f.getMetric(FrameMetrics.TOTAL_DURATION), f.getMetric(FrameMetrics.DEADLINE),
        f.getMetric(FrameMetrics.LAYOUT_MEASURE_DURATION), f.getMetric(FrameMetrics.DRAW_DURATION), lost, f.getMetric(FrameMetrics.INTENDED_VSYNC_TIMESTAMP))))
    }
  }

  private fun <T> main(block: () -> T): T {
    val task = FutureTask<T> { block() }
    inst.runOnMainSync(task)
    return task.get()
  }

  private fun root(view: View): RootForTest? {
    if (view is RootForTest) return view
    if (view is ViewGroup) for (i in 0 until view.childCount) root(view.getChildAt(i))?.let { return it }
    return null
  }

  private fun nodes(): List<SemanticsNode> = buildList {
    fun visit(node: SemanticsNode) {
      add(node)
      node.children.forEach { visit(it) }
    }
    root(activity.window.decorView)?.semanticsOwner?.rootSemanticsNode?.let { visit(it) }
  }
  private fun SemanticsNode.labels() = config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
    config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()

  private fun click(label: String, last: Boolean = false) {
    val candidates = nodes().filter { label in it.labels() && SemanticsActions.OnClick in it.config }
    val node = if (last) candidates.lastOrNull() else candidates.firstOrNull()
    check(node?.config?.getOrNull(SemanticsActions.OnClick)?.action?.invoke() == true) {
      "Click $label missing " + nodes().flatMap { it.labels() }.take(50)
    }
  }

  private fun setSearch(text: String) {
    check(nodes().first { SemanticsActions.SetText in it.config }.config[SemanticsActions.SetText].action!!(AnnotatedString(text)))
  }

  private fun await(label: String, ready: (List<String>) -> Boolean) {
    val limit = SystemClock.uptimeMillis() + 60000
    while (!main { ready(nodes().flatMap { it.labels() }) }) {
      check(SystemClock.uptimeMillis() < limit) { "Timeout $label " + main { nodes().flatMap { it.labels() }.take(50) } }
      SystemClock.sleep(8)
    }
    val latch = CountDownLatch(1)
    main { activity.window.decorView.postOnAnimation { latch.countDown() } }
    check(latch.await(20, TimeUnit.SECONDS))
  }

  private fun counters() = buildMap {
    Phase38BenchmarkActivity.commits.forEach { (k,v) -> put(k,v.get()) }
    val sql = Phase38BenchmarkActivity.sqlCounts
    put("sql",sql.values.sumOf { it.get() })
    put("historySql",sql.filterKeys { it.contains("AS destinationId") && it.contains("LIMIT") }.values.sumOf { it.get() })
    put("timelineSql",sql.filterKeys { it.contains("AS transactionId") && it.contains("JOIN transactions") }.values.sumOf { it.get() })
  }
  private fun stat(name: String) = Debug.getRuntimeStat("art.gc.$name")?.toLongOrNull() ?: -1L
  private fun measure(i: Int, op: String, action: () -> Unit, ready: (List<String>) -> Boolean) {
    val base = counters()
    val gc = stat("gc-count")
    val alloc = stat("bytes-allocated")
    val begin = System.nanoTime()
    main { action() }
    await(op,ready)
    val elapsed = (System.nanoTime()-begin)/1e6
    val delta = counters().mapValues { (k,v) -> v-(base[k] ?: 0) }
    results.put(JSONObject().put("iteration",i).put("op",op).put("ms",elapsed)
      .put("begin_ns",begin).put("gc",stat("gc-count")-gc).put("allocated",if(alloc<0) -1 else stat("bytes-allocated")-alloc)
      .put("counts",JSONObject(delta)))
  }

  @Test fun journey() {
    check(ctx.getDatabasePath("phase38-baseline-$size.db").exists())
    callbacks.start()
    val intent = Intent(ctx,Phase38BenchmarkActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
      .putExtra("dataset",size)
    val begin = System.nanoTime()
    activity = inst.startActivitySync(intent) as Phase38BenchmarkActivity
    main { activity.window.addOnFrameMetricsAvailableListener(listener, Handler(callbacks.looper)) }
    try {
      await("home") { "Xem tất cả" in it }
      val homeMs = (System.nanoTime()-begin)/1e6
      val report = JSONObject().put("size",size).put("rounds",rounds).put("homeMs",homeMs)
        .put("initial",JSONObject(counters())).put("samples",results)
      repeat(rounds) { i ->
        measure(i,"wallet",{ click("Ví tiền",true) }) { "Tổng số dư" in it }
        measure(i,"account",{ click("Techcombank") }) { "Số dư khả dụng" in it }
        measure(i,"back",{ activity.onBackPressedDispatcher.onBackPressed() }) { "Tổng số dư" in it }
        measure(i,"statistics",{ click("Thống kê",true) }) { "Chênh lệch thu chi" in it }
        measure(i,"settings",{ click("Cài đặt",true) }) { "Giao diện" in it }
        measure(i,"add",{ click("Thêm",true) }) { "Số tiền (VND)" in it }
        measure(i,"transfer",{ click("Chuyển tiền") }) { "Tài khoản đích" in it }
        main { click("Chi tiêu") }
        await("expense") { "Chọn danh mục" in it }
        measure(i,"home",{ click("Trang chủ",true) }) { "Xem tất cả" in it }
        measure(i,"history",{ click("Xem tất cả") }) { "Lịch sử giao dịch" in it && ("Chưa có giao dịch" in it || it.any { t -> t.startsWith("QA seed381") }) }
        if (i==0) {
          main { click("Tất cả",true) }
          await("all") { if(size==0) "Chưa có giao dịch" in it else it.any { t -> t.startsWith("QA seed381") } }
        }
        if (size>0) {
          main {
            nodes().first { SemanticsActions.ScrollToIndex in it.config }.config[SemanticsActions.ScrollToIndex].action!!(0)
          }
          await("top") { "QA seed381 ${size-1}" in it }
          measure(i,"scroll",{
            val node = nodes().first { SemanticsActions.ScrollToIndex in it.config }
            check(node.config[SemanticsActions.ScrollToIndex].action!!(12))
          }) { "QA seed381 ${size-1}" !in it && it.any { t -> t.startsWith("QA seed381") } }
          measure(i,"search",{ setSearch("QA seed381 42") }) { it.any { t -> t.startsWith("QA seed381 42") } }
          val note = main { nodes().flatMap { it.labels() }.first { it.startsWith("QA seed381 42") } }
          measure(i,"detail",{ click(note) }) { "Chỉnh sửa" in it }
          measure(i,"edit",{ click("Chỉnh sửa") }) { "Chỉnh sửa giao dịch" in it }
          main { activity.onBackPressedDispatcher.onBackPressed() }
          await("back detail") { "Chỉnh sửa" in it }
          main { activity.onBackPressedDispatcher.onBackPressed() }
          await("back history") { it.any { t -> t.startsWith("QA seed381 42") } }
          main { setSearch("") }
          await("cleared") { it.any { t -> t.startsWith("QA seed381") && !t.startsWith("QA seed381 42") } }
        }
        main { click("Trang chủ",true) }
        await("ready") { "Xem tất cả" in it }
        synchronized(frames) { report.put("frames",JSONArray(frames.toString())) }
        ctx.openFileOutput("phase383-ui.json",0).use { it.write(report.toString().toByteArray()) }
      }
    } finally {
      main { activity.window.removeOnFrameMetricsAvailableListener(listener); activity.finish() }
      callbacks.quitSafely()
    }
  }
}
