package com.mymoney.app.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.mymoney.app.BuildConfig
import com.mymoney.app.ui.components.Glyph
import com.mymoney.app.ui.components.IconBadge
import com.mymoney.app.ui.components.MoneyCard
import com.mymoney.app.ui.components.ScreenColumn
import com.mymoney.app.ui.components.ScreenHeading
import com.mymoney.app.ui.theme.ThemeMode

@Composable
fun SettingsScreen(mode: ThemeMode, onThemeChange: (ThemeMode) -> Unit, modifier: Modifier = Modifier) {
  ScreenColumn(modifier) {
    ScreenHeading("Cài đặt")
    Text("Giao diện", style = MaterialTheme.typography.titleLarge)
    MoneyCard(Modifier.fillMaxWidth()) {
      Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ThemeMode.entries.forEach { option ->
          val glyph = when (option) {
            ThemeMode.DARK -> Glyph.MOON
            ThemeMode.LIGHT -> Glyph.SUN
            ThemeMode.SYSTEM -> Glyph.SYSTEM
          }
          val selected = option == mode
          Row(
            Modifier.fillMaxWidth().heightIn(min = 52.dp)
              .selectable(selected, role = Role.RadioButton, onClick = { onThemeChange(option) }),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            IconBadge(glyph, MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f)) {
              Text(option.label, style = MaterialTheme.typography.titleMedium)
              Text(option.description, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
            RadioButton(selected = selected, onClick = null)
          }
        }
      }
    }
    Text("Quản lý tài chính", style = MaterialTheme.typography.titleLarge)
    MoneyCard(Modifier.fillMaxWidth()) {
      SettingRow(Glyph.CALENDAR, "Chu kỳ tài chính", "Từ ngày 10 đến ngày 9 tháng sau")
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
      SettingRow(Glyph.RECEIPT, "Danh mục giao dịch", "Chỉnh sửa danh mục chưa khả dụng")
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
      SettingRow(Glyph.BELL, "Tự động ghi nhận giao dịch", "Chưa triển khai")
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
      SettingRow(Glyph.LOCK, "Bảo mật", "Chưa triển khai")
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
      SettingRow(Glyph.CLOUD, "Sao lưu và khôi phục", "Chưa triển khai")
    }
    MoneyCard(Modifier.fillMaxWidth()) {
      SettingRow(Glyph.WALLET, "Phiên bản ứng dụng", BuildConfig.VERSION_NAME)
    }
  }
}

@Composable
private fun SettingRow(icon: Glyph, title: String, detail: String) {
  Row(
    Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    IconBadge(icon, MaterialTheme.colorScheme.onSurfaceVariant)
    Column(Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.titleMedium)
      Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
  }
}
