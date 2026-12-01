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
import com.mymoney.app.ui.components.MoneyAmount
import com.mymoney.app.ui.components.MoneyProgress
import com.mymoney.app.ui.components.ScreenColumn
import com.mymoney.app.ui.components.ScreenHeading
import com.mymoney.app.ui.components.SelectionField
import com.mymoney.app.ui.theme.moneyColors
import com.mymoney.app.ui.theme.Space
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
      leadingIcon = Glyph.CALENDAR,
    )
    MoneyCard(Modifier.fillMaxWidth()) {
      Text("Chênh lệch thu chi", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
      MoneyAmount(
        summary.net.asVnd(), MaterialTheme.typography.headlineMedium, Modifier.fillMaxWidth(),
        color = if (summary.net < 0) moneyColors.expense else MaterialTheme.colorScheme.onSurface,
      )
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
        AnalyticsMetric("Tổng thu nhập", summary.income, moneyColors.income, Modifier.weight(1f))
        AnalyticsMetric("Tổng chi tiêu", summary.expense, moneyColors.expense, Modifier.weight(1f))
      }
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
private fun AnalyticsMetric(label: String, amount: Long, tint: Color, modifier: Modifier) {
  Column(modifier, verticalArrangement = Arrangement.spacedBy(Space.xxs)) {
    Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
    MoneyAmount(amount.asVnd(), MaterialTheme.typography.titleMedium, Modifier.fillMaxWidth(), color = tint)
  }
}

@Composable
private fun ExpenseBreakdown(summary: CycleSummary) {
  val shares = summary.expensesByCategory.map { it.amount.toDouble() / summary.expense }
  val colors = summary.expensesByCategory.map { it.category.chartColor() }
  val percent = NumberFormat.getPercentInstance(VietnameseLocale).apply { maximumFractionDigits = 1 }
  Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
    Canvas(Modifier.size(184.dp)) {
      val width = 16.dp.toPx()
      var startAngle = -90f
      shares.forEachIndexed { index, share ->
        val sweep = (share * 360).toFloat()
        val gap = if (shares.size == 1) 0f else minOf(7f, sweep / 3)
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
    Column(Modifier.widthIn(max = 136.dp), horizontalAlignment = Alignment.CenterHorizontally) {
      Text("Tổng chi tiêu", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
      MoneyAmount(summary.expense.asVnd(), MaterialTheme.typography.titleLarge, alignment = TextAlign.Center)
    }
  }
  summary.expensesByCategory.forEachIndexed { index, entry ->
    Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.xs), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).background(colors[index], CircleShape))
        Column(Modifier.weight(1f)) {
          Text(entry.category.label, style = MaterialTheme.typography.titleSmall)
          MoneyAmount(entry.amount.asVnd(), MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(percent.format(shares[index]), style = MaterialTheme.typography.labelLarge)
      }
      MoneyProgress(progress = { shares[index].toFloat() }, color = colors[index])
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
