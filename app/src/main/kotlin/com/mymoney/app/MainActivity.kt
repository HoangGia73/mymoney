package com.mymoney.app

import android.os.Bundle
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

class MainActivity : ComponentActivity() {
  private val accountScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    enableEdgeToEdge()
    val appearance = getSharedPreferences("appearance", MODE_PRIVATE)
    val database = MyMoneyDatabase.getInstance(applicationContext)
    val financialEngine = FinancialEngine(FinancialRepository(database))
    val accountUseCase = AccountManagementUseCase(AccountRepository(database), financialEngine)
    val setupViewModel = AccountSetupViewModel(accountUseCase, accountScope)
    val walletViewModel = WalletViewModel(accountUseCase, accountScope)
    val editorViewModel = AccountEditorViewModel(accountUseCase)
    val transactionUseCase = TransactionManagementUseCase(TransactionRepository(database), financialEngine)
    val transactionEditorViewModel = TransactionEditorViewModel(transactionUseCase, accountScope)
    val transactionHistoryViewModel = TransactionHistoryViewModel(transactionUseCase, accountScope)
    val overviewViewModel = OverviewViewModel(financialEngine, accountScope)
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

  override fun onDestroy() {
    accountScope.cancel()
    super.onDestroy()
  }
}
