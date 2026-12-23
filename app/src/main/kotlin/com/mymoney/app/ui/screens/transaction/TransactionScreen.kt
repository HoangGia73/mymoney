package com.mymoney.app.ui.screens.transaction

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mymoney.app.domain.finance.FinancialResult
import com.mymoney.app.domain.model.CategoryType
import com.mymoney.app.domain.model.FinanceZone
import com.mymoney.app.domain.model.LedgerDirection
import com.mymoney.app.domain.transaction.HistoryPeriod
import com.mymoney.app.domain.transaction.TransactionAccount
import com.mymoney.app.domain.transaction.TransactionCategory
import com.mymoney.app.domain.transaction.TransactionDraft
import com.mymoney.app.domain.transaction.TransactionEditorData
import com.mymoney.app.domain.transaction.TransactionFilter
import com.mymoney.app.domain.transaction.TransactionItem
import com.mymoney.app.model.TransactionType
import com.mymoney.app.model.asDateLabel
import com.mymoney.app.model.asVnd
import com.mymoney.app.ui.transaction.HistoryDay
import com.mymoney.app.ui.components.ChoiceDialog
import com.mymoney.app.ui.components.EmptyContent
import com.mymoney.app.ui.components.Glyph
import com.mymoney.app.ui.components.IconBadge
import com.mymoney.app.ui.components.MoneyAmount
import com.mymoney.app.ui.components.MoneyCard
import com.mymoney.app.ui.components.MoneyIconButton
import com.mymoney.app.ui.components.ScreenColumn
import com.mymoney.app.ui.components.ScreenHeading
import com.mymoney.app.ui.theme.Space
import com.mymoney.app.ui.privacy.LocalBalancesVisible
import com.mymoney.app.ui.privacy.privateVnd
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.text.NumberFormat
import java.util.Locale

private enum class EditorDialog { ACCOUNT, DESTINATION, CATEGORY, DATE }
private enum class HistoryDialog { ACCOUNT, CATEGORY, START, END }
private val PostingTime = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss")
private val OccurrenceTime = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
private val TimeFormat = DateTimeFormatter.ofPattern("HH:mm")

