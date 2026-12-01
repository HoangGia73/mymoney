package com.mymoney.app.ui.screens.transaction

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.mymoney.app.model.asDateLabel
import com.mymoney.app.ui.components.Glyph
import com.mymoney.app.ui.components.MoneyIcon
import com.mymoney.app.ui.theme.Space
import java.time.LocalDate
import java.time.YearMonth

private val Weekdays = listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")

@Composable
internal fun TransactionDateDialog(
  selectedDate: LocalDate,
  today: LocalDate,
  onSelect: (LocalDate) -> Unit,
  onDismiss: () -> Unit,
) {
  var shownMonth by rememberSaveable { mutableStateOf(YearMonth.from(selectedDate).toString()) }
  val month = YearMonth.parse(shownMonth)
  AlertDialog(
    onDismissRequest = onDismiss,
    modifier = Modifier.padding(horizontal = Space.xs).widthIn(max = 440.dp).fillMaxWidth(),
    properties = DialogProperties(usePlatformDefaultWidth = false),
    title = { Text("Ngày giao dịch") },
    text = {
      Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          IconButton(onClick = { shownMonth = month.minusMonths(1).toString() }) {
            MoneyIcon(Glyph.CHEVRON_LEFT, description = "Tháng trước")
          }
          Text("Tháng ${month.monthValue}/${month.year}", style = MaterialTheme.typography.titleMedium)
          IconButton(
            enabled = month < YearMonth.from(today),
            onClick = { shownMonth = month.plusMonths(1).toString() },
          ) {
            MoneyIcon(Glyph.CHEVRON_RIGHT, description = "Tháng sau")
          }
        }
        CalendarDays(month, selectedDate, today, onSelect)
      }
    },
    confirmButton = { TextButton(onClick = onDismiss) { Text("Đóng") } },
  )
}

@Composable
private fun CalendarDays(month: YearMonth, selectedDate: LocalDate, today: LocalDate, onSelect: (LocalDate) -> Unit) {
  BoxWithConstraints(Modifier.fillMaxWidth()) {
    val columns = (maxWidth / Space.touch).toInt().coerceIn(1, Weekdays.size)
    val compact = columns < Weekdays.size
    val offset = if (compact) 0 else month.atDay(1).dayOfWeek.value - 1
    val rows = (offset + month.lengthOfMonth() + columns - 1) / columns
    Column {
      if (!compact) {
        Row(Modifier.fillMaxWidth()) {
          Weekdays.forEach { weekday ->
            Box(Modifier.weight(1f).heightIn(min = 28.dp), contentAlignment = Alignment.Center) {
              Text(weekday, style = MaterialTheme.typography.labelSmall)
            }
          }
        }
      }
      repeat(rows) { row ->
        Row(Modifier.fillMaxWidth()) {
          repeat(columns) { column ->
            val day = row * columns + column - offset + 1
            if (day in 1..month.lengthOfMonth()) {
              val date = month.atDay(day)
              CalendarDay(date, date == selectedDate, date <= today, compact, Modifier.weight(1f), onSelect)
            } else {
              Box(Modifier.weight(1f))
            }
          }
        }
      }
    }
  }
}

@Composable
private fun CalendarDay(
  date: LocalDate,
  selected: Boolean,
  enabled: Boolean,
  showWeekday: Boolean,
  modifier: Modifier,
  onSelect: (LocalDate) -> Unit,
) {
  val colors = MaterialTheme.colorScheme
  val tint = when {
    selected -> colors.onPrimaryContainer
    enabled -> colors.onSurface
    else -> colors.onSurfaceVariant.copy(alpha = 0.55f)
  }
  Surface(
    modifier = modifier.heightIn(min = Space.touch)
      .selectable(selected, enabled = enabled, role = Role.Button, onClick = { onSelect(date) })
      .semantics { contentDescription = date.asDateLabel() },
    shape = CircleShape,
    color = if (selected) colors.primaryContainer else colors.surfaceContainerHigh,
  ) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
      Text(date.dayOfMonth.toString(), style = MaterialTheme.typography.bodyMedium, color = tint)
      if (showWeekday) Text(Weekdays[date.dayOfWeek.value - 1], style = MaterialTheme.typography.labelSmall, color = tint)
    }
  }
}
