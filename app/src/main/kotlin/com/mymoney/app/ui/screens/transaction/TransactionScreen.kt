package com.mymoney.app.ui.screens.transaction

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.insert
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mymoney.app.model.Category
import com.mymoney.app.model.TransactionType
import com.mymoney.app.model.Wallet
import com.mymoney.app.model.WalletId
import com.mymoney.app.model.asDateLabel
import com.mymoney.app.ui.components.ChoiceDialog
import com.mymoney.app.ui.components.Glyph
import com.mymoney.app.ui.components.MoneyIcon
import com.mymoney.app.ui.components.ScreenColumn
import com.mymoney.app.ui.components.ScreenHeading
import com.mymoney.app.ui.components.SelectionField
import java.time.LocalDate

private enum class FormDialog { ACCOUNT, DESTINATION, CATEGORY, DATE, NOTICE }

private val AmountInput = InputTransformation {
  if (length > 12 || asCharSequence().any { it !in '0'..'9' }) revertAllChanges()
}

private val VndGrouping = OutputTransformation {
  for (index in length - 3 downTo 1 step 3) insert(index, ".")
}

@Composable
fun TransactionScreen(
  wallets: List<Wallet>,
  today: LocalDate,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var draft by rememberSaveable(stateSaver = TransactionDraft.Saver) { mutableStateOf(TransactionDraft(today)) }
  val amount = rememberTextFieldState()
  val note = rememberTextFieldState()
  var submitted by rememberSaveable { mutableStateOf(false) }
  var dialog by rememberSaveable { mutableStateOf<FormDialog?>(null) }
  val errors = if (submitted) draft.validate(amount.text, today) else DraftErrors()
  val transfer = draft.type == TransactionType.TRANSFER
  val categories = Category.entries.filter { it.type == draft.type }
  val focus = LocalFocusManager.current
  val shape = RoundedCornerShape(16.dp)
  val dismiss = { dialog = null }
  fun walletName(id: WalletId?) = wallets.find { it.id == id }?.name
  fun openDialog(next: FormDialog) {
    focus.clearFocus()
    dialog = next
  }

  ScreenColumn(modifier) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
      IconButton(onClick = onBack) { MoneyIcon(Glyph.ARROW_LEFT, description = "Quay lại") }
      ScreenHeading("Thêm giao dịch")
    }

    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
      TransactionType.entries.forEachIndexed { index, type ->
        SegmentedButton(
          shape = SegmentedButtonDefaults.itemShape(index, TransactionType.entries.size),
          onClick = { draft = draft.changeType(type) },
          selected = draft.type == type,
          modifier = Modifier.fillMaxHeight(),
          icon = {},
          label = { Text(type.label, textAlign = TextAlign.Center) },
        )
      }
    }

    OutlinedTextField(
      state = amount,
      modifier = Modifier.fillMaxWidth(),
      label = { Text("Số tiền") },
      placeholder = { Text("0") },
      suffix = { Text("₫") },
      textStyle = MaterialTheme.typography.titleLarge,
      lineLimits = TextFieldLineLimits.SingleLine,
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
      inputTransformation = AmountInput,
      outputTransformation = VndGrouping,
      shape = shape,
      isError = errors.amount,
      supportingText = if (errors.amount) ({ Text("Nhập số tiền lớn hơn 0 ₫.") }) else null,
    )
    SelectionField(
      label = if (transfer) "Tài khoản nguồn" else "Tài khoản",
      value = walletName(draft.account),
      placeholder = "Chọn tài khoản",
      onClick = { openDialog(FormDialog.ACCOUNT) },
      error = if (errors.account) "Chọn tài khoản." else null,
    )
    if (transfer) {
      SelectionField(
        label = "Tài khoản đích",
        value = walletName(draft.destination),
        placeholder = "Chọn tài khoản nhận",
        onClick = { openDialog(FormDialog.DESTINATION) },
        error = if (errors.destination) "Chọn tài khoản khác tài khoản nguồn." else null,
      )
    } else {
      SelectionField(
        label = "Danh mục",
        value = draft.category?.label,
        placeholder = "Chọn danh mục",
        onClick = { openDialog(FormDialog.CATEGORY) },
        error = if (errors.category) "Chọn danh mục." else null,
      )
    }
    SelectionField(
      label = "Ngày giao dịch",
      value = draft.date.asDateLabel(),
      placeholder = "Chọn ngày",
      icon = Glyph.CALENDAR,
      onClick = { openDialog(FormDialog.DATE) },
      error = if (errors.date) "Chọn ngày không muộn hơn hôm nay." else null,
    )
    OutlinedTextField(
      state = note,
      inputTransformation = InputTransformation.maxLengthTrim(250),
      modifier = Modifier.fillMaxWidth(),
      label = { Text("Ghi chú (không bắt buộc)") },
      lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 2, maxHeightInLines = 4),
      shape = shape,
    )
    Button(
      onClick = {
        focus.clearFocus()
        submitted = true
        if (!draft.validate(amount.text, today).any) dialog = FormDialog.NOTICE
      },
      modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
      shape = shape,
    ) {
      Text("Lưu giao dịch", style = MaterialTheme.typography.titleMedium)
    }
  }

  when (dialog) {
    FormDialog.ACCOUNT -> ChoiceDialog(
      title = if (transfer) "Tài khoản nguồn" else "Tài khoản",
      choices = wallets.map { it.id },
      selected = draft.account,
      label = { walletName(it).orEmpty() },
      onSelect = {
        draft = draft.changeAccount(it)
        dismiss()
      },
      onDismiss = dismiss,
    )
    FormDialog.DESTINATION -> ChoiceDialog(
      title = "Tài khoản đích",
      choices = wallets.map { it.id }.filterNot { it == draft.account },
      selected = draft.destination,
      label = { walletName(it).orEmpty() },
      onSelect = {
        draft = draft.copy(destination = it)
        dismiss()
      },
      onDismiss = dismiss,
    )
    FormDialog.CATEGORY -> ChoiceDialog(
      title = "Danh mục",
      choices = categories,
      selected = draft.category,
      label = Category::label,
      onSelect = {
        draft = draft.copy(category = it)
        dismiss()
      },
      onDismiss = dismiss,
    )
    FormDialog.DATE -> TransactionDateDialog(
      selectedDate = draft.date,
      today = today,
      onSelect = {
        draft = draft.copy(date = it)
        dismiss()
      },
      onDismiss = dismiss,
    )
    FormDialog.NOTICE -> AlertDialog(
      onDismissRequest = dismiss,
      title = { Text("Giao dịch chưa được lưu") },
      text = { Text("Tính năng lưu giao dịch sẽ được triển khai trong giai đoạn 3.") },
      confirmButton = { TextButton(onClick = dismiss) { Text("Đã hiểu") } },
    )
    null -> Unit
  }
}
