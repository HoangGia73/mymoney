package com.mymoney.app.ui.screens.settings

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.core.content.edit
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mymoney.app.notification.*
import com.mymoney.app.ui.components.MoneyCard
import com.mymoney.app.ui.components.ScreenHeading
import com.mymoney.app.ui.theme.Space

@Composable
private fun ToggleRow(label: String, checked: Boolean, enabled: Boolean = true, change: (Boolean) -> Unit) {
  Row(Modifier.fillMaxWidth().toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = change),
    verticalAlignment = Alignment.CenterVertically) {
    Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
    Switch(checked, null, enabled = enabled)
  }
}

private fun Context.openSettings(intent: Intent) {
  if (runCatching { startActivity(intent) }.isFailure)
    Toast.makeText(this, "Hãy mở Cài đặt Android để kiểm tra quyền.", Toast.LENGTH_LONG).show()
}

@Composable
internal fun AlertSettings(modifier: Modifier, back: () -> Unit) {
  val context = LocalContext.current
  var allowed by remember { mutableStateOf(context.canNotify()) }
  var values by remember { mutableStateOf(AlertOption.entries.associateWith { context.option(it) }) }
  val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
    allowed = context.canNotify()
  }
  LifecycleResumeEffect(context) {
    allowed = context.canNotify()
    onPauseOrDispose {}
  }
  LazyColumn(modifier, contentPadding = PaddingValues(horizontal = Space.page, vertical = Space.md),
    verticalArrangement = Arrangement.spacedBy(Space.md)) {
    item {
      TextButton(onClick = back) { Text("‹  Cài đặt") }
      ScreenHeading("Thông báo giao dịch", "My Money gửi sau khi lưu thành công")
    }
    item {
      MoneyCard(Modifier.fillMaxWidth()) {
        Text(if (allowed) "Đã cấp quyền gửi thông báo" else "Chưa có quyền gửi thông báo",
          style = MaterialTheme.typography.titleMedium)
        Text("Quyền này độc lập với quyền đọc thông báo ngân hàng. Khi bị chặn, giao dịch vẫn được lưu.",
          style = MaterialTheme.typography.bodySmall)
        if (!allowed && Build.VERSION.SDK_INT >= 33) Button(onClick = {
          permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }) { Text("Cấp quyền gửi") }
        TextButton(onClick = {
          context.openSettings(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
        }) { Text("Quản lý kênh trong Android") }
      }
    }
    item {
      MoneyCard(Modifier.fillMaxWidth()) {
        AlertOption.entries.forEach { option ->
          ToggleRow(option.label, values.getValue(option), option == AlertOption.ENABLED ||
            values.getValue(AlertOption.ENABLED)) { checked ->
            alertPrefs(context).edit { putBoolean(option.name, checked) }
            values = values + (option to checked)
            if (checked && option == AlertOption.ENABLED && !allowed && Build.VERSION.SDK_INT >= 33)
              permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            if (!checked && option in listOf(AlertOption.ENABLED, AlertOption.LOCK, AlertOption.BALANCE))
              context.getSystemService(android.app.NotificationManager::class.java).cancelAll()
          }
        }
        Text("Khi ẩn số dư toàn ứng dụng, thông báo mới sẽ ẩn cả số tiền và chi tiết. Android có thể giới hạn nội dung màn hình khóa.",
          style = MaterialTheme.typography.bodySmall)
      }
    }
  }
}

private fun Context.copyAnonymous(value: String) {
  val copied = runCatching {
    getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("My Money", value))
  }.isSuccess
  Toast.makeText(this, if (copied) "Đã sao chép bản ẩn danh" else "Không thể sao chép", Toast.LENGTH_SHORT).show()
}

private fun CaptureState.report() = buildString {
  appendLine("My Money 4.2.1 · Android API " + Build.VERSION.SDK_INT)
  appendLine("Quyền đọc " + (if (granted) "đã cấp" else "chưa cấp") +
    " · Listener " + if (connected) "đã kết nối" else "chưa kết nối")
  appendLine("Hứng " + (if (diagnostics) "bật" else "tắt") + " · Hộp thư " + if (enabled) "bật" else "tắt")
  Bank.entries.forEach { bank ->
    appendLine(bank.label + " · " + (if (!granted) "Chưa kiểm tra" else sources[bank] ?: "Đã xác minh"))
  }
  appendLine("Callback phiên này · TCB " + (callbacks[Bank.TECH] ?: 0) + " · VCB " + (callbacks[Bank.VCB] ?: 0))
  appendLine("Callback còn lưu " + traces.sumOf { it.count + it.repeated } + " · Đã hứng " + traces.count { it.captured })
  appendLine("Đã nhận diện " + traces.count { it.recognized } + " · Chưa nhận diện " +
    traces.count { it.captured && !it.recognized })
  appendLine("Bị loại " + traces.filterNot { it.captured }.sumOf { it.count } + " · Trùng " +
    traces.sumOf { it.repeated + if (it.storage == "DUPLICATE" && it.repeated == 0) 1 else 0 })
  appendLine("Trong hộp thư " + items.size + " · Lỗi lưu trữ phiên này " + storageErrors)
  val failures = traces.mapNotNull {
    when {
      it.storage == "INBOX_STORAGE" -> it.storage
      !it.recognized -> it.code
      else -> null
    }
  }
  append("Mã lỗi gần nhất · " + (lastError ?: failures.firstOrNull() ?: "—"))
  failures.distinct().forEach { code ->
    val count = traces.filter { it.code == code || it.storage == code }.sumOf { it.count }
    append("\n$code · $count")
  }
}