@Composable
internal fun TransactionEditorScreen(
  data: FinancialResult<TransactionEditorData>?,
  today: LocalDate,
  initial: TransactionItem?,
  saving: Boolean,
  error: String?,
  onBack: () -> Unit,
  onSave: (TransactionDraft) -> Unit,
  modifier: Modifier = Modifier,
) {
  val initialLocal = initial?.occurredAt?.atZone(FinanceZone)
  var typeName by rememberSaveable(initial?.id) { mutableStateOf(initial?.type?.name ?: TransactionType.EXPENSE.name) }
  var amountText by rememberSaveable(initial?.id) { mutableStateOf(initial?.amount?.toString().orEmpty()) }
  var accountId by rememberSaveable(initial?.id) { mutableStateOf(initial?.accountId) }
  var destinationId by rememberSaveable(initial?.id) { mutableStateOf(initial?.destinationId) }
  var categoryId by rememberSaveable(initial?.id) { mutableStateOf(initial?.categoryId) }
  var dateText by rememberSaveable(initial?.id) { mutableStateOf((initialLocal?.toLocalDate() ?: today).toString()) }
  var timeText by rememberSaveable(initial?.id) {
    mutableStateOf((initialLocal?.toLocalTime() ?: LocalTime.now(FinanceZone)).withSecond(0).withNano(0).format(TimeFormat))
  }
  var note by rememberSaveable(initial?.id) { mutableStateOf(initial?.note.orEmpty()) }
  var dialog by rememberSaveable { mutableStateOf<EditorDialog?>(null) }
  if (data == null) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
    return
  }
  if (data is FinancialResult.Failure) {
    ScreenColumn(modifier) { ErrorCard("Không thể tải biểu mẫu", data.error.messageVi, onBack) }
    return
  }
  data as FinancialResult.Success
  val source = data.value
  val type = TransactionType.valueOf(typeName)
  val account = source.accounts.find { it.id == accountId }
  val destination = source.accounts.find { it.id == destinationId }
  val transfer = type == TransactionType.TRANSFER
  val categoryType = if (type == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
  val categories = remember(source.categories, categoryType) { source.categories.filter { it.type == categoryType } }
  val category = categories.find { it.id == categoryId }
  val integerFormat = remember { NumberFormat.getIntegerInstance(Locale.forLanguageTag("vi-VN")) }
  val amount = amountText.toLongOrNull()
  val date = remember(dateText) { runCatching { LocalDate.parse(dateText) }.getOrNull() }
  val time = remember(timeText) { runCatching { LocalTime.parse(timeText, TimeFormat) }.getOrNull() }
  val occurredAt = if (date != null && time != null) date.atTime(time).atZone(FinanceZone).toInstant() else null
  val projected = if (amount != null && account != null)
    com.mymoney.app.domain.transaction.projectedBalance(account.balance, account.id, initial, type, account.id, destinationId, amount) else null
  val destinationAfter = if (transfer && amount != null && amount > 0L && destination != null)
    com.mymoney.app.domain.transaction.projectedBalance(destination.balance, destination.id, initial, type, accountId.orEmpty(), destination.id, amount) else null
  val dateValid = occurredAt != null && occurredAt <= Instant.now() &&
    account?.let { occurredAt >= it.openingAt } != false && destination?.let { occurredAt >= it.openingAt } != false
  val valid = amount != null && amount > 0L && projected != null && account != null &&
    (if (transfer) destination != null && destination.id != account.id && destinationAfter != null else category != null) && dateValid

  Column(modifier) {
    ScreenColumn(Modifier.weight(1f)) {
      Header(if (initial == null) "Thêm giao dịch" else "Chỉnh sửa giao dịch", "Dữ liệu thật · Lưu trong thiết bị", onBack)
      if (initial == null) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
          listOf(TransactionType.EXPENSE, TransactionType.INCOME, TransactionType.TRANSFER).forEach { choice ->
            FilterChip(
              selected = type == choice,
              onClick = { typeName = choice.name; categoryId = null; destinationId = null },
              label = { Text(choice.label) },
              modifier = Modifier.weight(1f),
            )
          }
        }
      } else Text("Loại giao dịch: ${type.label}", style = MaterialTheme.typography.titleMedium)
      OutlinedTextField(
        value = amount?.let { integerFormat.format(it) } ?: amountText,
        onValueChange = { value -> val digits = value.filter(Char::isDigit); if (digits.length <= 19) amountText = digits },
        label = { Text("Số tiền (VND)") },
        supportingText = { Text(if (amount != null && amount > 0L) amount.asVnd() else "Chỉ nhập số nguyên dương") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
      if (transfer && source.accounts.size < 2) {
        EmptyContent(Glyph.WALLET, "Cần ít nhất hai tài khoản", "Tạo thêm hoặc khôi phục tài khoản trong Ví tiền để chuyển tiền.")
      }
      SelectionField(if (transfer) "Tài khoản nguồn" else "Tài khoản", account?.name ?: "Chọn tài khoản") { dialog = EditorDialog.ACCOUNT }
      if (transfer) {
        SelectionField("Tài khoản đích", destination?.name ?: "Chọn tài khoản") { dialog = EditorDialog.DESTINATION }
        TextButton(onClick = { val old = accountId; accountId = destinationId; destinationId = old }, enabled = account != null && destination != null) { Text("Hoán đổi tài khoản") }
        if (destinationId != null && destinationId == accountId) Text("Tài khoản nguồn và đích phải khác nhau.", color = MaterialTheme.colorScheme.error)
      } else SelectionField("Danh mục", category?.name ?: "Chọn danh mục") { dialog = EditorDialog.CATEGORY }
      if (account != null) {
        MoneyCard(Modifier.fillMaxWidth()) {
          BalanceLine(if (transfer) "Số dư nguồn" else "Số dư hiện tại", account.balance)
          BalanceLine(if (transfer) "Nguồn sau chuyển" else "Số dư dự kiến", projected)
          if (transfer && destination != null) {
            BalanceLine("Số dư đích", destination.balance)
            BalanceLine("Đích sau chuyển", destinationAfter)
            BalanceLine("Tổng tài sản dự kiến", source.totalAssets)
          }
        }
      }
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
        SelectionField("Ngày", date?.asDateLabel() ?: "Không hợp lệ", Modifier.weight(1f)) { dialog = EditorDialog.DATE }
        OutlinedTextField(
          value = timeText,
          onValueChange = { if (it.length <= 5) timeText = it },
          label = { Text("Giờ (HH:mm)") },
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
      }
      if (!dateValid) Text("Thời điểm phải từ ngày mở sổ đến hiện tại.", color = MaterialTheme.colorScheme.error)
      OutlinedTextField(
        value = note,
        onValueChange = { if (it.length <= 250) note = it },
        label = { Text("Ghi chú (không bắt buộc)") },
        minLines = 2,
        modifier = Modifier.fillMaxWidth(),
      )
      if (error != null) Text(error, color = MaterialTheme.colorScheme.error)
    }
    Button(
      enabled = valid && !saving,
      onClick = { onSave(TransactionDraft(type, checkNotNull(amount), checkNotNull(accountId), if (transfer) null else checkNotNull(categoryId), checkNotNull(occurredAt), note.trim().ifEmpty { null }, if (transfer) checkNotNull(destinationId) else null)) },
      modifier = Modifier.fillMaxWidth().padding(horizontal = Space.page, vertical = Space.xs).heightIn(min = 52.dp),
    ) { Text(if (saving) "Đang lưu…" else "Lưu giao dịch") }
  }

  when (dialog) {
    EditorDialog.ACCOUNT -> ChoiceDialog("Tài khoản", source.accounts, account, { it.name }, { accountId = it.id; dialog = null }, { dialog = null })
    EditorDialog.DESTINATION -> ChoiceDialog("Tài khoản đích", source.accounts.filter { it.id != accountId }, destination, { it.name }, { destinationId = it.id; dialog = null }, { dialog = null })
    EditorDialog.CATEGORY -> ChoiceDialog("Danh mục", categories, category, { it.name }, { categoryId = it.id; dialog = null }, { dialog = null })
    EditorDialog.DATE -> TransactionDateDialog(date ?: today, today, { dateText = it.toString(); dialog = null }, { dialog = null })
    null -> Unit
  }
}

