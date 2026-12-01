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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mymoney.app.data.mock.MockFinance
import com.mymoney.app.model.Category
import com.mymoney.app.model.CycleSummary
import com.mymoney.app.model.VietnameseLocale
import com.mymoney.app.model.asVnd
import com.mymoney.app.ui.components.ChoiceDialog
import com.mymoney.app.ui.components.EmptyContent
import com.mymoney.app.ui.components.Glyph
import com.mymoney.app.ui.components.MoneyCard
import com.mymoney.app.ui.components.ScreenColumn
import com.mymoney.app.ui.components.ScreenHeading
import com.mymoney.app.ui.components.SelectionField
import com.mymoney.app.ui.theme.moneyColors
import java.text.NumberFormat

@Composable
fun AnalyticsScreen(finance: MockFinance, modifier: Modifier = Modifier) {
  var selectedIndex by rememberSaveable { mutableIntStateOf(0) }
  var showCycles by rememberSaveable { mutableStateOf(false) }
  val cycle = finance.cycles[selectedIndex]
  val summary = finance.summary(cycle)
  val moneyColors = MaterialTheme.moneyColors

  ScreenColumn(modifier) {
    ScreenHeading("Thống kê")
    SelectionField(
      label = "Chu kỳ tài chính",
      value = cycle.label,
      placeholder = "Chọn chu kỳ",
      onClick = { showCycles = true },
    )
    MoneyCard(Modifier.fillMaxWidth()) {
      MetricRow("Tổng thu nhập", summary.income, moneyColors.income)
      MetricRow("Tổng chi tiêu", summary.expense, moneyColors.expense)
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
      MetricRow("Chênh lệch thu chi", summary.net, MaterialTheme.colorScheme.onSurface)
    }
    Text("Phân loại chi tiêu", style = MaterialTheme.typography.titleLarge)
    MoneyCard(Modifier.fillMaxWidth()) {
      if (summary.expensesByCategory.isEmpty()) {
        EmptyContent(Glyph.CHART, "Chưa có chi tiêu", "Chọn một chu kỳ khác để xem phân loại chi tiêu.")
      } else {
        ExpenseBreakdown(summary)
      }
    }
  }

  if (showCycles) {
    ChoiceDialog(
      title = "Chu kỳ tài chính",
      choices = finance.cycles,
      selected = cycle,
      label = { it.label },
      onSelect = {
        selectedIndex = finance.cycles.indexOf(it)
        showCycles = false
      },
      onDismiss = { showCycles = false },
    )
  }
}

@Composable
private fun MetricRow(label: String, amount: Long, tint: Color) {
  Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
    Text(label, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(amount.asVnd(), color = tint, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.End)
  }
}

@Composable
private fun ExpenseBreakdown(summary: CycleSummary) {
  val shares = summary.expensesByCategory.map { it.amount.toDouble() / summary.expense }
  val colors = summary.expensesByCategory.map { it.category.chartColor() }
  val percent = NumberFormat.getPercentInstance(VietnameseLocale).apply { maximumFractionDigits = 1 }
  Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
    Canvas(Modifier.size(184.dp)) {
      val width = 21.dp.toPx()
      var startAngle = -90f
      shares.forEachIndexed { index, share ->
        val sweep = (share * 360).toFloat()
        val gap = if (shares.size == 1) 0f else minOf(4f, sweep / 2)
        drawArc(
          color = colors[index],
          startAngle = startAngle + gap / 2,
          sweepAngle = sweep - gap,
          useCenter = false,
          topLeft = Offset(width / 2, width / 2),
          size = Size(size.width - width, size.height - width),
          style = Stroke(width),
        )
        startAngle += sweep
      }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Text("Tổng chi tiêu", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
      Text(summary.expense.asVnd(), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    }
  }
  summary.expensesByCategory.forEachIndexed { index, entry ->
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
      Box(Modifier.size(10.dp).background(colors[index], CircleShape))
      Column(Modifier.weight(1f)) {
        Text(entry.category.label, style = MaterialTheme.typography.titleMedium)
        Text(entry.amount.asVnd(), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
      }
      Text(percent.format(shares[index]), style = MaterialTheme.typography.labelLarge)
    }
  }
}

private fun Category.chartColor(): Color = when (this) {
  Category.FOOD -> Color(0xFF10B981)
  Category.SHOPPING -> Color(0xFF8B79EA)
  Category.TRANSPORT -> Color(0xFF4EADE3)
  Category.BILLS -> Color(0xFFE4A346)
  else -> Color(0xFFE16F93)
}
