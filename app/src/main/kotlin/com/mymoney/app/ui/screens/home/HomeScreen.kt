package com.mymoney.app.ui.screens.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mymoney.app.model.CycleSummary
import com.mymoney.app.model.Transaction
import com.mymoney.app.model.TransactionType
import com.mymoney.app.model.VietnameseLocale
import com.mymoney.app.model.Wallet
import com.mymoney.app.model.asDateLabel
import com.mymoney.app.model.asVnd
import com.mymoney.app.ui.components.EmptyContent
import com.mymoney.app.ui.components.CardMotif
import com.mymoney.app.ui.components.Glyph
import com.mymoney.app.ui.components.IconBadge
import com.mymoney.app.ui.components.MoneyCard
import com.mymoney.app.ui.components.MoneyAmount
import com.mymoney.app.ui.components.MoneyIcon
import com.mymoney.app.ui.components.MoneyIconButton
import com.mymoney.app.ui.components.MoneyProgress
import com.mymoney.app.ui.components.ScreenColumn
import com.mymoney.app.ui.components.ScreenHeading
import com.mymoney.app.ui.components.glyph
import com.mymoney.app.ui.theme.moneyColors
import com.mymoney.app.ui.theme.MoneyShape
import com.mymoney.app.ui.theme.Space
import java.text.NumberFormat

@Composable
fun HomeScreen(
  totalBalance: Long,
  summary: CycleSummary,
  wallets: List<Wallet>,
  modifier: Modifier = Modifier,
) {
  var balanceVisible by rememberSaveable { mutableStateOf(true) }
  var showNotifications by rememberSaveable { mutableStateOf(false) }

  ScreenColumn(modifier) {
    Row(
      Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(Space.sm),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconBadge(Glyph.BRAND, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
      Box(Modifier.weight(1f)) { ScreenHeading("My Money") }
      MoneyIconButton(Glyph.BELL, "Thông báo") { showNotifications = true }
    }

    BalanceCard(totalBalance, balanceVisible) { balanceVisible = !balanceVisible }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
      CycleMetric("Thu nhập", summary.income, Glyph.DOWN_LEFT, MaterialTheme.moneyColors.income, Modifier.weight(1f))
      CycleMetric("Chi tiêu", summary.expense, Glyph.UP_RIGHT, MaterialTheme.moneyColors.expense, Modifier.weight(1f))
    }
    CycleCard(summary)

    Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
      Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("Giao dịch gần đây", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
        TextButton(onClick = {}, enabled = false) { Text("Xem tất cả") }
      }
      if (summary.transactions.isEmpty()) {
        MoneyCard(Modifier.fillMaxWidth()) {
          EmptyContent(Glyph.RECEIPT, "Chưa có giao dịch", "Giao dịch trong kỳ sẽ xuất hiện tại đây.")
        }
      } else {
        MoneyCard(Modifier.fillMaxWidth()) {
          summary.transactions.take(5).forEach { transaction ->
            TransactionRow(transaction, wallets.first { it.id == transaction.wallet }.name)
          }
        }
      }
    }
  }

  if (showNotifications) {
    AlertDialog(
      onDismissRequest = { showNotifications = false },
      icon = { MoneyIcon(Glyph.BELL) },
      title = { Text("Thông báo") },
      text = { Text("Bạn chưa có thông báo. Tự động ghi nhận giao dịch dự kiến có trong giai đoạn 3.") },
      confirmButton = { TextButton(onClick = { showNotifications = false }) { Text("Đóng") } },
    )
  }
}

@Composable
private fun BalanceCard(balance: Long, visible: Boolean, onToggle: () -> Unit) {
  val foreground = Color(0xFFF8FAFC)
  val softMint = Color(0xFFBFE9DA)
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = MoneyShape.hero,
    color = Color(0xFF074337),
    contentColor = foreground,
  ) {
    Box {
      CardMotif(Modifier.matchParentSize(), Color(0xFF6EE7B7).copy(alpha = 0.19f))
      Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
          Text("Tổng tài sản", Modifier.weight(1f), color = softMint, style = MaterialTheme.typography.titleSmall)
          IconButton(
            onClick = onToggle,
            modifier = Modifier.background(Color(0xFFBFE9DA).copy(alpha = 0.12f), MoneyShape.field),
          ) {
            MoneyIcon(
              if (visible) Glyph.EYE else Glyph.EYE_OFF,
              tint = foreground,
              description = if (visible) "Ẩn số dư" else "Hiện số dư",
            )
          }
        }
        MoneyAmount(
          if (visible) balance.asVnd() else "••••••••",
          MaterialTheme.typography.displaySmall,
          Modifier.fillMaxWidth(),
        )
        Text("Dữ liệu mẫu", color = softMint, style = MaterialTheme.typography.labelMedium)
      }
    }
  }
}

@Composable
private fun CycleCard(summary: CycleSummary) {
  val ratio = if (summary.income > 0) summary.expense.toDouble() / summary.income else null
  val percent = ratio?.let { NumberFormat.getPercentInstance(VietnameseLocale).format(it) }
  val progress = (ratio ?: if (summary.expense > 0) 1.0 else 0.0).coerceIn(0.0, 1.0).toFloat()
  val animatedProgress = remember { Animatable(0f) }
  LaunchedEffect(progress) {
    animatedProgress.animateTo(progress, animationSpec = tween(durationMillis = 320))
  }
  MoneyCard(Modifier.fillMaxWidth()) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
      MoneyIcon(Glyph.CALENDAR, MaterialTheme.colorScheme.primary, size = 22.dp)
      Column(Modifier.weight(1f)) {
        Text("Chu kỳ tài chính", style = MaterialTheme.typography.titleMedium)
        Text(summary.cycle.label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
      }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Text("Chi tiêu so với thu nhập", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
      Text(percent ?: "—", style = MaterialTheme.typography.labelMedium)
    }
    MoneyProgress(
      progress = { animatedProgress.value },
      color = if ((ratio ?: 0.0) > 1.0) MaterialTheme.moneyColors.expense else MaterialTheme.colorScheme.primary,
    )
    if (ratio == null) {
      Text("Chưa có thu nhập trong kỳ", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }
}

@Composable
private fun CycleMetric(label: String, amount: Long, icon: Glyph, tint: Color, modifier: Modifier) {
  MoneyCard(modifier) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.xxs)) {
      MoneyIcon(icon, tint, size = 16.dp)
      Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
    MoneyAmount(amount.asVnd(), MaterialTheme.typography.titleMedium, Modifier.fillMaxWidth(), color = tint)
  }
}

@Composable
private fun TransactionRow(entry: Transaction, walletName: String) {
  val income = entry.type == TransactionType.INCOME
  val tint = if (income) MaterialTheme.moneyColors.income else MaterialTheme.moneyColors.expense
  Row(
    Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    IconBadge(entry.category.glyph(), tint)
    Column(Modifier.weight(1f)) {
      Text(entry.title, style = MaterialTheme.typography.titleMedium)
      Text(walletName, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
    Column(Modifier.weight(0.72f), horizontalAlignment = Alignment.End) {
      MoneyAmount(
        (if (income) "+" else "−") + entry.amount.asVnd(),
        MaterialTheme.typography.labelLarge,
        Modifier.fillMaxWidth(),
        color = tint,
        alignment = TextAlign.End,
      )
      Text(
        entry.date.asDateLabel(),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodySmall,
        textAlign = TextAlign.End,
      )
    }
  }
}
