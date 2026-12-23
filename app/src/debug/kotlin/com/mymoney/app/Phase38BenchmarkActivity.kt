package com.mymoney.app

import android.os.Bundle
import android.os.SystemClock
import android.view.FrameMetrics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import org.json.JSONArray
import org.json.JSONObject
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.core.view.WindowCompat
import com.mymoney.app.data.local.database.MyMoneyDatabase
import com.mymoney.app.data.repository.AccountRepository
import com.mymoney.app.data.repository.FinancialRepository
import com.mymoney.app.data.repository.TransactionRepository
import com.mymoney.app.domain.account.AccountManagementUseCase
import com.mymoney.app.domain.finance.FinancialEngine
import com.mymoney.app.domain.transaction.TransactionManagementUseCase
import com.mymoney.app.domain.model.FinanceZone
import com.mymoney.app.ui.account.AccountEditorViewModel
import com.mymoney.app.ui.account.AccountSetupViewModel
import com.mymoney.app.ui.account.WalletViewModel
import com.mymoney.app.ui.navigation.MyMoneyApp
import com.mymoney.app.ui.overview.OverviewViewModel
import com.mymoney.app.ui.transaction.TransactionEditorViewModel
import com.mymoney.app.ui.transaction.TransactionHistoryViewModel
import com.mymoney.app.ui.theme.MyMoneyTheme
import com.mymoney.app.ui.theme.ThemeMode
import com.mymoney.app.ui.theme.isDark
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

class Phase38BenchmarkActivity : ComponentActivity() {
  private val accountScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  companion object {
    private val databases = mutableMapOf<Int, MyMoneyDatabase>()
    private val sqlCounts = java.util.concurrent.ConcurrentHashMap<String, java.util.concurrent.atomic.AtomicInteger>()
    @Synchronized private fun database(context: android.content.Context, size: Int): MyMoneyDatabase = databases.getOrPut(size) {
      MyMoneyDatabase.configure(androidx.room.Room.databaseBuilder(context.applicationContext, MyMoneyDatabase::class.java, "phase38-baseline-$size.db"))
        .setQueryCallback({ sql, _ -> sqlCounts.getOrPut(sql) { java.util.concurrent.atomic.AtomicInteger() }.incrementAndGet() }, java.util.concurrent.Executor { it.run() }).build()
    }
  }
  private val frameTimes = java.util.Collections.synchronizedList(mutableListOf<Long>())
  private var dropped = 0
  private var dataset = 0
  private var started = 0L
  private var reported = false
  private var saveRegion: List<Int>? = null
  private var saveStarted = 0L

  override fun onNewIntent(intent: android.content.Intent) {
    super.onNewIntent(intent)
    intent.getStringExtra("saveRect")?.let { saveRegion = it.split(',').map(String::toInt) }
  }

  override fun dispatchTouchEvent(event: android.view.MotionEvent): Boolean {
    val r = saveRegion
    if (event.action == android.view.MotionEvent.ACTION_UP && r != null && event.rawX >= r[0] && event.rawX <= r[2] && event.rawY >= r[1] && event.rawY <= r[3]) {
      saveStarted = SystemClock.elapsedRealtime()
      saveRegion = null
    }
    return super.dispatchTouchEvent(event)
  }
  private val metricsThread = android.os.HandlerThread("phase38-frame-metrics")

