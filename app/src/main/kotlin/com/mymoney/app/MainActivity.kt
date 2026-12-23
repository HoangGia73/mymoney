package com.mymoney.app

import android.content.Intent
import android.os.Bundle
import com.mymoney.app.notification.PostingAlerts
import com.mymoney.app.notification.transactionTarget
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
import com.mymoney.app.notification.CaptureController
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

class MainActivity : ComponentActivity() {
  private var requestedDetail by mutableStateOf<String?>(null)

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    intent.transactionTarget()?.let { requestedDetail = it }
  }

  private val accountScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    if (savedInstanceState == null && intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0) {
      requestedDetail = intent.transactionTarget()
    }
    enableEdgeToEdge()
    val appearance = getSharedPreferences("appearance", MODE_PRIVATE)
    val database = MyMoneyDatabase.getInstance(applicationContext)
    val financialEngine = FinancialEngine(FinancialRepository(database))
    val overviewViewModel = OverviewViewModel(financialEngine, accountScope)
    val shared = overviewViewModel.current
    val accountUseCase = AccountManagementUseCase(AccountRepository(database), financialEngine, sharedOverview = shared)
    val setupViewModel = AccountSetupViewModel(accountUseCase, accountScope)
    val walletViewModel = WalletViewModel(accountUseCase, accountScope)
    val editorViewModel = AccountEditorViewModel(accountUseCase)
    val repository = TransactionRepository(database)
    val transactionUseCase = TransactionManagementUseCase(repository, financialEngine, sharedOverview = shared)
    val alerts = PostingAlerts(applicationContext, transactionUseCase, financialEngine)
    val transactionEditorViewModel = TransactionEditorViewModel(transactionUseCase, accountScope, alerts.hook(repository))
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
      MyMoneyTheme(darkTheme = dark) {
        MyMoneyApp(
          today, mode, setupViewModel, walletViewModel, editorViewModel,
          transactionUseCase, transactionEditorViewModel, transactionHistoryViewModel, overviewViewModel,
          balancesVisible,
          requestedDetail = requestedDetail,
          onDetailOpened = { requestedDetail = null },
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

  override fun onResume() {
    super.onResume()
    CaptureController.get(applicationContext).refresh()
  }

  override fun onDestroy() {
    accountScope.cancel()
    super.onDestroy()
  }
}
