package com.mymoney.app.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mymoney.app.domain.finance.FinancialOverview
import com.mymoney.app.domain.finance.FinancialResult
import com.mymoney.app.domain.finance.OverviewTransaction
import com.mymoney.app.domain.model.FinanceZone
import com.mymoney.app.model.TransactionType
import com.mymoney.app.model.VietnameseLocale
import com.mymoney.app.model.asDateLabel
import com.mymoney.app.ui.components.CardMotif
import com.mymoney.app.ui.components.EmptyContent
import com.mymoney.app.ui.components.Glyph
import com.mymoney.app.ui.components.IconBadge
import com.mymoney.app.ui.components.MoneyAmount
import com.mymoney.app.ui.components.MoneyCard
import com.mymoney.app.ui.components.MoneyIcon
import com.mymoney.app.ui.components.MoneyIconButton
import com.mymoney.app.ui.components.MoneyProgress
import com.mymoney.app.ui.components.ScreenColumn
import com.mymoney.app.ui.components.ScreenHeading
import com.mymoney.app.ui.privacy.LocalBalancesVisible
import com.mymoney.app.ui.privacy.privateVnd
import com.mymoney.app.ui.theme.MoneyShape
import com.mymoney.app.ui.theme.Space
import com.mymoney.app.ui.theme.moneyColors
import java.text.NumberFormat

@Composable
internal fun HomeScreen(
  state: FinancialResult<FinancialOverview>?,
  onHistory: () -> Unit,
  onOpenTransaction: (String) -> Unit,
  onOpenAccount: (String) -> Unit,
  onBalanceVisibilityChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  val visible = LocalBalancesVisible.current
  var showNotifications by remember { mutableStateOf(false) }
  ScreenColumn(modifier) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalAlignment = Alignment.CenterVertically) {
      IconBadge(Glyph.BRAND, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
      Box(Modifier.weight(1f)) { ScreenHeading("My Money") }
      MoneyIconButton(Glyph.BELL, "Thông báo") { showNotifications = true }
    }
    when (state) {
      null -> CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
      is FinancialResult.Failure -> MoneyCard(Modifier.fillMaxWidth()) {
        EmptyContent(Glyph.WALLET, "Không thể tải Trang chủ", state.error.messageVi)
      }
      is FinancialResult.Success -> {
        val overview = state.value
        BalanceCard(overview.totalAssets, visible) { onBalanceVisibilityChange(!visible) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
          CycleMetric("Thu nhập", overview.income, Glyph.DOWN_LEFT, MaterialTheme.moneyColors.income, visible, Modifier.weight(1f))
          CycleMetric("Chi tiêu", overview.expense, Glyph.UP_RIGHT, MaterialTheme.moneyColors.expense, visible, Modifier.weight(1f))
        }
        CycleCard(overview, visible)
        Text("Tài khoản", style = MaterialTheme.typography.titleLarge)
        if (overview.accounts.isEmpty()) MoneyCard(Modifier.fillMaxWidth()) {
          EmptyContent(Glyph.WALLET, "Chưa có tài khoản hoạt động", "Thêm hoặc khôi phục tài khoản trong Ví tiền.")
        } else overview.accounts.forEach { account ->
          MoneyCard(Modifier.fillMaxWidth().clickable { onOpenAccount(account.id) }) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
              Text(account.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
              MoneyAmount(account.balance.privateVnd(visible), MaterialTheme.typography.titleMedium)
            }
          }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
          Text("Giao dịch gần đây", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
          TextButton(onClick = onHistory) { Text("Xem tất cả") }
        }
        MoneyCard(Modifier.fillMaxWidth()) {
          if (overview.recentTransactions.isEmpty()) {
            EmptyContent(Glyph.RECEIPT, "Chưa có giao dịch", "Giao dịch sẽ xuất hiện tại đây sau khi được ghi nhận.")
          } else overview.recentTransactions.forEach { transaction ->
            TransactionRow(transaction, visible) { onOpenTransaction(transaction.id) }
          }
        }
      }
    }
  }
  if (showNotifications) AlertDialog(
    onDismissRequest = { showNotifications = false },
    icon = { MoneyIcon(Glyph.BELL) },
    title = { Text("Thông báo") },
    text = { Text("Tự động ghi nhận giao dịch chưa được hỗ trợ.") },
    confirmButton = { TextButton(onClick = { showNotifications = false }) { Text("Đóng") } },
  )
}