  override fun onCreate(savedInstanceState: Bundle?) {
    started = SystemClock.elapsedRealtime()
    super.onCreate(savedInstanceState)
    sqlCounts.clear()
    dataset = intent.getIntExtra("dataset", 0)
    require(dataset in listOf(0, 1000, 10000, 50000, 100000))
    metricsThread.start()
    window.addOnFrameMetricsAvailableListener({ _, metrics, lost ->
      frameTimes.add(metrics.getMetric(FrameMetrics.TOTAL_DURATION))
      dropped += lost
    }, android.os.Handler(metricsThread.looper))

    enableEdgeToEdge()
    val appearance = getSharedPreferences("phase38-benchmark-appearance", MODE_PRIVATE)
    val database = database(applicationContext, dataset)
    val financialEngine = FinancialEngine(FinancialRepository(database), java.time.Clock.systemUTC())
    val overviewViewModel = OverviewViewModel(financialEngine, accountScope)
    val shared = overviewViewModel.current
    val accountUseCase = AccountManagementUseCase(AccountRepository(database), financialEngine, sharedOverview = shared)
    val setupViewModel = AccountSetupViewModel(accountUseCase, accountScope)
    val walletViewModel = WalletViewModel(accountUseCase, accountScope)
    val editorViewModel = AccountEditorViewModel(accountUseCase)
    val transactionUseCase = TransactionManagementUseCase(TransactionRepository(database), financialEngine, sharedOverview = shared)
    val transactionEditorViewModel = TransactionEditorViewModel(transactionUseCase, accountScope)
    val transactionHistoryViewModel = TransactionHistoryViewModel(transactionUseCase, accountScope, savedStateRegistry)
    setContent {
      var mode by remember {
        val stored = appearance.getString("theme", null)
        mutableStateOf(ThemeMode.entries.find { it.name == stored } ?: ThemeMode.DARK)
      }
      val dark = mode.isDark()
      val today = LocalDate.now(FinanceZone)
      var balancesVisible by remember { mutableStateOf(appearance.getBoolean("balances_visible", true)) }

      SideEffect {
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        bars.isAppearanceLightStatusBars = !dark
        bars.isAppearanceLightNavigationBars = !dark
      }
      val overview by overviewViewModel.current.collectAsStateWithLifecycle()
      val wallet by walletViewModel.wallet.collectAsStateWithLifecycle()
      val ready = overview is com.mymoney.app.domain.finance.FinancialResult.Success && wallet is com.mymoney.app.domain.account.AccountResult.Success
      LaunchedEffect(overview) {
        val snapshot = (overview as? com.mymoney.app.domain.finance.FinancialResult.Success)?.value
        if (saveStarted > 0 && snapshot?.recentTransactions?.any { it.title == "phase38-ui-probe" } == true) {
          withFrameNanos { }
          val data = JSONObject().put("dataset",dataset).put("save_touch_to_overview_frame_proxy_ms",SystemClock.elapsedRealtime()-saveStarted)
          openFileOutput("phase38-save-frame-$dataset.json",MODE_PRIVATE).use { it.write(data.toString().toByteArray()) }
          saveStarted = 0
        }
      }
      LaunchedEffect(ready) {
        if (ready && !reported) {
          withFrameNanos { }
          reported = true
          reportFullyDrawn()
          val data = JSONObject().put("dataset",dataset).put("activity_create_to_data_frame_ms",SystemClock.elapsedRealtime()-started).put("clock_instant",java.time.Instant.now().toString()).put("financial_window",(overview as? com.mymoney.app.domain.finance.FinancialResult.Success)?.value?.window.toString()).put("pid",android.os.Process.myPid()).put("sql_counts_to_data_frame",JSONObject(sqlCounts.mapValues { it.value.get() }))
          openFileOutput("phase38-ui-ready.json",MODE_PRIVATE).use { it.write(data.toString().toByteArray()) }
        }
      }
      MyMoneyTheme(darkTheme = dark) {
        MyMoneyApp(
          today, mode, setupViewModel, walletViewModel, editorViewModel,
          transactionUseCase, transactionEditorViewModel, transactionHistoryViewModel, overviewViewModel,
          balancesVisible,
          onBalanceVisibilityChange = { visible ->
            balancesVisible = visible
            appearance.edit { putBoolean("balances_visible", visible) }
          },
          onThemeChange = { selected ->
            mode = selected
            appearance.edit { putString("theme", selected.name) }
          },
        )
      }
    }
  }

  override fun onStop() {
    val data=JSONObject().put("dataset",dataset).put("frame_total_ns",JSONArray(synchronized(frameTimes) { frameTimes.toList() })).put("metrics_dropped",dropped)
    openFileOutput("phase38-frames-$dataset.json",MODE_PRIVATE).use { it.write(data.toString().toByteArray()) }
    super.onStop()
  }

  override fun onDestroy() {
    accountScope.cancel()
    metricsThread.quitSafely()
    super.onDestroy()
  }
}
