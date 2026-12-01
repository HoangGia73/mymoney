package com.mymoney.app.ui.screens.transaction

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.insert
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mymoney.app.model.Category
import com.mymoney.app.model.TransactionType
import com.mymoney.app.model.Wallet
import com.mymoney.app.model.WalletId
import com.mymoney.app.model.asDateLabel
import com.mymoney.app.ui.components.ChoiceDialog
import com.mymoney.app.ui.components.Glyph
import com.mymoney.app.ui.components.MoneyCard
import com.mymoney.app.ui.components.MoneyIconButton
import com.mymoney.app.ui.components.ScreenColumn
import com.mymoney.app.ui.components.ScreenHeading
import com.mymoney.app.ui.components.SelectionField
import com.mymoney.app.ui.theme.MoneyShape
import com.mymoney.app.ui.theme.Space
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
  val dismiss = { dialog = null }
  fun walletName(id: WalletId?) = wallets.find { it.id == id }?.name
  fun openDialog(next: FormDialog) {
    focus.clearFocus()
    dialog = next
  }

  Column(modifier) {
    ScreenColumn(Modifier.weight(1f)) {
      Row(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalAlignment = Alignment.CenterVertically) {
        MoneyIconButton(Glyph.ARROW_LEFT, "Quay lại", onBack)
        ScreenHeading("Thêm giao dịch")
      }
      TransactionTypePicker(draft.type) { draft = draft.changeType(it) }
      AmountEntry(amount, errors.amount)
      Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        SelectionField(
          label = if (transfer) "Tài khoản nguồn" else "Tài khoản",
          value = walletName(draft.account),
          placeholder = "Chọn tài khoản",
          onClick = { openDialog(FormDialog.ACCOUNT) },
          leadingIcon = Glyph.WALLET,
          error = if (errors.account) "Chọn tài khoản." else null,
        )
        if (transfer) {
          SelectionField(
            label = "Tài khoản đích",
            value = walletName(draft.destination),
            placeholder = "Chọn tài khoản nhận",
            onClick = { openDialog(FormDialog.DESTINATION) },
            leadingIcon = Glyph.DOWN_LEFT,
            error = if (errors.destination) "Chọn tài khoản khác tài khoản nguồn." else null,
          )
        } else {
          SelectionField(
            label = "Danh mục",
            value = draft.category?.label,
            placeholder = "Chọn danh mục",
            onClick = { openDialog(FormDialog.CATEGORY) },
            leadingIcon = Glyph.RECEIPT,
            error = if (errors.category) "Chọn danh mục." else null,
          )
        }
        SelectionField(
          label = "Ngày giao dịch",
          value = draft.date.asDateLabel(),
          placeholder = "Chọn ngày",
          leadingIcon = Glyph.CALENDAR,
          onClick = { openDialog(FormDialog.DATE) },
          error = if (errors.date) "Chọn ngày không muộn hơn hôm nay." else null,
        )
        NoteEntry(note)
      }
    }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
      Button(
        onClick = {
          focus.clearFocus()
          submitted = true
          if (!draft.validate(amount.text, today).any) dialog = FormDialog.NOTICE
        },
        modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth()
          .padding(horizontal = Space.page, vertical = Space.xs)
          .heightIn(min = 52.dp),
        shape = MoneyShape.field,
      ) {
        Text("Lưu giao dịch", style = MaterialTheme.typography.titleMedium)
      }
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

@Composable
private fun TransactionTypePicker(selected: TransactionType, onSelect: (TransactionType) -> Unit) {
  val colors = MaterialTheme.colorScheme
  Row(
    Modifier.fillMaxWidth().height(IntrinsicSize.Min).clip(MoneyShape.field)
      .background(colors.surface).selectableGroup().padding(Space.xxs),
    horizontalArrangement = Arrangement.spacedBy(Space.xxs),
  ) {
    TransactionType.entries.forEach { type ->
      val active = type == selected
      Box(
        Modifier.weight(1f).fillMaxHeight().heightIn(min = Space.touch)
          .clip(MoneyShape.field)
          .background(if (active) colors.primaryContainer else colors.surface)
          .selectable(active, role = Role.Tab, onClick = { onSelect(type) })
          .padding(horizontal = Space.xxs, vertical = Space.xs),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          type.label,
          style = MaterialTheme.typography.labelMedium,
          color = if (active) colors.onPrimaryContainer else colors.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )
      }
    }
  }
}

@Composable
private fun AmountEntry(amount: TextFieldState, invalid: Boolean) {
  val colors = MaterialTheme.colorScheme
  val message = "Nhập số tiền lớn hơn 0 ₫."
  MoneyCard(Modifier.fillMaxWidth(), color = colors.surfaceVariant) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
      Text("Số tiền", Modifier.weight(1f), color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
      Text("VND", color = colors.primary, style = MaterialTheme.typography.labelMedium)
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
      val measurer = rememberTextMeasurer()
      val base = MaterialTheme.typography.displaySmall.copy(fontSize = 40.sp, lineHeight = 50.sp)
      val rendered = amount.text.toString().ifEmpty { "0" }.reversed().chunked(3).joinToString(".").reversed()
      val naturalWidth = measurer.measure(AnnotatedString(rendered), style = base, maxLines = 1).size.width
      val availableWidth = with(LocalDensity.current) { maxWidth.toPx() }
      val scale = (availableWidth / naturalWidth.coerceAtLeast(1)).coerceIn(0.4f, 1f)
      val style = base.copy(
        fontSize = base.fontSize * scale,
        lineHeight = base.lineHeight * scale,
        textAlign = TextAlign.Center,
        color = if (invalid) colors.error else colors.onSurface,
      )
      BasicTextField(
        state = amount,
        modifier = Modifier.fillMaxWidth().semantics {
          contentDescription = "Số tiền (VND)"
          if (invalid) error(message)
        },
        textStyle = style,
        cursorBrush = SolidColor(colors.primary),
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        inputTransformation = AmountInput,
        outputTransformation = VndGrouping,
        decorator = { inner ->
          Box(Modifier.fillMaxWidth().heightIn(min = 56.dp), contentAlignment = Alignment.Center) {
            if (amount.text.isEmpty()) Text("0", style = style, color = colors.onSurfaceVariant)
            inner()
          }
        },
      )
    }
    if (invalid) Text(message, color = colors.error, style = MaterialTheme.typography.bodySmall)
  }
}

@Composable
private fun NoteEntry(note: TextFieldState) {
  val colors = MaterialTheme.colorScheme
  MoneyCard(Modifier.fillMaxWidth()) {
    Text("Ghi chú (không bắt buộc)", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
    BasicTextField(
      state = note,
      modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Ghi chú (không bắt buộc)" },
      inputTransformation = InputTransformation.maxLengthTrim(250),
      textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.onSurface),
      cursorBrush = SolidColor(colors.primary),
      lineLimits = TextFieldLineLimits.MultiLine(maxHeightInLines = 4),
      decorator = { inner ->
        Box(Modifier.fillMaxWidth().heightIn(min = Space.touch)) {
          if (note.text.isEmpty()) {
            Text("Nhập ghi chú", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
          }
          inner()
        }
      },
    )
  }
}
