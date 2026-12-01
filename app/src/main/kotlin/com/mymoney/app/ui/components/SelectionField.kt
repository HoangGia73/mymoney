package com.mymoney.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.mymoney.app.ui.theme.MoneyShape
import com.mymoney.app.ui.theme.Space

@Composable
fun SelectionField(
  label: String,
  value: String?,
  placeholder: String,
  onClick: () -> Unit,
  icon: Glyph = Glyph.CHEVRON_DOWN,
  leadingIcon: Glyph? = null,
  error: String? = null,
) {
  val colors = MaterialTheme.colorScheme
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Surface(
      onClick = onClick,
      modifier = Modifier.fillMaxWidth(),
      shape = MoneyShape.field,
      border = if (error == null) null else BorderStroke(1.dp, colors.error),
      color = colors.surface,
    ) {
      Row(
        Modifier.heightIn(min = 56.dp).padding(horizontal = Space.md, vertical = Space.xs),
        horizontalArrangement = Arrangement.spacedBy(Space.sm),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (leadingIcon != null) IconBadge(leadingIcon, colors.primary)
        Column(Modifier.weight(1f)) {
          Text(label, color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
          Text(
            value ?: placeholder,
            color = if (value == null) colors.onSurfaceVariant else colors.onSurface,
            style = MaterialTheme.typography.titleSmall,
          )
        }
        MoneyIcon(icon, tint = colors.onSurfaceVariant, size = 20.dp)
      }
    }
    if (error != null) {
      Text(error, Modifier.padding(start = 12.dp), color = colors.error, style = MaterialTheme.typography.bodySmall)
    }
  }
}

@Composable
fun <T> ChoiceDialog(
  title: String,
  choices: List<T>,
  selected: T?,
  label: (T) -> String,
  onSelect: (T) -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = {
      Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()).selectableGroup()) {
        choices.forEach { choice ->
          Row(
            Modifier.fillMaxWidth()
              .selectable(selected = choice == selected, role = Role.RadioButton, onClick = { onSelect(choice) })
              .heightIn(min = 48.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            RadioButton(selected = choice == selected, onClick = null)
            Text(label(choice))
          }
        }
      }
    },
    confirmButton = { TextButton(onClick = onDismiss) { Text("Đóng") } },
  )
}
