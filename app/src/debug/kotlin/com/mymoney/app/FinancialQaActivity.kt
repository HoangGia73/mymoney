package com.mymoney.app

import android.os.Bundle
import androidx.room.withTransaction
import kotlinx.coroutines.launch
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

class FinancialQaActivity : ComponentActivity() {
  private val qaFile by lazy {
    if (intent.getBooleanExtra("phase383", false)) "phase383-interaction.db" else "phase37-ui-qa.db"
  }
  internal lateinit var qaDatabase: MyMoneyDatabase
    private set
  private val accountScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    enableEdgeToEdge()
    val appearance = getSharedPreferences("phase37-qa-appearance", MODE_PRIVATE)
    val database = MyMoneyDatabase.configure(androidx.room.Room.databaseBuilder(applicationContext, MyMoneyDatabase::class.java, qaFile)).build()
    qaDatabase = database
    kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO) {
      com.mymoney.app.data.local.seed.DatabaseSeed.apply(database, java.time.Instant.parse("2026-11-01T00:00:00Z"))
      if (database.appState().get() == null) error("Missing QA app state")
    }
    val financialEngine = FinancialEngine(FinancialRepository(database))
    val setup = AccountManagementUseCase(AccountRepository(database), financialEngine)
    kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO) {
      val state = database.appState().get()
      if (state?.accountSetupComplete == false) {
        val amounts=listOf("salary","savings","spending","cash").associate { com.mymoney.app.data.local.seed.DatabaseSeed.accountId(it) to 1000000L }
        check(setup.setupDefaultAccounts(amounts, LocalDate.of(2026,11,1)) is com.mymoney.app.domain.account.AccountResult.Success)
      }
      if(intent.getBooleanExtra("failWrites",false)) database.openHelper.writableDatabase.execSQL("CREATE TRIGGER IF NOT EXISTS phase37_fail BEFORE INSERT ON transactions BEGIN SELECT RAISE(ABORT, 'QA failure'); END")
      else database.openHelper.writableDatabase.execSQL("DROP TRIGGER IF EXISTS phase37_fail")
    }
    val overviewViewModel = OverviewViewModel(financialEngine, accountScope)
    val accountUseCase = AccountManagementUseCase(AccountRepository(database), financialEngine, sharedOverview = overviewViewModel.current)
    val setupViewModel = AccountSetupViewModel(accountUseCase, accountScope)
    val walletViewModel = WalletViewModel(accountUseCase, accountScope)
    val editorViewModel = AccountEditorViewModel(accountUseCase)
    val transactionUseCase = TransactionManagementUseCase(TransactionRepository(database), financialEngine, overviewViewModel.current)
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

  override fun onNewIntent(intent: android.content.Intent) {
    super.onNewIntent(intent)
    if (intent.getBooleanExtra("holdWrite", false)) accountScope.launch(kotlinx.coroutines.Dispatchers.IO) {
      val qa=MyMoneyDatabase.configure(androidx.room.Room.databaseBuilder(applicationContext,MyMoneyDatabase::class.java,qaFile)).build()
      val release=java.io.File(filesDir,"phase37-release")
      release.delete()
      try { qa.withTransaction {
        qa.openHelper.writableDatabase.execSQL("UPDATE app_state SET updated_at=updated_at WHERE id=1")
        java.io.File(filesDir,"phase37-lock-ready").writeText("ready")
        kotlinx.coroutines.withTimeout(60000) { while(!release.exists()) kotlinx.coroutines.delay(100) }
      } } finally { qa.close() }
    }
    if (intent.getBooleanExtra("clearFailure", false)) kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO) {
      val qa = MyMoneyDatabase.configure(androidx.room.Room.databaseBuilder(applicationContext, MyMoneyDatabase::class.java, qaFile)).build()
      try { qa.openHelper.writableDatabase.execSQL("DROP TRIGGER IF EXISTS phase37_fail") } finally { qa.close() }
    }
  }

  override fun onDestroy() {
    accountScope.cancel()
    if (::qaDatabase.isInitialized) qaDatabase.close()
    super.onDestroy()
  }
}

