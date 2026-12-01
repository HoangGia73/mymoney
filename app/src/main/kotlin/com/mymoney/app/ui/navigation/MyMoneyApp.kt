package com.mymoney.app.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mymoney.app.data.mock.MockFinance
import com.mymoney.app.ui.components.Glyph
import com.mymoney.app.ui.components.MoneyIcon
import com.mymoney.app.ui.screens.analytics.AnalyticsScreen
import com.mymoney.app.ui.screens.home.HomeScreen
import com.mymoney.app.ui.screens.settings.SettingsScreen
import com.mymoney.app.ui.screens.transaction.TransactionScreen
import com.mymoney.app.ui.screens.wallet.WalletScreen
import com.mymoney.app.ui.theme.ThemeMode
import com.mymoney.app.ui.theme.MoneyShape
import com.mymoney.app.ui.theme.Space
import java.time.LocalDate

private enum class Destination(val label: String, val glyph: Glyph) {
  HOME("Trang chủ", Glyph.HOME),
  WALLET("Ví tiền", Glyph.WALLET),
  TRANSACTION("Thêm", Glyph.PLUS),
  ANALYTICS("Thống kê", Glyph.CHART),
  SETTINGS("Cài đặt", Glyph.SETTINGS),
}

@Composable
fun MyMoneyApp(finance: MockFinance, today: LocalDate, themeMode: ThemeMode, onThemeChange: (ThemeMode) -> Unit) {
  var selected by rememberSaveable { mutableStateOf(Destination.HOME) }
  var addingTransaction by rememberSaveable { mutableStateOf(false) }
  val destination = if (addingTransaction) Destination.TRANSACTION else selected
  val pages = rememberSaveableStateHolder()
  val currentSummary = remember(finance) { finance.summary(finance.currentCycle) }
  val keyboardVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
  val back = {
    if (addingTransaction) addingTransaction = false else selected = Destination.HOME
  }

  BackHandler(enabled = destination != Destination.HOME, onBack = back)

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets.safeDrawing,
    bottomBar = {
      if (!keyboardVisible) {
        MoneyNavigationBar(destination) { next ->
          if (next == Destination.TRANSACTION) {
            addingTransaction = true
          } else {
            addingTransaction = false
            selected = next
          }
        }
      }
    },
  ) { insets ->
    val screen = Modifier.fillMaxSize().padding(insets).consumeWindowInsets(insets).imePadding()
    pages.SaveableStateProvider(destination.name) {
      when (destination) {
        Destination.HOME -> HomeScreen(finance.totalBalance, currentSummary, finance.wallets, screen)
        Destination.WALLET -> WalletScreen(finance.wallets, finance.totalBalance, screen)
        Destination.TRANSACTION -> TransactionScreen(finance.wallets, today, back, screen)
        Destination.ANALYTICS -> AnalyticsScreen(finance, screen)
        Destination.SETTINGS -> SettingsScreen(themeMode, onThemeChange, screen)
      }
    }
  }
}

@Composable
private fun MoneyNavigationBar(selected: Destination, onSelect: (Destination) -> Unit) {
  val colors = MaterialTheme.colorScheme
  Column(Modifier.fillMaxWidth().background(colors.surface)) {
    HorizontalDivider(color = colors.outlineVariant)
    Box(
      Modifier.fillMaxWidth()
        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)),
      contentAlignment = Alignment.Center,
    ) {
      Row(
        Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(horizontal = Space.xs).selectableGroup(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Destination.entries.forEach { item ->
          val addAction = item == Destination.TRANSACTION
          val active = selected == item
          val tint = if (active) colors.primary else colors.onSurfaceVariant
          val actionLabel = if (addAction) Modifier.semantics { contentDescription = "Thêm giao dịch" } else Modifier
          Column(
            Modifier.weight(1f)
              .heightIn(min = 68.dp)
              .selectable(active, role = Role.Tab, onClick = { onSelect(item) })
              .then(actionLabel)
              .padding(vertical = Space.xxs),
            horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(Space.xxs, Alignment.CenterVertically),
          ) {
            Box(
              modifier = Modifier.size(width = if (addAction) 48.dp else 40.dp, height = if (addAction) 40.dp else 32.dp)
                .background(
                  color = when {
                    addAction -> colors.primary
                    active -> colors.primaryContainer
                    else -> colors.surface
                  },
                  shape = if (addAction) MoneyShape.field else RoundedCornerShape(50),
                ),
              contentAlignment = Alignment.Center,
            ) {
              MoneyIcon(item.glyph, tint = if (addAction) colors.onPrimary else tint, size = 22.dp)
            }
            Text(
              item.label,
              color = tint,
              style = MaterialTheme.typography.labelSmall,
              textAlign = TextAlign.Center,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
  }
}
