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
import com.mymoney.app.data.mock.MockFinance
import com.mymoney.app.domain.model.FinanceZone
import com.mymoney.app.ui.navigation.MyMoneyApp
import com.mymoney.app.ui.theme.MyMoneyTheme
import com.mymoney.app.ui.theme.ThemeMode
import com.mymoney.app.ui.theme.isDark
import java.time.LocalDate

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    enableEdgeToEdge()
    val appearance = getSharedPreferences("appearance", MODE_PRIVATE)
    setContent {
      var mode by remember {
        val stored = appearance.getString("theme", null)
        mutableStateOf(ThemeMode.entries.find { it.name == stored } ?: ThemeMode.DARK)
      }
      val dark = mode.isDark()
      val today = LocalDate.now(FinanceZone)
      val finance = remember(today) { MockFinance(today) }

      SideEffect {
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        bars.isAppearanceLightStatusBars = !dark
        bars.isAppearanceLightNavigationBars = !dark
      }
      MyMoneyTheme(darkTheme = dark) {
        MyMoneyApp(finance, today, mode) { selected ->
          mode = selected
          appearance.edit { putString("theme", selected.name) }
        }
      }
    }
  }
}