@Composable
internal fun CaptureSettings(modifier: Modifier, visible: Boolean, back: () -> Unit) {
  val context = LocalContext.current
  val capture = remember { CaptureController.get(context) }
  val state by capture.state.collectAsStateWithLifecycle()
  var history by rememberSaveable { mutableStateOf(false) }
  if (history) {
    BackHandler { history = false }
    HistoryScreen(modifier, state.traces, visible, { history = false }, capture::removeTrace)
    return
  }
  val report = state.report()
  LazyColumn(modifier, contentPadding = PaddingValues(horizontal = Space.page, vertical = Space.md),
    verticalArrangement = Arrangement.spacedBy(Space.md)) {
    item {
      TextButton(onClick = back) { Text("‹  Cài đặt") }
      ScreenHeading("Hứng thông báo ngân hàng", "Chẩn đoán trên thiết bị · Không ghi sổ")
    }
    item {
      MoneyCard(Modifier.fillMaxWidth()) {
        Text(if (state.granted) "Đã cấp quyền đọc thông báo" else "Chưa cấp quyền đọc thông báo",
          style = MaterialTheme.typography.titleMedium)
        Text("Chỉ bật khi cần kiểm tra. Nội dung gốc có thể chứa tên, tài khoản và số dư. Lưu mã hóa tối đa 200 mục trong 7 ngày. Tắt để ngừng hứng. Thu hồi quyền sẽ xóa cả hai lịch sử khi ứng dụng phát hiện.",
          style = MaterialTheme.typography.bodySmall)
        TextButton(onClick = { context.openSettings(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }) {
          Text("Mở cài đặt quyền đọc")
        }
        ToggleRow("Hứng thông báo gốc", state.diagnostics, state.granted) { capture.toggle(it, true) }
        Text("Để lưu cả kết quả nhận diện vào hộp thư, bật Thu nhận thông báo trong Tự động ghi nhận giao dịch.",
          style = MaterialTheme.typography.bodySmall)
        Button(onClick = { history = true }) { Text("Lịch sử thông báo gốc") }
      }
    }
    item {
      MoneyCard(Modifier.fillMaxWidth()) {
        Text("Chẩn đoán", style = MaterialTheme.typography.titleMedium)
        Text(report, style = MaterialTheme.typography.bodyMedium)
        val last = state.traces.firstOrNull { it.bank != null }
        Text("Gần nhất · " + (state.lastCallback?.let(::displayTime) ?:
          last?.let { displayTime(it.json.optLong("last", it.received)) } ?: "—"))
        Text("Số liệu theo các mục còn lưu. Không gồm thông báo từ ứng dụng khác.", style = MaterialTheme.typography.bodySmall)
        state.warning?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        TextButton(onClick = { context.copyAnonymous(report) }) { Text("Sao chép báo cáo ẩn danh") }
        TextButton(onClick = { capture.refresh() }) { Text("Kiểm tra lại kết nối") }
      }
    }
  }
}

private enum class Filter(val label: String) {
  ALL("Tất cả trạng thái"), OK("Đã nhận diện"), UNKNOWN("Chưa nhận diện"), REJECT("Bị từ chối"),
  DUPLICATE("Trùng"), ERROR("Lỗi lưu trữ");

  fun matches(row: Trace) = when (this) {
    ALL -> true
    OK -> row.recognized
    UNKNOWN -> row.captured && !row.recognized
    REJECT -> !row.captured
    DUPLICATE -> row.storage == "DUPLICATE" || row.repeated > 0
    ERROR -> row.storage == "INBOX_STORAGE"
  }
}

@Composable
private fun Selector(options: List<String>, selected: Int, change: (Int) -> Unit) {
  var open by remember { mutableStateOf(false) }
  Box {
    TextButton(onClick = { open = true }) { Text(options[selected] + " ▾") }
    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
      options.forEachIndexed { i, label ->
        DropdownMenuItem(text = { Text(label) }, onClick = { change(i); open = false })
      }
    }
  }
}

