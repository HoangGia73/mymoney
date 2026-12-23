package com.mymoney.app.ui.screens.settings

import android.content.Intent
import kotlinx.coroutines.flow.catch
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mymoney.app.domain.model.FinanceZone
import com.mymoney.app.notification.Bank
import com.mymoney.app.notification.CaptureController
import com.mymoney.app.notification.Direction
import com.mymoney.app.notification.InboxItem
import com.mymoney.app.notification.matchInbox
import com.mymoney.app.domain.account.AccountResult
import com.mymoney.app.ui.account.AccountEditorViewModel
import com.mymoney.app.ui.components.MoneyCard
import com.mymoney.app.ui.components.ScreenHeading
import com.mymoney.app.ui.privacy.privateVnd
import com.mymoney.app.ui.theme.Space
import com.mymoney.app.ui.theme.moneyColors
import java.time.Instant
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val stamp = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss", Locale.ROOT)
internal fun displayTime(ms: Long) = stamp.format(Instant.ofEpochMilli(ms).atZone(FinanceZone))

@Composable
internal fun NotificationSettings(modifier: Modifier, visible: Boolean, editor: AccountEditorViewModel, back: () -> Unit) {
  val context = LocalContext.current
  val capture = remember { CaptureController.get(context) }
  val state by capture.state.collectAsStateWithLifecycle()
  val directory by editor.bankWallets.collectAsStateWithLifecycle(initialValue = null)
  val wallets = (directory as? AccountResult.Success)?.value
  val imports = remember(context) { com.mymoney.app.notification.BankImports.local(context) }
  var attempt by remember { androidx.compose.runtime.mutableIntStateOf(0) }
  var loadError by remember { mutableStateOf(false) }
  val statuses by remember(state.items, attempt) {
    imports.statuses(state.items).catch { loadError = true }
  }.collectAsStateWithLifecycle(initialValue = emptyMap())
  val queue by remember(attempt) {
    imports.observeQueue().catch { loadError = true }
  }.collectAsStateWithLifecycle(initialValue = null)
  var pending by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
  val ready = queue
  if (pending && ready != null && !loadError) {
    PendingScreen(modifier, imports, ready, state.items, visible) { pending = false }
    return
  }
  var confirm by remember { mutableStateOf(false) }
  var unavailable by remember { mutableStateOf(false) }
  val colors = MaterialTheme.colorScheme
  val type = MaterialTheme.typography
  LazyColumn(modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = Space.page, vertical = Space.md),
    verticalArrangement = Arrangement.spacedBy(Space.md)) {
    item {
      TextButton(onClick = back) { Text("‹  Cài đặt") }
      ScreenHeading("Tự động ghi nhận giao dịch", "Kiểm tra thông báo ngân hàng")
    }
    item {
      MoneyCard(Modifier.fillMaxWidth(), color = colors.primaryContainer) {
        Text("Chỉ ghi sổ sau khi bạn xác nhận. Xóa hộp thư hoặc thu hồi quyền vẫn giữ giao dịch chờ và lịch sử xử lý.",
          color = colors.onPrimaryContainer, style = type.bodyMedium)
        when {
          loadError -> TextButton({ loadError = false; attempt++ }) { Text("Không thể tải giao dịch · Thử lại") }
          ready == null -> Text("Đang tải giao dịch…")
          else -> Button({ pending = true }) { Text("Giao dịch chờ xác nhận · " + ready.cards.size) }
        }
      }
    }
    item {
      MoneyCard(Modifier.fillMaxWidth()) {
        Text(when {
          !state.ready -> "Đang kiểm tra quyền…"
          state.granted -> "Đã cấp quyền đọc thông báo"
          else -> "Chưa cấp quyền đọc thông báo"
        }, style = type.titleMedium)
        Text("Để cấp hoặc thu hồi quyền, mở cài đặt Android, chọn My Money rồi bật hoặc tắt quyền truy cập thông báo. Quyền này có phạm vi rộng. My Money chỉ đọc nội dung từ hai ứng dụng đã xác minh.",
          style = type.bodySmall, color = colors.onSurfaceVariant)
        Button(onClick = {
          unavailable = runCatching {
            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
          }.isFailure
        }) { Text("Mở cài đặt quyền") }
        if (unavailable) Text("Tìm “Truy cập thông báo” trong Cài đặt Android.", color = colors.error)
        Row(Modifier.fillMaxWidth().toggleable(state.enabled, enabled = state.granted, role = Role.Switch,
          onValueChange = capture::toggle), verticalAlignment = Alignment.CenterVertically) {
          Column(Modifier.weight(1f)) {
            Text("Thu nhận thông báo", style = type.titleSmall)
            Text(if (state.enabled) "Đang bật" else "Đang tắt", style = type.bodySmall)
          }
          Switch(state.enabled, onCheckedChange = null, enabled = state.granted)
        }
        Text(if (state.connected) "Dịch vụ đã kết nối" else "Dịch vụ chưa kết nối", style = type.bodyMedium)
        if (state.granted && !state.connected) {
          TextButton(onClick = { capture.refresh() }) { Text("Kiểm tra lại kết nối") }
        }
        state.warning?.let { Text(it, color = colors.error, style = type.bodyMedium) }
      }
    }
    item {
      MoneyCard(Modifier.fillMaxWidth()) {
        Bank.entries.forEach { bank ->
          Text(bank.label, style = type.titleSmall)
          val status = when {
            !state.granted -> "Chưa kiểm tra nguồn"
            bank in state.verified -> "Đã xác minh nguồn"
            else -> "Chưa cài hoặc chưa xác minh được nguồn"
          }
          Text(status + if (bank == Bank.TECH) " · Nhận từ ngân hàng khác" else " · Tiền vào và tiền ra",
            style = type.bodySmall, color = colors.onSurfaceVariant)
        }
        Text("Giao dịch không có thông báo cần nhập tay, kể cả chuyển giữa hai tài khoản Techcombank.",
          style = type.bodySmall)
      }
    }
    item {
      Text("Hộp thư · ${state.items.size} thông báo", style = type.titleLarge)
      val last = state.items.firstOrNull()
      Text(if (last == null) "Chưa nhận được thông báo giao dịch phù hợp."
        else "Nhận gần nhất · ${displayTime(last.received)}", style = type.bodyMedium)
      Text("Lưu trên máy tối đa 7 ngày hoặc 200 mục. Thu hồi quyền sẽ xóa hộp thư. Tắt thu nhận vẫn giữ các mục đã nhận. Lịch sử thông báo gốc có công tắc riêng trong Cài đặt.",
        color = colors.onSurfaceVariant, style = type.bodySmall)
      if (last != null || state.warning != null) {
        TextButton(onClick = { confirm = true }) { Text("Xóa hộp thư", color = colors.error) }
      }
    }
    if (directory == null) item { Text("Đang kiểm tra liên kết ví…") }
    if (directory is AccountResult.Failure) item { Text("Không thể kiểm tra liên kết ví.", color = colors.error) }
    items(state.items, key = { it.id }) { item ->
      NotificationRow(item, visible) {
        if (wallets != null) {
          val match = remember(item, state.items, wallets) { matchInbox(item, state.items, wallets) }
          InboxWalletActions(item, match, wallets, capture, editor, statuses[item.id])
        }
      }
    }
  }
  if (confirm) AlertDialog(
    onDismissRequest = { confirm = false },
    title = { Text("Xóa hộp thư?") },
    text = { Text("Xóa tin trong hộp thư. Giao dịch chờ, lịch sử xử lý và sổ tài chính vẫn được giữ.") },
    confirmButton = { TextButton(onClick = { capture.clear(); confirm = false }) { Text("Xóa") } },
    dismissButton = { TextButton(onClick = { confirm = false }) { Text("Hủy") } },
  )
}

