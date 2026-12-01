package com.mymoney.app.ui.screens.transaction

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import com.mymoney.app.model.asDateLabel
import com.mymoney.app.ui.components.Glyph
import com.mymoney.app.ui.components.MoneyIcon
import java.time.LocalDate
import java.time.YearMonth

@Composable
internal fun TransactionDateDialog(
  selectedDate: LocalDate,
  today: LocalDate,
  onSelect: (LocalDate) -> Unit,
  onDismiss: () -> Unit,
) {
  var shownMonth by rememberSaveable { mutableStateOf(YearMonth.from(selectedDate).toString()) }
  val month = YearMonth.parse(shownMonth)
  val offset = month.atDay(1).dayOfWeek.value - 1
  val rows = (offset + month.lengthOfMonth() + 6) / 7

  AlertDialog(
    onDismissRequest = onDismiss,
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
        Row(Modifier.fillMaxWidth()) {
          listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN").forEach { weekday ->
            Box(Modifier.weight(1f).heightIn(min = 28.dp), contentAlignment = Alignment.Center) {
              Text(weekday, style = MaterialTheme.typography.labelSmall)
            }
          }
        }
        repeat(rows) { week ->
          Row(Modifier.fillMaxWidth()) {
            repeat(7) { day ->
              val dayNumber = week * 7 + day - offset + 1
              if (dayNumber in 1..month.lengthOfMonth()) {
                val date = month.atDay(dayNumber)
                val selected = date == selectedDate
                Surface(
                  modifier = Modifier.weight(1f).heightIn(min = 44.dp)
                    .selectable(selected, enabled = date <= today, role = Role.Button, onClick = { onSelect(date) })
                    .semantics { contentDescription = date.asDateLabel() },
                  shape = CircleShape,
                  color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Text(
                      dayNumber.toString(),
                      style = MaterialTheme.typography.bodyMedium,
                      color = when {
                        selected -> MaterialTheme.colorScheme.onPrimaryContainer
                        date > today -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                        else -> MaterialTheme.colorScheme.onSurface
                      },
                    )
                  }
                }
              } else {
                Box(Modifier.weight(1f))
              }
            }
          }
        }
      }
    },
    confirmButton = { TextButton(onClick = onDismiss) { Text("Đóng") } },
  )
}