@Composable
private fun HistoryScreen(modifier: Modifier, rows: List<Trace>, visible: Boolean, back: () -> Unit,
  remove: (String?) -> Unit) {
  var bank by rememberSaveable { mutableIntStateOf(0) }
  var status by rememberSaveable { mutableIntStateOf(0) }
  var detail by remember { mutableStateOf<String?>(null) }
  var confirm by remember { mutableStateOf(false) }
  val shown = rows.filter { (bank == 0 || it.bank == Bank.entries[bank - 1]) && Filter.entries[status].matches(it) }
  LazyColumn(modifier, contentPadding = PaddingValues(horizontal = Space.page, vertical = Space.md),
    verticalArrangement = Arrangement.spacedBy(Space.md)) {
    item {
      TextButton(onClick = back) { Text("‹  Chẩn đoán") }
      ScreenHeading("Lịch sử thông báo gốc", "Đã lưu mã hóa · " + shown.size + " mục khớp")
      Selector(listOf("Cả hai ngân hàng", "Techcombank", "Vietcombank"), bank) { bank = it }
      Selector(Filter.entries.map { it.label }, status) { status = it }
      if (rows.isNotEmpty()) TextButton(onClick = { confirm = true }) {
        Text("Xóa toàn bộ lịch sử chẩn đoán", color = MaterialTheme.colorScheme.error)
      }
      if (shown.isEmpty()) Text("Chưa có bản ghi phù hợp. Kiểm tra quyền đọc, công tắc hứng và bộ lọc.")
    }
    items(shown, key = { it.id }) { row ->
      MoneyCard(Modifier.fillMaxWidth().clickable(role = Role.Button) { detail = row.id }) {
        Text(row.bank?.label ?: "Bộ lọc · Chỉ lưu lý do", style = MaterialTheme.typography.titleSmall)
        Text(if (row.bank == null) "Số lượt " + row.count else displayTime(row.received), style = MaterialTheme.typography.bodySmall)
        Text(row.status + " · " + row.code)
        if (row.repeated > 0 || row.storage == "DUPLICATE") Text("Thông báo trùng")
        if (row.storage == "INBOX_STORAGE") Text("Lỗi lưu hộp thư", color = MaterialTheme.colorScheme.error)
        Text("Xem chi tiết  ›", color = MaterialTheme.colorScheme.primary)
      }
    }
  }
  rows.find { it.id == detail }?.let { row ->
    TraceDialog(row, visible, { detail = null }, { remove(row.id); detail = null })
  }
  if (confirm) AlertDialog(onDismissRequest = { confirm = false },
    title = { Text("Xóa toàn bộ lịch sử gốc?") },
    text = { Text("Hộp thư đã phân tích và sổ tài chính vẫn được giữ nguyên.") },
    confirmButton = { TextButton(onClick = { remove(null); confirm = false }) { Text("Xóa tất cả") } },
    dismissButton = { TextButton(onClick = { confirm = false }) { Text("Hủy") } })
}

@Composable
private fun TraceDialog(row: Trace, visible: Boolean, close: () -> Unit, delete: () -> Unit) {
  val context = LocalContext.current
  var show by remember(row.id) { mutableStateOf(false) }
  AlertDialog(onDismissRequest = close, properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn),
    title = { Text(row.bank?.label ?: "Bộ lọc") },
    text = {
      Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        row.bank?.let { Text(it.appId) }
        Text((if (row.bank == null) "Số lượt " + row.count else displayTime(row.received)) + " · Đã lưu mã hóa")
        Text(row.status + " · " + row.code)
        if (row.captured) {
          Text("Đã hứng thông báo · Nguồn đã xác minh")
          Text("ID " + row.json.getInt("notificationId") + " · Key băm " + row.json.getString("key"))
          Text("Hộp thư · " + when (row.storage) {
            "SAVED" -> "Đã lưu khi nhận"
            "DUPLICATE" -> "Thông báo trùng"
            "INBOX_STORAGE" -> "Lỗi lưu trữ"
            "OFF" -> "Đã tắt lưu kết quả"
            else -> "Chưa lưu"
          })
          if (row.repeated > 0) Text("Số lần lặp " + row.repeated)
          if (visible) ToggleRow("Xem dữ liệu gốc", show) { show = it }
          else Text("Đang ẩn dữ liệu tài chính theo cài đặt chung.")
          if (visible && show) {
            Text("Title\n" + (row.title ?: "—"))
            Text("Text\n" + (row.text ?: "—"))
            Text("BigText\n" + (row.big ?: "—"))
          }
        }
        TextButton(onClick = { context.copyAnonymous(row.anonymous()) }) { Text("Sao chép bản ẩn danh") }
      }
    },
    confirmButton = { TextButton(onClick = close) { Text("Đóng") } },
    dismissButton = { TextButton(onClick = delete) { Text("Xóa mục", color = MaterialTheme.colorScheme.error) } })
}