@Composable
internal fun NotificationRow(item: InboxItem, visible: Boolean, actions: @Composable () -> Unit) {
  val type = MaterialTheme.typography
  val incoming = item.direction == Direction.IN
  MoneyCard(Modifier.fillMaxWidth()) {
    Text(item.bank.label, style = type.titleSmall)
    Text((if (incoming) "Tiền vào  +" else "Tiền ra  −") + item.amount.privateVnd(visible),
      style = type.titleLarge, color = if (incoming) MaterialTheme.moneyColors.income else MaterialTheme.moneyColors.expense)
    Text("Tài khoản ••••${item.account}  ·  Số dư ${item.balance.privateVnd(visible)}", style = type.bodyMedium)
    if (item.source.isNotEmpty() && item.destination.isNotEmpty()) {
      Text("Chuyển tiền  ••••${item.source} → ••••${item.destination}", style = type.bodyMedium)
    }
    Text(if (item.time.isBlank()) "Chưa rõ giờ giao dịch" else "Giao dịch · ${stamp.format(LocalDateTime.parse(item.time))}",
      style = type.bodySmall)
    Text("Đăng · ${displayTime(item.posted)}", style = type.bodySmall)
    Text(when (item.kind) {
      "SIMILAR" -> "Đã nhận diện · Có nội dung giống thông báo trước"
      "UPDATED" -> "Đã nhận diện · Nội dung đã thay đổi"
      else -> if (item.hasReference) "Đã nhận diện · Có tham chiếu" else "Đã nhận diện · Chưa rõ tham chiếu"
    }, style = type.labelMedium, color = MaterialTheme.colorScheme.primary)
    actions()
  }
}
