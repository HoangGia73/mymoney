package com.mymoney.app.ui.screens.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.mymoney.app.model.CycleSummary
import com.mymoney.app.model.Transaction
import com.mymoney.app.model.TransactionType
import com.mymoney.app.model.VietnameseLocale
import com.mymoney.app.model.Wallet
import com.mymoney.app.model.asDateLabel
import com.mymoney.app.model.asVnd
import com.mymoney.app.ui.components.EmptyContent
import com.mymoney.app.ui.components.Glyph
import com.mymoney.app.ui.components.IconBadge
import com.mymoney.app.ui.components.MoneyCard
import com.mymoney.app.ui.components.MoneyIcon
import com.mymoney.app.ui.components.ScreenColumn
import com.mymoney.app.ui.components.ScreenHeading
import com.mymoney.app.ui.components.glyph
import com.mymoney.app.ui.theme.moneyColors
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
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
      IconBadge(Glyph.WALLET, MaterialTheme.colorScheme.primary)
      Box(Modifier.weight(1f).padding(start = 12.dp)) { ScreenHeading("My Money") }
      IconButton(onClick = { showNotifications = true }) {
        MoneyIcon(Glyph.BELL, description = "Thông báo")
      }
    }

    BalanceCard(totalBalance, balanceVisible) { balanceVisible = !balanceVisible }
    CycleCard(summary)

    Text("Giao dịch gần đây", style = MaterialTheme.typography.titleLarge)
    MoneyCard(Modifier.fillMaxWidth()) {
      if (summary.transactions.isEmpty()) {
        EmptyContent(Glyph.RECEIPT, "Chưa có giao dịch", "Giao dịch trong kỳ sẽ xuất hiện tại đây.")
      } else {
        summary.transactions.take(5).forEachIndexed { index, transaction ->
          if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
          TransactionRow(transaction, wallets.first { it.id == transaction.wallet }.name)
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
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(24.dp),
    color = Color(0xFF0D4035),
    contentColor = foreground,
  ) {
    Box {
      Canvas(Modifier.matchParentSize()) {
        val center = Offset(size.width * 0.93f, size.height * 0.28f)
        repeat(3) { index ->
          drawCircle(
            color = Color(0xFF34D399).copy(alpha = 0.20f),
            radius = (36 + index * 18).dp.toPx(),
            center = center,
            style = Stroke(1.dp.toPx()),
          )
        }
      }
      Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
          Text("Tổng tài sản", Modifier.weight(1f), color = Color(0xFFC1E4D9), style = MaterialTheme.typography.titleMedium)
          IconButton(onClick = onToggle) {
            MoneyIcon(
              if (visible) Glyph.EYE else Glyph.EYE_OFF,
              tint = foreground,
              description = if (visible) "Ẩn số dư" else "Hiện số dư",
            )
          }
        }
        Text(
          if (visible) balance.asVnd() else "••••••••",
          style = MaterialTheme.typography.displaySmall,
        )
        Text("Dữ liệu mẫu", color = Color(0xFFC1E4D9), style = MaterialTheme.typography.labelMedium)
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
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      IconBadge(Glyph.CALENDAR, MaterialTheme.colorScheme.primary)
      Column {
        Text("Chu kỳ hiện tại", style = MaterialTheme.typography.titleMedium)
        Text(summary.cycle.label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
      }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      CycleMetric("Thu nhập", summary.income, Glyph.DOWN_LEFT, MaterialTheme.moneyColors.income, Modifier.weight(1f))
      CycleMetric("Chi tiêu", summary.expense, Glyph.UP_RIGHT, MaterialTheme.moneyColors.expense, Modifier.weight(1f))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Text("Chi tiêu so với thu nhập", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
      Text(percent ?: "—", style = MaterialTheme.typography.labelMedium)
    }
    LinearProgressIndicator(
      progress = { animatedProgress.value },
      modifier = Modifier.fillMaxWidth(),
      color = if ((ratio ?: 0.0) > 1.0) MaterialTheme.moneyColors.expense else MaterialTheme.colorScheme.primary,
      trackColor = MaterialTheme.colorScheme.outlineVariant,
    )
    if (ratio == null) {
      Text("Chưa có thu nhập trong kỳ", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }
}

@Composable
private fun CycleMetric(label: String, amount: Long, icon: Glyph, tint: Color, modifier: Modifier) {
  Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
      MoneyIcon(icon, tint, size = 16.dp)
      Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
    Text(amount.asVnd(), color = tint, style = MaterialTheme.typography.titleMedium)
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
    Column(horizontalAlignment = Alignment.End) {
      Text((if (income) "+" else "−") + entry.amount.asVnd(), color = tint, style = MaterialTheme.typography.labelLarge)
      Text(entry.date.asDateLabel(), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
  }
}
