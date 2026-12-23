package com.mymoney.app.ui.screens.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.mymoney.app.domain.account.AccountResult
import com.mymoney.app.domain.account.BankLink
import com.mymoney.app.domain.account.BankLinkChange
import com.mymoney.app.notification.Bank
import com.mymoney.app.notification.displayName
import com.mymoney.app.notification.normalizedAccount
import com.mymoney.app.ui.account.AccountEditorViewModel
import com.mymoney.app.ui.components.ChoiceDialog
import com.mymoney.app.ui.components.MoneyCard
import com.mymoney.app.ui.components.SelectionField
import com.mymoney.app.ui.theme.Space

@Composable
internal fun ReceiveSwitch(enabled: Boolean, onChange: (Boolean) -> Unit) {
  Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    Text("Tiếp nhận giao dịch từ thông báo", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
    Switch(enabled, onCheckedChange = onChange)
  }
}

@Composable
internal fun BankNumberField(state: TextFieldState) {
  var visible by remember { mutableStateOf(false) }
  LifecycleResumeEffect(Unit) { onPauseOrDispose { visible = false } }
  val value = state.text.toString()
  val normalized = normalizedAccount(value)
  OutlinedSecureTextField(
    state, Modifier.fillMaxWidth(),
    label = { Text("Số tài khoản ngân hàng") },
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
    textObfuscationMode = if (visible) TextObfuscationMode.Visible else TextObfuscationMode.Hidden,
    isError = value.isNotEmpty() && normalized == null,
    supportingText = { Text(normalized?.let { "••••${it.takeLast(4)}" } ?: "6–20 chữ số, không được toàn số 0") },
    trailingIcon = { TextButton({ visible = !visible }) { Text(if (visible) "Ẩn" else "Xem") } },
  )
}

@Composable
internal fun ShowAccountNumber(close: () -> Unit, read: suspend () -> String?) {
  var value by remember { mutableStateOf<String?>(null) }
  LifecycleResumeEffect(Unit) { onPauseOrDispose { value = null; close() } }
  LaunchedEffect(Unit) { value = read() ?: "Không thể xác minh số tài khoản." }
  AlertDialog(onDismissRequest = close, properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn),
    title = { Text("Số tài khoản ngân hàng") }, text = { Text(value ?: "Đang kiểm tra…") },
    confirmButton = { TextButton(close) { Text("Ẩn") } })
}

@Composable
internal fun BankLinkFields(
  id: String?, link: BankLink?, change: BankLinkChange?, editor: AccountEditorViewModel,
  editing: Boolean, onEdit: () -> Unit = {}, update: (BankLinkChange?) -> Unit,
) {
  var dialog by remember(id, link?.revision) { mutableStateOf("") }
  val bank = if (change != null) change.bank else link?.bank
  val number = change?.number
  val suffix = number?.takeLast(4) ?: link?.lastFour
  val enabled = change?.enabled ?: link?.enabled ?: false
  val status = when {
    bank == null -> "Chưa liên kết"
    change != null -> "Cần xác nhận · Lưu tài khoản để áp dụng"
    else -> link?.status.orEmpty()
  }
  MoneyCard(Modifier.fillMaxWidth()) {
    Text("Liên kết ngân hàng", style = MaterialTheme.typography.titleMedium)
    Text(status, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
    if (bank == null) {
      Text("Không bắt buộc khi nhập giao dịch thủ công.", style = MaterialTheme.typography.bodySmall)
      TextButton({ if (editing) dialog = "edit" else onEdit() }) { Text("Liên kết tài khoản ngân hàng") }
    } else {
      Text(bank.displayName + (suffix?.let { "  ·  ••••$it" } ?: ""))
      if (suffix != null) {
        TextButton({ dialog = "show" }) { Text("Xem đầy đủ") }
        ReceiveSwitch(enabled) { update(BankLinkChange(link?.revision, bank, number, it)) }
        Text("Cần bật thu nhận chung trong Cài đặt. Giao dịch vẫn chờ bạn duyệt.",
          style = MaterialTheme.typography.bodySmall)
      }
      Row {
        TextButton({ if (editing) dialog = "edit" else onEdit() }) { Text("Đổi liên kết") }
        TextButton({ dialog = "remove" }) { Text("Hủy liên kết", color = MaterialTheme.colorScheme.error) }
      }
    }
    if (editing && change != null) TextButton({ update(null) }) { Text("Hoàn tác thay đổi") }
  }
  val close = { dialog = "" }
  when (dialog) {
    "show" -> ShowAccountNumber({ if (dialog == "show") close() }) {
      number ?: if (id != null && link != null)
        (editor.reveal(id, link.revision) as? AccountResult.Success)?.value else null
    }
    "edit" -> EditLinkDialog(bank, number, enabled, close) { selected, digits, receive ->
      update(BankLinkChange(link?.revision, selected, digits, receive))
      close()
    }
    "remove" -> AlertDialog(onDismissRequest = close,
      title = { Text("Hủy liên kết ngân hàng?") },
      text = { Text("Số dư và lịch sử được giữ nguyên. Các thông báo chưa ghi sẽ được đối chiếu lại.") },
      confirmButton = { TextButton({
        update(if (link == null) null else BankLinkChange(link.revision, null))
        close()
      }) { Text("Hủy liên kết") } },
      dismissButton = { TextButton(close) { Text("Giữ lại") } })
  }
}

@Composable
private fun EditLinkDialog(
  initial: Bank?, number: String?, enabled: Boolean, close: () -> Unit,
  apply: (Bank, String, Boolean) -> Unit,
) {
  var bank by remember { mutableStateOf(initial) }
  var choose by remember { mutableStateOf(false) }
  val digits = remember { TextFieldState(number.orEmpty()) }
  var receive by remember { mutableStateOf(enabled) }
  val valid = normalizedAccount(digits.text.toString())
  AlertDialog(onDismissRequest = close, properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn),
    title = { Text("Liên kết ngân hàng") },
    text = {
      Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        SelectionField("Ngân hàng", bank?.displayName, "Chọn ngân hàng", { choose = true })
        BankNumberField(digits)
        ReceiveSwitch(receive) { receive = it }
        Text("Chỉ nhập số tài khoản của bạn. Không cần mật khẩu, PIN hay OTP.", style = MaterialTheme.typography.bodySmall)
      }
    },
    confirmButton = { TextButton({ apply(checkNotNull(bank), checkNotNull(valid), receive) },
      enabled = bank != null && valid != null) { Text("Xác nhận") } },
    dismissButton = { TextButton(close) { Text("Quay lại") } })
  if (choose) ChoiceDialog("Ngân hàng", Bank.entries, bank, { it.displayName },
    { bank = it; choose = false }, { choose = false })
}
