package com.mymoney.app.ui.screens.analytics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mymoney.app.domain.finance.FinancialOverview
import com.mymoney.app.domain.finance.FinancialResult
import com.mymoney.app.domain.model.FinanceZone
import com.mymoney.app.domain.model.FinancialWindow
import com.mymoney.app.model.VietnameseLocale
import com.mymoney.app.model.asDateLabel
import com.mymoney.app.ui.components.ChoiceDialog
import com.mymoney.app.ui.components.EmptyContent
import com.mymoney.app.ui.components.Glyph
import com.mymoney.app.ui.components.MoneyCard
import com.mymoney.app.ui.components.MoneyAmount
import com.mymoney.app.ui.components.MoneyProgress
import com.mymoney.app.ui.components.ScreenColumn
import com.mymoney.app.ui.components.ScreenHeading
import com.mymoney.app.ui.components.SelectionField
import com.mymoney.app.ui.privacy.LocalBalancesVisible
import com.mymoney.app.ui.privacy.privateVnd
import com.mymoney.app.ui.theme.Space
import com.mymoney.app.ui.theme.moneyColors
import java.text.NumberFormat

@Composable
internal fun AnalyticsScreen(
  state: FinancialResult<FinancialOverview>?,
  windows: List<FinancialWindow>,
  selectedIndex: Int,
  onSelect: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val visible = LocalBalancesVisible.current
  var showCycles by remember { mutableStateOf(false) }
  val selected = windows[selectedIndex]
  val moneyColors = MaterialTheme.moneyColors
  ScreenColumn(modifier) {
    ScreenHeading("Thống kê")
    SelectionField("Chu kỳ tài chính", selected.label(), "Chọn chu kỳ",
      onClick = { showCycles = true }, leadingIcon = Glyph.CALENDAR)
    when (state) {
      null -> CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
      is FinancialResult.Failure -> MoneyCard(Modifier.fillMaxWidth()) {
        EmptyContent(Glyph.CHART, "Không thể tải Thống kê", state.error.messageVi)
      }
      is FinancialResult.Success -> {
        val overview = state.value
        if (overview.window != selected) {
          CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
        } else {
          MoneyCard(Modifier.fillMaxWidth()) {
            Text("Chênh lệch thu chi", style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant)
            MoneyAmount(overview.net.privateVnd(visible), MaterialTheme.typography.headlineMedium, Modifier.fillMaxWidth(),
              color = if (overview.net < 0) moneyColors.expense else MaterialTheme.colorScheme.onSurface)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
              AnalyticsMetric("Tổng thu nhập", overview.income, moneyColors.income, visible, Modifier.weight(1f))
              AnalyticsMetric("Tổng chi tiêu", overview.expense, moneyColors.expense, visible, Modifier.weight(1f))
            }
          }
          Text("Phân loại chi tiêu", style = MaterialTheme.typography.titleLarge)
          MoneyCard(Modifier.fillMaxWidth()) {
            when {
              !visible -> EmptyContent(Glyph.CHART, "Đã ẩn số dư", "Hiện số dư để xem biểu đồ và tỷ trọng chi tiêu.")
              overview.expensesByCategory.isEmpty() -> EmptyContent(Glyph.CHART, "Chưa có chi tiêu", "Chọn một chu kỳ khác để xem phân loại chi tiêu.")
              else -> ExpenseBreakdown(overview)
            }
          }
        }
      }
    }
  }
  if (showCycles) ChoiceDialog(
    title = "Chu kỳ tài chính", choices = windows, selected = selected,
    label = { it.label() }, onSelect = { onSelect(windows.indexOf(it)); showCycles = false },
    onDismiss = { showCycles = false },
  )
}

private fun FinancialWindow.label(): String {
  val start = startInclusive.atZone(FinanceZone).toLocalDate()
  val end = endExclusive.atZone(FinanceZone).toLocalDate().minusDays(1)
  return "${start.asDateLabel()} – ${end.asDateLabel()}"
}

@Composable
private fun AnalyticsMetric(label: String, amount: Long, tint: Color, visible: Boolean, modifier: Modifier) {
  Column(modifier, verticalArrangement = Arrangement.spacedBy(Space.xs)) {
    Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
    MoneyAmount(amount.privateVnd(visible), MaterialTheme.typography.titleMedium, Modifier.fillMaxWidth(), color = tint)
  }
}

@Composable
private fun ExpenseBreakdown(overview: FinancialOverview) {
  val shares = overview.expensesByCategory.map { it.amount.toDouble() / overview.expense }
  val colors = overview.expensesByCategory.map { Color(it.color.toLong() and 0xFFFFFFFF) }
  val percent = NumberFormat.getPercentInstance(VietnameseLocale).apply { maximumFractionDigits = 1 }
  Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
    Canvas(Modifier.size(184.dp)) {
      val width = 16.dp.toPx()
      var startAngle = -90f
      shares.forEachIndexed { index, share ->
        val sweep = (share * 360).toFloat()
        val gap = if (shares.size == 1) 0f else minOf(7f, sweep / 3)
        drawArc(colors[index], startAngle + gap / 2, sweep - gap, false,
          topLeft = Offset(width / 2, width / 2), size = Size(size.width - width, size.height - width), style = Stroke(width))
        startAngle += sweep
      }
    }
    Column(Modifier.widthIn(max = 136.dp), horizontalAlignment = Alignment.CenterHorizontally) {
      Text("Tổng chi tiêu", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
      MoneyAmount(overview.expense.privateVnd(true), MaterialTheme.typography.titleLarge, alignment = TextAlign.Center)
    }
  }
  overview.expensesByCategory.forEachIndexed { index, entry ->
    Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.xs), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).background(colors[index], CircleShape))
        Column(Modifier.weight(1f)) {
          Text(entry.name, style = MaterialTheme.typography.titleSmall)
          MoneyAmount(entry.amount.privateVnd(true), MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(percent.format(shares[index]), style = MaterialTheme.typography.labelLarge)
      }
      MoneyProgress(progress = { shares[index].toFloat() }, color = colors[index])
    }
  }
}
