package com.mymoney.app.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import com.mymoney.app.domain.account.AccountResult
import com.mymoney.app.domain.account.BankLinkChange
import com.mymoney.app.domain.account.BankWallet
import com.mymoney.app.notification.InboxAccess
import com.mymoney.app.notification.InboxItem
import com.mymoney.app.notification.InboxMatch
import com.mymoney.app.notification.displayName
import com.mymoney.app.notification.label
import com.mymoney.app.data.local.dao.InboxStatus
import com.mymoney.app.data.local.entity.ImportState
import com.mymoney.app.notification.normalizedAccount
import com.mymoney.app.ui.account.AccountEditorViewModel
import com.mymoney.app.ui.components.ChoiceDialog
import com.mymoney.app.ui.components.SelectionField
import com.mymoney.app.ui.screens.account.BankNumberField
import com.mymoney.app.ui.screens.account.ReceiveSwitch
import com.mymoney.app.ui.screens.account.ShowAccountNumber
import com.mymoney.app.ui.theme.Space
import kotlinx.coroutines.launch

@Composable
internal fun InboxWalletActions(
  item: InboxItem, match: InboxMatch, wallets: List<BankWallet>,
  capture: InboxAccess, editor: AccountEditorViewModel, status: InboxStatus? = null,
) {
  var action by remember(item.id) { mutableStateOf("") }
  val close = { action = "" }
  val linked = wallets.filter { it.link?.bank == item.bank && it.link.token == item.accountToken }
  val decided = status != null && status.state != ImportState.PENDING
  if (status != null) Text((if (status.id != item.id) "Trùng tin · " else "") + status.state.label, style = MaterialTheme.typography.titleSmall)
  Text(match.message + (match.wallet?.let { " · ${it.name}" } ?: ""), style = MaterialTheme.typography.titleSmall)
  if (!decided && match.source != null && match.destination != null) {
    Text("Đề xuất chuyển nội bộ · ${match.source.name} → ${match.destination.name}")
  } else if (!decided && item.source.isNotEmpty() && item.destination.isNotEmpty()) {
    Text("Cần xác nhận tài khoản đối ứng.", style = MaterialTheme.typography.bodySmall)
  }
  if (item.accountToken != null) TextButton({ action = "show" }) { Text("Xem số tài khoản") }
  if (linked.isEmpty()) {
    TextButton({ action = "link" }, enabled = wallets.any { it.active }) { Text("Liên kết với ví") }
  } else if (match.wallet == null && linked.size == 1) {
    Text("Kiểm tra liên kết trong Ví trước khi tiếp nhận.", style = MaterialTheme.typography.bodySmall)
  }
  if (!decided && match.choices.isNotEmpty() && linked.size != 1) {
    TextButton({ action = "once" }) { Text("Chọn ví cho giao dịch này") }
  }
  when (action) {
    "show" -> ShowAccountNumber({ if (action == "show") close() }) { capture.accountNumber(item.id) }
    "once", "link" -> {
      val linking = action == "link"
      val choices = if (linking) wallets.filter { it.active } else match.choices
      ConfirmWallet(item, choices, linking, capture, editor, close)
    }
  }
}

@Composable
private fun ConfirmWallet(
  item: InboxItem, choices: List<BankWallet>, linking: Boolean, capture: InboxAccess,
  editor: AccountEditorViewModel, close: () -> Unit,
) {
  var selected by remember { mutableStateOf<BankWallet?>(null) }
  var choosing by remember { mutableStateOf(false) }
  var receive by remember { mutableStateOf(true) }
  val legacy = remember { TextFieldState() }
  var error by remember { mutableStateOf<String?>(null) }
  var busy by remember { mutableStateOf(false) }
  val scope = rememberCoroutineScope()
  val needsNumber = linking && item.accountToken == null
  val wallet = choices.singleOrNull { it.id == selected?.id && it.link?.revision == selected?.link?.revision }
  val previous = wallet?.link
  AlertDialog(
    properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn),
    onDismissRequest = { if (!busy) close() },
    title = { Text(if (linking) "Liên kết với ví" else "Chọn ví một lần") },
    text = {
      Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        Text("${item.bank.displayName} · ••••${item.account}")
        if (needsNumber) {
          Text("Tin cũ chỉ lưu dấu đối chiếu. Nhập đủ số để kiểm tra.", style = MaterialTheme.typography.bodySmall)
          BankNumberField(legacy)
        }
        SelectionField("Ví", wallet?.name, "Chọn ví đang hoạt động", { if (!busy) choosing = true })
        if (linking) {
          if (previous != null) Text("Sẽ thay liên kết ${previous.bank.displayName} · ••••${previous.lastFour.orEmpty()}.",
            color = MaterialTheme.colorScheme.error)
          ReceiveSwitch(receive) { if (!busy) receive = it }
          Text("Chỉ liên kết tài khoản của bạn. Không thay đổi số dư và lịch sử.")
        } else Text("Chỉ áp dụng cho thông báo này. Không lưu liên kết hoặc ghi sổ.")
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
      }
    },
    confirmButton = {
      TextButton(enabled = !busy && wallet != null && (!needsNumber || normalizedAccount(legacy.text.toString()) != null),
        onClick = {
          if (wallet == null || busy) return@TextButton
          busy = true
          scope.launch {
            val failure = "Thông báo đã hết hạn hoặc không thể xác minh. Vui lòng kiểm tra lại."
            error = if (!linking) {
              if (capture.selectWallet(item.id, wallet.id, previous?.revision)) null else failure
            } else {
              val number = capture.accountNumber(item.id, legacy.text.toString())
              when {
                number == null -> failure
                needsNumber && !capture.selectWallet(item.id, null, null, number) -> failure
                else -> {
                  val change = BankLinkChange(previous?.revision, item.bank, number, receive)
                  (editor.changeLink(wallet.id, change) as? AccountResult.Failure)?.error?.messageVi
                }
              }
            }
            busy = false
            if (error == null) close()
          }
        }) { Text(if (linking) "Xác nhận liên kết" else "Xác nhận chọn ví") }
    },
    dismissButton = { TextButton(close, enabled = !busy) { Text("Quay lại") } },
  )
  if (choosing) ChoiceDialog("Chọn ví", choices, wallet,
    { it.name + (it.link?.let { link -> " · ${link.bank.displayName} ••••${link.lastFour.orEmpty()}" } ?: "") },
    { selected = it; choosing = false }, { choosing = false })
}