@Composable
internal fun TransactionHistoryScreen(
  state: FinancialResult<List<HistoryDay>>?,
  filter: TransactionFilter,
  editorData: FinancialResult<TransactionEditorData>?,
  today: LocalDate,
  onFilter: (TransactionFilter) -> Unit,
  onBack: () -> Unit,
  onOpen: (String) -> Unit,
  onAdjust: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var dialog by rememberSaveable { mutableStateOf<HistoryDialog?>(null) }
  // Register the list state even while Room is loading the restored filter.
  val listState = rememberLazyListState()
  val data = (editorData as? FinancialResult.Success)?.value
  val account = data?.accounts?.find { it.id == filter.accountId }
  val category = data?.categories?.find { it.id == filter.categoryId }
  Column(modifier) {
    Column(Modifier.fillMaxWidth().padding(horizontal = Space.page, vertical = Space.sm), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
      Header("Lịch sử giao dịch", "Tối đa 250 kết quả mới nhất", onBack)
      OutlinedTextField(filter.search, { onFilter(filter.copy(search = it)) }, label = { Text("Tìm ghi chú, tài khoản, danh mục") }, singleLine = true, modifier = Modifier.fillMaxWidth())
      Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
        listOf(null, TransactionType.INCOME, TransactionType.EXPENSE, TransactionType.TRANSFER).forEach { type ->
          FilterChip(selected = filter.type == type, onClick = { onFilter(filter.copy(type = type, categoryId = null)) }, label = { Text(type?.label ?: "Tất cả") })
        }
      }
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
        SelectionField("Tài khoản", account?.name ?: "Tất cả", Modifier.weight(1f)) { dialog = HistoryDialog.ACCOUNT }
        SelectionField("Danh mục", category?.name ?: "Tất cả", Modifier.weight(1f)) { dialog = HistoryDialog.CATEGORY }
      }
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
        HistoryPeriod.entries.forEach { period ->
          FilterChip(selected = filter.period == period, onClick = { onFilter(filter.copy(period = period)) }, label = { Text(period.label()) })
        }
      }
      if (filter.period == HistoryPeriod.CUSTOM) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
          SelectionField("Từ", filter.customStart?.asDateLabel() ?: "Chọn", Modifier.weight(1f)) { dialog = HistoryDialog.START }
          SelectionField("Đến", filter.customEnd?.asDateLabel() ?: "Chọn", Modifier.weight(1f)) { dialog = HistoryDialog.END }
        }
      }
      TextButton(onClick = onAdjust, modifier = Modifier.align(Alignment.End)) { Text("Đối soát số dư") }
    }
    when (state) {
      null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
      is FinancialResult.Failure -> Box(Modifier.padding(Space.page)) { ErrorCard("Không thể tải lịch sử", state.error.messageVi) }
      is FinancialResult.Success -> if (state.value.isEmpty()) Box(Modifier.padding(Space.page)) {
        MoneyCard { EmptyContent(Glyph.RECEIPT, "Chưa có giao dịch", "Thử thay đổi bộ lọc hoặc thêm giao dịch mới.") }
      } else HistoryList(state.value, listState, onOpen)
    }
  }
  when (dialog) {
    HistoryDialog.ACCOUNT -> ChoiceDialog(
      "Tài khoản", listOf<TransactionAccount?>(null) + data?.accounts.orEmpty(), account, { it?.name ?: "Tất cả" },
      { onFilter(filter.copy(accountId = it?.id)); dialog = null }, { dialog = null },
    )
    HistoryDialog.CATEGORY -> {
      val categories = listOf<TransactionCategory?>(null) + data?.categories.orEmpty().filter {
        filter.type == null || (filter.type == TransactionType.INCOME && it.type == CategoryType.INCOME) ||
          (filter.type == TransactionType.EXPENSE && it.type == CategoryType.EXPENSE)
      }
      ChoiceDialog("Danh mục", categories, category, { it?.name ?: "Tất cả" },
        { onFilter(filter.copy(categoryId = it?.id)); dialog = null }, { dialog = null })
    }
    HistoryDialog.START -> TransactionDateDialog(filter.customStart ?: today, today, { onFilter(filter.copy(customStart = it)); dialog = null }, { dialog = null })
    HistoryDialog.END -> TransactionDateDialog(filter.customEnd ?: today, today, { onFilter(filter.copy(customEnd = it)); dialog = null }, { dialog = null })
    null -> Unit
  }
}