@Composable
private fun BalanceCard(balance: Long, visible: Boolean, onToggle: () -> Unit) {
  val foreground = Color(0xFFF8FAFC)
  val softMint = Color(0xFFBFE9DA)
  Surface(Modifier.fillMaxWidth(), shape = MoneyShape.hero, color = Color(0xFF074337), contentColor = foreground) {
    Box {
      CardMotif(Modifier.matchParentSize(), Color(0xFF6EE7B7).copy(alpha = 0.19f))
      Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
          Text("Tổng tài sản", Modifier.weight(1f), color = softMint, style = MaterialTheme.typography.titleSmall)
          IconButton(onClick = onToggle, modifier = Modifier.background(Color(0xFFBFE9DA).copy(alpha = 0.12f), MoneyShape.field)) {
            MoneyIcon(if (visible) Glyph.EYE else Glyph.EYE_OFF, tint = foreground,
              description = if (visible) "Ẩn số dư" else "Hiện số dư")
          }
        }
        MoneyAmount(balance.privateVnd(visible), MaterialTheme.typography.displaySmall, Modifier.fillMaxWidth())
        Text("Số dư từ dữ liệu cục bộ", color = softMint, style = MaterialTheme.typography.labelMedium)
      }
    }
  }
}

@Composable
private fun CycleCard(overview: FinancialOverview, visible: Boolean) {
  val ratio = if (overview.income > 0L) overview.expense.toDouble() / overview.income else null
  val percent = ratio?.let { NumberFormat.getPercentInstance(VietnameseLocale).format(it) }
  val progress = ratio?.coerceIn(0.0, 1.0)?.toFloat()
  MoneyCard(Modifier.fillMaxWidth()) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
      MoneyIcon(Glyph.CALENDAR, MaterialTheme.colorScheme.primary, size = 22.dp)
      Column(Modifier.weight(1f)) {
        Text("Chu kỳ tài chính", style = MaterialTheme.typography.titleMedium)
        val start = overview.window.startInclusive.atZone(FinanceZone).toLocalDate()
        val end = overview.window.endExclusive.atZone(FinanceZone).toLocalDate().minusDays(1)
        Text("${start.asDateLabel()} – ${end.asDateLabel()}", color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
      Text("Chi tiêu so với thu nhập", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
      Text(if (visible) percent ?: "—" else "•••", style = MaterialTheme.typography.labelMedium)
    }
    if (visible && progress != null) MoneyProgress(progress = { progress },
      color = if (ratio > 1.0) MaterialTheme.moneyColors.expense else MaterialTheme.colorScheme.primary)
    Text("Dòng tiền ròng: ${overview.net.privateVnd(visible)}", style = MaterialTheme.typography.bodySmall)
    if (ratio == null) Text("Chưa có thu nhập trong kỳ", style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}

@Composable
private fun CycleMetric(label: String, amount: Long, icon: Glyph, tint: Color, visible: Boolean, modifier: Modifier) {
  MoneyCard(modifier) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
      MoneyIcon(icon, tint, size = 16.dp)
      Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
    MoneyAmount(amount.privateVnd(visible), MaterialTheme.typography.titleMedium, Modifier.fillMaxWidth(), color = tint)
  }
}

@Composable
private fun TransactionRow(entry: OverviewTransaction, visible: Boolean, onClick: () -> Unit) {
  val tint = when (entry.type) {
    TransactionType.INCOME -> MaterialTheme.moneyColors.income
    TransactionType.EXPENSE -> MaterialTheme.moneyColors.expense
    else -> MaterialTheme.colorScheme.primary
  }
  Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = Space.xs),
    horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalAlignment = Alignment.CenterVertically) {
    IconBadge(Glyph.RECEIPT, tint)
    Column(Modifier.weight(1f)) {
      Text(entry.title, style = MaterialTheme.typography.titleMedium)
      Text(entry.accountLabel, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
    Column(Modifier.weight(0.72f), horizontalAlignment = Alignment.End) {
      val sign = when (entry.type) { TransactionType.INCOME -> "+"; TransactionType.EXPENSE -> "−"; else -> "" }
      MoneyAmount(if (visible) sign + entry.amount.privateVnd(true) else "••••••••",
        MaterialTheme.typography.labelLarge, Modifier.fillMaxWidth(), color = tint, alignment = TextAlign.End)
      Text(entry.occurredAt.atZone(FinanceZone).toLocalDate().asDateLabel(),
        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
  }
}
