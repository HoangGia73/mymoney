package com.mymoney.app.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mymoney.app.BuildConfig
import com.mymoney.app.ui.account.AccountEditorViewModel
import com.mymoney.app.ui.components.AppAvatar
import com.mymoney.app.ui.components.Glyph
import com.mymoney.app.ui.components.IconBadge
import com.mymoney.app.ui.components.MoneyCard
import com.mymoney.app.ui.components.MoneyIcon
import com.mymoney.app.ui.components.ScreenColumn
import com.mymoney.app.ui.components.ScreenHeading
import com.mymoney.app.ui.theme.ThemeMode
import com.mymoney.app.ui.theme.MoneyShape
import com.mymoney.app.ui.theme.Space
import com.mymoney.app.ui.privacy.LocalBalancesVisible

@Composable
internal fun SettingsScreen(mode: ThemeMode, onThemeChange: (ThemeMode) -> Unit,
  onBalanceVisibilityChange: (Boolean) -> Unit, editor: AccountEditorViewModel, modifier: Modifier = Modifier) {
  val balancesVisible = LocalBalancesVisible.current
  var showInbox by rememberSaveable { mutableStateOf(false) }
  var panel by rememberSaveable { mutableStateOf("") }
  if (panel.isNotEmpty()) {
    val close = { panel = "" }
    BackHandler(onBack = close)
    if (panel == "capture") CaptureSettings(modifier, balancesVisible, close)
    else AlertSettings(modifier, close)
    return
  }
  if (showInbox) {
    BackHandler { showInbox = false }
    NotificationSettings(modifier, balancesVisible, editor) { showInbox = false }
    return
  }
  ScreenColumn(modifier) {
    Row(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalAlignment = Alignment.CenterVertically) {
      AppAvatar()
      ScreenHeading("Cài đặt", "My Money")
    }
    Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
      Text("Giao diện", style = MaterialTheme.typography.titleLarge)
      Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(Space.xs),
      ) {
        ThemeMode.entries.forEach { option ->
          ThemeOption(
            option = option,
            selected = option == mode,
            onClick = { onThemeChange(option) },
            modifier = Modifier.weight(1f).fillMaxHeight(),
          )
        }
      }
    }
    Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
      Text("Quản lý tài chính", style = MaterialTheme.typography.titleLarge)
      MoneyCard(Modifier.fillMaxWidth()) {
        SettingRow(Glyph.CALENDAR, "Chu kỳ tài chính", "Từ ngày 10 đến ngày 9 tháng sau")
        SettingRow(Glyph.RECEIPT, "Danh mục giao dịch", "Chỉnh sửa danh mục chưa khả dụng")
        Box(Modifier.fillMaxWidth().clickable(role = Role.Button) { showInbox = true }) {
          SettingRow(Glyph.BELL, "Tự động ghi nhận giao dịch", "Quyền truy cập và hộp thư ngân hàng  ›")
        }
        Box(Modifier.fillMaxWidth().clickable(role = Role.Button) { panel = "capture" }) {
          SettingRow(Glyph.RECEIPT, "Hứng thông báo ngân hàng", "Lịch sử thông báo gốc và chẩn đoán  ›")
        }
        Box(Modifier.fillMaxWidth().clickable(role = Role.Button) { panel = "alerts" }) {
          SettingRow(Glyph.BELL, "Thông báo giao dịch", "Thông báo do My Money gửi sau khi lưu  ›")
        }
      }
    }
    Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
      Text("Dữ liệu và bảo mật", style = MaterialTheme.typography.titleLarge)
      MoneyCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
          Text("Hiển thị số dư", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
          TextButton(onClick = { onBalanceVisibilityChange(!balancesVisible) }) {
            Text(if (balancesVisible) "Đang hiện" else "Đang ẩn")
          }
        }
        SettingRow(Glyph.LOCK, "Bảo mật", "Chưa triển khai")
        SettingRow(Glyph.CLOUD, "Sao lưu và khôi phục", "Chưa triển khai")
      }
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = Space.xs), verticalAlignment = Alignment.CenterVertically) {
      Text("Phiên bản ứng dụng", Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
      Text(BuildConfig.VERSION_NAME, style = MaterialTheme.typography.labelMedium)
    }
  }
}

@Composable
private fun ThemeOption(option: ThemeMode, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
  val colors = MaterialTheme.colorScheme
  val glyph = when (option) {
    ThemeMode.DARK -> Glyph.MOON
    ThemeMode.LIGHT -> Glyph.SUN
    ThemeMode.SYSTEM -> Glyph.SYSTEM
  }
  Surface(
    modifier = modifier.selectable(selected, role = Role.RadioButton, onClick = onClick),
    shape = MoneyShape.field,
    color = if (selected) colors.primaryContainer else colors.surface,
    contentColor = if (selected) colors.onPrimaryContainer else colors.onSurface,
  ) {
    Box {
      Column(
        Modifier.fillMaxWidth().heightIn(min = 104.dp).padding(Space.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Space.xs, Alignment.CenterVertically),
      ) {
        MoneyIcon(glyph, size = 22.dp)
        Text(
          option.label,
          style = MaterialTheme.typography.labelMedium,
          textAlign = TextAlign.Center,
        )
      }
      if (selected) {
        Box(Modifier.align(Alignment.TopEnd).padding(Space.xs)) {
          MoneyIcon(Glyph.CHECK, tint = colors.onPrimaryContainer, size = 14.dp)
        }
      }
    }
  }
}

@Composable
private fun SettingRow(icon: Glyph, title: String, detail: String) {
  Row(
    Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(Space.sm),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    IconBadge(icon, MaterialTheme.colorScheme.onSurfaceVariant)
    Column(Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.titleSmall)
      Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
  }
}