@Composable
private fun HistoryList(grouped: List<HistoryDay>, state: LazyListState, onOpen: (String) -> Unit) {
  LazyColumn(Modifier.fillMaxSize(), state = state, contentPadding = androidx.compose.foundation.layout.PaddingValues(Space.page), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
    grouped.forEach { (date, dayItems) ->
      item(key = "date-$date", contentType = "date") { Text(date.asDateLabel(), style = MaterialTheme.typography.titleMedium) }
      items(dayItems, key = TransactionItem::id, contentType = { "posting" }) { item -> TransactionRow(item) { onOpen(item.id) } }
    }
  }
}

@Composable
private fun TransactionRow(item: TransactionItem, onClick: () -> Unit) {
  val balancesVisible = LocalBalancesVisible.current
  val positive = item.type == TransactionType.INCOME || (item.type == TransactionType.ADJUSTMENT && item.direction == LedgerDirection.IN)
  val tint = when (item.type) {
    TransactionType.INCOME -> MaterialTheme.colorScheme.primary
    TransactionType.EXPENSE -> MaterialTheme.colorScheme.error
    else -> MaterialTheme.colorScheme.onSurfaceVariant
  }
  MoneyCard(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
      IconBadge(if (item.type == TransactionType.ADJUSTMENT) Glyph.CHECK else if (item.type == TransactionType.TRANSFER) Glyph.ARROW_LEFT else Glyph.RECEIPT, tint)
      Column(Modifier.weight(1f)) {
        Text(item.note ?: item.categoryName ?: item.type.label, style = MaterialTheme.typography.titleMedium)
        Text(if (item.type == TransactionType.TRANSFER) "${item.accountName} → ${item.destinationName}" else "${item.accountName} · ${item.categoryName ?: item.type.label}", color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
      Column(horizontalAlignment = Alignment.End) {
        MoneyAmount(if (balancesVisible) (if (positive) "+" else if (item.type == TransactionType.TRANSFER) "" else "−") + item.amount.asVnd() else "••••••••", MaterialTheme.typography.titleSmall, color = tint)
        Text(item.occurredAt.atZone(FinanceZone).format(TimeFormat), style = MaterialTheme.typography.bodySmall)
      }
    }
  }
}

@Composable
internal fun TransactionDetailScreen(
  state: FinancialResult<TransactionItem?>?,
  deleting: Boolean,
  error: String?,
  onBack: () -> Unit,
  onEdit: (TransactionItem) -> Unit,
  onDelete: (TransactionItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  val balancesVisible = LocalBalancesVisible.current
  ScreenColumn(modifier) {
    Header("Chi tiết giao dịch", null, onBack)
    when (state) {
      null -> CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
      is FinancialResult.Failure -> ErrorCard("Không thể tải giao dịch", state.error.messageVi)
      is FinancialResult.Success -> state.value?.let { item ->
        MoneyCard(Modifier.fillMaxWidth()) {
          DetailLine("Loại", item.type.label)
          DetailLine("Số tiền", item.amount.privateVnd(balancesVisible))
          DetailLine(if (item.type == TransactionType.TRANSFER) "Tài khoản nguồn" else "Tài khoản", item.accountName)
          if (item.type == TransactionType.TRANSFER) {
            DetailLine("Tài khoản đích", item.destinationName ?: "Không rõ")
            DetailLine("Tổng tiền trừ từ nguồn", item.amount.privateVnd(balancesVisible))
          } else DetailLine("Danh mục", item.categoryName ?: "Không áp dụng")
          DetailLine("Thời điểm", item.occurredAt.atZone(FinanceZone).format(OccurrenceTime))
          DetailLine("Ghi chú", item.note ?: "—")
          DetailLine("Nguồn", if (item.source == com.mymoney.app.domain.model.TransactionSource.BANK_NOTIFICATION) "Thông báo ngân hàng" else "Nhập tay")
          DetailLine("Tạo lúc", item.createdAt.atZone(FinanceZone).format(PostingTime))
          if (item.updatedAt != item.createdAt) DetailLine("Cập nhật", item.updatedAt.atZone(FinanceZone).format(PostingTime))
        }
        if (item.editable) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
          Button(onClick = { onEdit(item) }, enabled = !deleting, modifier = Modifier.weight(1f)) { Text("Chỉnh sửa") }
          TextButton(onClick = { onDelete(item) }, enabled = !deleting, modifier = Modifier.weight(1f)) { Text("Xóa") }
        }
        if (error != null) Text(error, color = MaterialTheme.colorScheme.error)
      } ?: EmptyContent(Glyph.RECEIPT, "Giao dịch không còn tồn tại", "Giao dịch có thể đã được xóa.")
    }
  }
}

@Composable
internal fun BalanceAdjustmentScreen(
  data: FinancialResult<TransactionEditorData>?,
  saving: Boolean,
  error: String?,
  onBack: () -> Unit,
  onSave: (String, Long, String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val value = (data as? FinancialResult.Success)?.value
  var accountId by rememberSaveable { mutableStateOf<String?>(null) }
  var amount by rememberSaveable { mutableStateOf("") }
  var reason by rememberSaveable { mutableStateOf("") }
  var choose by rememberSaveable { mutableStateOf(false) }
  val account = value?.accounts?.find { it.id == accountId }
  val actual = amount.toLongOrNull()
  ScreenColumn(modifier) {
    Header("Đối soát số dư", "Ghi nhận điều chỉnh riêng, không tính vào thu chi", onBack)
    if (data == null) CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
    else if (data is FinancialResult.Failure) ErrorCard("Không thể tải tài khoản", data.error.messageVi)
    else {
      SelectionField("Tài khoản", account?.name ?: "Chọn tài khoản") { choose = true }
      OutlinedTextField(amount, { if (it.length <= 18 && it.all(Char::isDigit)) amount = it }, label = { Text("Số dư thực tế") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
      if (account != null) {
        BalanceLine("Số dư trong ứng dụng", account.balance)
        val delta = actual?.let { runCatching { Math.subtractExact(it, account.balance) }.getOrNull() }
        DetailLine("Chênh lệch", delta?.asVnd() ?: "—")
      }
      OutlinedTextField(reason, { if (it.length <= 250) reason = it }, label = { Text("Lý do bắt buộc") }, minLines = 2, modifier = Modifier.fillMaxWidth())
      if (error != null) Text(error, color = MaterialTheme.colorScheme.error)
      Button(enabled = account != null && actual != null && actual >= 0L && reason.isNotBlank() && !saving, onClick = { onSave(checkNotNull(accountId), checkNotNull(actual), reason) }, modifier = Modifier.fillMaxWidth()) { Text(if (saving) "Đang lưu…" else "Ghi nhận điều chỉnh") }
    }
  }
  if (choose && value != null) ChoiceDialog("Tài khoản", value.accounts, account, { it.name }, { accountId = it.id; choose = false }, { choose = false })
}

@Composable
internal fun DeleteTransactionDialog(item: TransactionItem, onConfirm: () -> Unit, onDismiss: () -> Unit) {
  val balancesVisible = LocalBalancesVisible.current
  val effect = when (item.type) {
    TransactionType.TRANSFER -> "Nguồn sẽ tăng, đích sẽ giảm"
    TransactionType.EXPENSE -> "Số dư sẽ tăng"
    else -> "Số dư sẽ giảm"
  }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Xóa giao dịch?") },
    text = { Text("${item.amount.privateVnd(balancesVisible)} · ${item.accountName}${item.destinationName?.let { " → $it" } ?: ""}. $effect tương ứng và toàn bộ lịch sử sẽ được kiểm tra lại.") },
    confirmButton = { TextButton(onClick = onConfirm) { Text("Xóa") } },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Hủy") } },
  )
}

@Composable
private fun Header(title: String, subtitle: String?, onBack: () -> Unit) {
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
    MoneyIconButton(Glyph.ARROW_LEFT, "Quay lại", onBack)
    ScreenHeading(title, subtitle)
  }
}

@Composable
private fun SelectionField(label: String, value: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
  MoneyCard(modifier.fillMaxWidth().clickable(onClick = onClick)) {
    Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
    Text(value, style = MaterialTheme.typography.titleMedium)
  }
}

@Composable
private fun BalanceLine(label: String, value: Long?) = DetailLine(label, value?.asVnd() ?: "—")

@Composable
private fun DetailLine(label: String, value: String) {
  Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
    Text(label, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(value, Modifier.weight(1.4f), textAlign = TextAlign.End)
  }
}

@Composable
private fun ErrorCard(title: String, message: String, onBack: (() -> Unit)? = null) {
  MoneyCard(Modifier.fillMaxWidth()) {
    EmptyContent(Glyph.RECEIPT, title, message)
    if (onBack != null) TextButton(onClick = onBack, modifier = Modifier.align(Alignment.End)) { Text("Quay lại") }
  }
}

private fun HistoryPeriod.label() = when (this) {
  HistoryPeriod.ALL -> "Tất cả"
  HistoryPeriod.CURRENT_CYCLE -> "Kỳ này"
  HistoryPeriod.PREVIOUS_CYCLE -> "Kỳ trước"
  HistoryPeriod.CUSTOM -> "Tùy chọn"
}
