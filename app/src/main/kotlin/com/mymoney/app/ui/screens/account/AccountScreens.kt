package com.mymoney.app.ui.screens.account

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.key
import com.mymoney.app.domain.account.AccountHistoryItem
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.mymoney.app.ui.theme.moneyColors
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mymoney.app.data.local.seed.DatabaseSeed
import com.mymoney.app.domain.account.AccountDetail
import com.mymoney.app.domain.account.AccountDraft
import com.mymoney.app.domain.account.AccountResult
import com.mymoney.app.domain.account.BankLink
import com.mymoney.app.domain.account.BankLinkChange
import com.mymoney.app.ui.account.AccountEditorViewModel
import com.mymoney.app.domain.account.ManagedAccount
import com.mymoney.app.domain.model.AccountType
import com.mymoney.app.domain.model.FinanceZone
import com.mymoney.app.domain.model.LedgerDirection
import com.mymoney.app.model.TransactionType
import com.mymoney.app.model.asDateLabel
import com.mymoney.app.model.asVnd
import com.mymoney.app.ui.components.ChoiceDialog
import com.mymoney.app.ui.components.EmptyContent
import com.mymoney.app.ui.components.Glyph
import com.mymoney.app.ui.components.IconBadge
import com.mymoney.app.ui.components.MoneyAmount
import com.mymoney.app.ui.components.MoneyCard
import com.mymoney.app.ui.components.MoneyIconButton
import com.mymoney.app.ui.components.ScreenColumn
import com.mymoney.app.ui.components.ScreenHeading
import com.mymoney.app.ui.components.SelectionField
import com.mymoney.app.ui.screens.transaction.TransactionDateDialog
import com.mymoney.app.ui.screens.wallet.glyph
import com.mymoney.app.ui.screens.wallet.labelVi
import com.mymoney.app.ui.theme.MoneyShape
import com.mymoney.app.ui.theme.Space
import com.mymoney.app.ui.privacy.LocalBalancesVisible
import com.mymoney.app.ui.privacy.privateVnd
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private data class SetupAccount(val key: String, val name: String, val glyph: Glyph)

private val SetupAccounts = listOf(
  SetupAccount("salary", "Techcombank", Glyph.BANK),
  SetupAccount("savings", "Techcombank tích lũy", Glyph.SAVINGS),
  SetupAccount("spending", "Vietcombank", Glyph.WALLET),
  SetupAccount("cash", "Tiền mặt", Glyph.CASH),
)

private val AccountColors = listOf(0xFF631E2B, 0xFF442B56, 0xFF104437, 0xFF54391C, 0xFF1F4D78, 0xFF374151)
private val AccountIcons = listOf("bank", "savings", "wallet", "cash")

private fun iconGlyph(icon: String): Glyph = when (icon) {
  "savings" -> Glyph.SAVINGS
  "wallet" -> Glyph.WALLET
  "cash" -> Glyph.CASH
  else -> Glyph.BANK
}

@Composable
internal fun AccountSetupScreen(
  today: LocalDate,
  saving: Boolean,
  error: String?,
  onSave: (Map<String, Long>, LocalDate) -> Unit,
  modifier: Modifier = Modifier,
) {
  var amounts by rememberSaveable { mutableStateOf(List(SetupAccounts.size) { "" }) }
  var dateText by rememberSaveable { mutableStateOf(today.toString()) }
  var showDate by rememberSaveable { mutableStateOf(false) }
  var confirmZero by rememberSaveable { mutableStateOf(false) }
  val date = LocalDate.parse(dateText)
  val parsed = amounts.map { it.ifBlank { "0" }.toLongOrNull() }
  val total = try {
    parsed.fold(0L) { sum, value -> Math.addExact(sum, value ?: throw ArithmeticException()) }
  } catch (_: ArithmeticException) {
    null
  }
  ScreenColumn(modifier) {
    ScreenHeading("Thiết lập số dư ban đầu", "Nhập số dư thực tế. Khoản này không được tính là thu nhập.")
    SetupAccounts.forEachIndexed { index, account ->
      MoneyCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
          IconBadge(account.glyph, MaterialTheme.colorScheme.primary)
          Text(account.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        }
        MoneyInput(
          label = "Số dư ban đầu",
          digits = amounts[index],
          onDigits = { next -> amounts = amounts.toMutableList().also { it[index] = next }.toList() },
          error = if (amounts[index].isNotEmpty() && parsed[index] == null) "Giá trị vượt giới hạn Long." else null,
        )
      }
    }
    SelectionField(
      label = "Ngày bắt đầu quản lý",
      value = date.asDateLabel(),
      placeholder = "Chọn ngày",
      leadingIcon = Glyph.CALENDAR,
      onClick = { showDate = true },
    )
    MoneyCard(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceVariant) {
      Text("Tổng tài sản ban đầu", color = MaterialTheme.colorScheme.onSurfaceVariant)
      MoneyAmount(total?.asVnd() ?: "Vượt giới hạn", MaterialTheme.typography.headlineSmall, Modifier.fillMaxWidth())
    }
    if (error != null) Text(error, color = MaterialTheme.colorScheme.error)
    Button(
      onClick = {
        if (total == 0L) confirmZero = true else onSave(setupMap(parsed), date)
      },
      enabled = total != null && !saving,
      modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
      shape = MoneyShape.field,
    ) { Text(if (saving) "Đang lưu…" else "Hoàn tất thiết lập") }
  }
  if (showDate) TransactionDateDialog(date, today, { dateText = it.toString(); showDate = false }, { showDate = false })
  if (confirmZero) AlertDialog(
    onDismissRequest = { confirmZero = false },
    title = { Text("Xác nhận số dư bằng 0 ₫") },
    text = { Text("Bạn có thể bắt đầu với tất cả tài khoản bằng 0 ₫ và thêm giao dịch ở giai đoạn sau.") },
    confirmButton = { TextButton(onClick = { confirmZero = false; onSave(setupMap(parsed), date) }) { Text("Xác nhận") } },
    dismissButton = { TextButton(onClick = { confirmZero = false }) { Text("Xem lại") } },
  )
}

private fun setupMap(values: List<Long?>): Map<String, Long> =
  SetupAccounts.mapIndexed { index, account -> DatabaseSeed.accountId(account.key) to (values[index] ?: 0L) }.toMap()

@Composable
internal fun AccountEditorScreen(
  title: String,
  today: LocalDate,
  initial: ManagedAccount?,
  canEditFinancialFields: Boolean,
  saving: Boolean,
  error: String?,
  onBack: () -> Unit,
  onSave: (AccountDraft) -> Unit,
  editor: AccountEditorViewModel,
  modifier: Modifier = Modifier,
  bankLink: BankLink? = null,
) {
  var linkChange by remember(initial?.id, bankLink?.revision) { mutableStateOf<BankLinkChange?>(null) }
  var name by rememberSaveable(initial?.id) { mutableStateOf(initial?.name.orEmpty()) }
  var description by rememberSaveable(initial?.id) { mutableStateOf(initial?.description.orEmpty()) }
  var typeName by rememberSaveable(initial?.id) { mutableStateOf((initial?.type ?: AccountType.BANK).name) }
  var amount by rememberSaveable(initial?.id) { mutableStateOf(initial?.openingBalance?.toString().orEmpty()) }
  var dateText by rememberSaveable(initial?.id) {
    mutableStateOf(initial?.openingAt?.atZone(FinanceZone)?.toLocalDate()?.toString() ?: today.toString())
  }
  var icon by rememberSaveable(initial?.id) { mutableStateOf(initial?.icon ?: "bank") }
  var colorValue by rememberSaveable(initial?.id) { mutableStateOf(initial?.color ?: AccountColors.first().toInt()) }
  var dialog by rememberSaveable { mutableStateOf<String?>(null) }
  val type = AccountType.valueOf(typeName)
  val date = LocalDate.parse(dateText)
  val parsedAmount = amount.ifBlank { "0" }.toLongOrNull()
  val valid = name.isNotBlank() && parsedAmount != null && !date.isAfter(today)
  ScreenColumn(modifier) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
      MoneyIconButton(Glyph.ARROW_LEFT, "Quay lại", onBack)
      ScreenHeading(title, if (canEditFinancialFields) null else "Thông tin tài chính đã khóa vì tài khoản có lịch sử")
    }
    OutlinedTextField(name, { name = it.take(80) }, label = { Text("Tên tài khoản") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(description, { description = it.take(160) }, label = { Text("Mô tả (không bắt buộc)") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
    SelectionField("Loại tài khoản", type.labelVi(), "Chọn loại", { if (canEditFinancialFields) dialog = "type" }, leadingIcon = Glyph.BANK)
    if (type != AccountType.CASH) {
      BankLinkFields(initial?.id, bankLink, linkChange, editor, editing = true) { linkChange = it }
    }
    MoneyInput("Số dư ban đầu", amount, { if (canEditFinancialFields) amount = it }, if (amount.isNotEmpty() && parsedAmount == null) "Giá trị vượt giới hạn Long." else null, enabled = canEditFinancialFields)
    SelectionField("Ngày bắt đầu", date.asDateLabel(), "Chọn ngày", { if (canEditFinancialFields) dialog = "date" }, leadingIcon = Glyph.CALENDAR)
    Text("Biểu tượng", style = MaterialTheme.typography.titleMedium)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
      AccountIcons.forEach { choice ->
        val selected = icon == choice
        Box(
          Modifier.weight(1f).heightIn(min = 52.dp).background(
            if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
            RoundedCornerShape(16.dp),
          ).clickable { icon = choice },
          contentAlignment = Alignment.Center,
        ) { IconBadge(iconGlyph(choice), MaterialTheme.colorScheme.primary) }
      }
    }
    Text("Màu sắc", style = MaterialTheme.typography.titleMedium)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
      AccountColors.forEach { choice ->
        val intColor = choice.toInt()
        Box(
          Modifier.weight(1f).heightIn(min = 48.dp).background(Color(choice), RoundedCornerShape(14.dp)).clickable { colorValue = intColor },
          contentAlignment = Alignment.Center,
        ) { if (colorValue == intColor) Text("✓", color = Color.White) }
      }
    }
    if (error != null) Text(error, color = MaterialTheme.colorScheme.error)
    Button(
      onClick = {
        if (type == AccountType.CASH && bankLink != null) dialog = "removeForCash"
        else onSave(AccountDraft(name, description, type, parsedAmount ?: 0L, date, icon, colorValue,
          linkChange.takeIf { type != AccountType.CASH }))
      },
      enabled = valid && !saving,
      modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
      shape = MoneyShape.field,
    ) { Text(if (saving) "Đang lưu…" else "Lưu tài khoản") }
  }
  when (dialog) {
    "type" -> ChoiceDialog("Loại tài khoản", AccountType.entries, type, AccountType::labelVi, { typeName = it.name; dialog = null }, { dialog = null })
    "removeForCash" -> AlertDialog(onDismissRequest = { dialog = null },
      title = { Text("Gỡ liên kết khi đổi sang tiền mặt?") },
      text = { Text("Ví tiền mặt không tiếp nhận giao dịch ngân hàng.") },
      confirmButton = { TextButton({
        dialog = null
        onSave(AccountDraft(name, description, type, parsedAmount ?: 0L, date, icon, colorValue,
          BankLinkChange(bankLink?.revision, null)))
      }) { Text("Gỡ và lưu") } },
      dismissButton = { TextButton({ dialog = null }) { Text("Quay lại") } })
    "date" -> TransactionDateDialog(date, today, { dateText = it.toString(); dialog = null }, { dialog = null })
  }
}

@Composable
internal fun AccountDetailScreen(
  state: AccountResult<AccountDetail>?,
  busy: Boolean,
  actionError: String?,
  onBack: () -> Unit,
  onEdit: () -> Unit,
  onArchive: () -> Unit,
  onNext: (com.mymoney.app.domain.account.HistoryCursor) -> Unit,
  onPrevious: () -> Unit,
  editor: AccountEditorViewModel,
  changeLink: (BankLinkChange) -> Unit,
  modifier: Modifier = Modifier,
) {
  var confirmArchive by rememberSaveable { mutableStateOf(false) }
  val detail = (state as? AccountResult.Success)?.value
  Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    // A new cursor starts at the top. A refresh of the same page keeps its scroll position.
    key(detail?.account?.id, detail?.pageStart) {
      val scroll = rememberLazyListState()
      LazyColumn(
        Modifier.widthIn(max = 640.dp).fillMaxSize(),
        state = scroll,
        contentPadding = PaddingValues(horizontal = Space.page, vertical = Space.md),
        verticalArrangement = Arrangement.spacedBy(Space.page),
      ) {
        item("heading", "heading") {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
            MoneyIconButton(Glyph.ARROW_LEFT, "Quay lại", onBack)
            ScreenHeading("Chi tiết tài khoản")
          }
        }
        if (state is AccountResult.Failure) {
          item { MoneyCard(Modifier.fillMaxWidth()) { EmptyContent(Glyph.WALLET, "Không thể tải tài khoản", state.error.messageVi) } }
        } else if (detail == null) {
          item { Box(Modifier.fillMaxWidth().padding(Space.xl), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
        } else {
          item("summary", "summary") { AccountSummary(detail.account, detail.incomeInCycle, detail.expenseInCycle) }
          item("actions", "actions") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
              Button(onClick = onEdit, modifier = Modifier.weight(1f)) { Text("Chỉnh sửa") }
              TextButton(onClick = { confirmArchive = true }, enabled = !busy) { Text("Lưu trữ") }
            }
          }
          if (actionError != null) item { Text(actionError, color = MaterialTheme.colorScheme.error) }
          if (detail.account.type != AccountType.CASH) item("bankLink") {
            BankLinkFields(detail.account.id, detail.bankLink, null, editor, editing = false, onEdit = onEdit) {
              if (!busy && it != null) changeLink(it)
            }
          }
          item("history", "heading") { Text("Lịch sử giao dịch", style = MaterialTheme.typography.titleLarge) }
          if (detail.history.isEmpty()) {
            item { MoneyCard(Modifier.fillMaxWidth()) { EmptyContent(Glyph.RECEIPT, "Chưa có giao dịch", "Lịch sử của tài khoản sẽ xuất hiện tại đây.") } }
          }
          items(detail.history, key = { "posting-${it.id}" }, contentType = { "posting" }) { AccountHistoryRow(it) }
          if (detail.hasPrevious || detail.next != null) item("pages", "pages") {
            Row {
              if (detail.hasPrevious) TextButton(onClick = onPrevious) { Text("Trang trước") }
              detail.next?.let { cursor -> TextButton(onClick = { onNext(cursor) }) { Text("Trang sau") } }
            }
          }
        }
      }
    }
  }
  if (confirmArchive) AlertDialog(
    onDismissRequest = { confirmArchive = false },
    title = { Text("Lưu trữ tài khoản?") },
    text = { Text("Chỉ tài khoản có số dư hiện tại bằng 0 ₫ mới có thể lưu trữ. Lịch sử vẫn được giữ nguyên.") },
    confirmButton = { TextButton(onClick = { confirmArchive = false; onArchive() }) { Text("Lưu trữ") } },
    dismissButton = { TextButton(onClick = { confirmArchive = false }) { Text("Hủy") } },
  )
}

@Composable
private fun AccountHistoryRow(item: AccountHistoryItem) {
  val balancesVisible = LocalBalancesVisible.current
  MoneyCard(Modifier.fillMaxWidth()) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
      val tint = when {
        item.type == TransactionType.TRANSFER -> MaterialTheme.colorScheme.onSurfaceVariant
        item.direction == LedgerDirection.IN -> MaterialTheme.moneyColors.income
        else -> MaterialTheme.moneyColors.expense
      }
      IconBadge(if (item.direction == LedgerDirection.IN) Glyph.DOWN_LEFT else Glyph.UP_RIGHT, tint)
      Column(Modifier.weight(1f)) {
        Text(if (item.type == TransactionType.TRANSFER) {
          (if (item.direction == LedgerDirection.IN) "Chuyển đến từ " else "Chuyển đi đến ") + (item.counterpartyName ?: "tài khoản khác")
        } else item.note ?: item.type.label, style = MaterialTheme.typography.titleSmall)
        Text(item.occurredAt.atZone(FinanceZone).toLocalDate().asDateLabel(), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
      }
      MoneyAmount(if (balancesVisible) (if (item.direction == LedgerDirection.IN) "+" else "−") + item.amount.asVnd() else "••••••••", MaterialTheme.typography.titleSmall, color = tint)
    }
  }
}

@Composable
private fun AccountSummary(account: ManagedAccount, income: Long, expense: Long) {
  val balancesVisible = LocalBalancesVisible.current
  MoneyCard(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceVariant) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
      IconBadge(account.glyph(), MaterialTheme.colorScheme.primary)
      Column(Modifier.weight(1f)) {
        Text(account.name, style = MaterialTheme.typography.titleLarge)
        Text(account.type.labelVi(), color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
    }
    DetailLine("Số dư khả dụng", account.balance.privateVnd(balancesVisible))
    DetailLine("Số dư ban đầu", account.openingBalance.privateVnd(balancesVisible))
    DetailLine("Ngày bắt đầu", account.openingAt.atZone(FinanceZone).toLocalDate().asDateLabel())
    DetailLine("Thu nhập kỳ hiện tại", income.privateVnd(balancesVisible))
    DetailLine("Chi tiêu kỳ hiện tại", expense.privateVnd(balancesVisible))
  }
}

@Composable
private fun DetailLine(label: String, value: String) {
  Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
    Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
    Text(value, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.End)
  }
}

@Composable
internal fun AccountOrderScreen(
  accounts: List<ManagedAccount>,
  onBack: () -> Unit,
  onMove: (String, Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  ScreenColumn(modifier) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
      MoneyIconButton(Glyph.ARROW_LEFT, "Quay lại", onBack)
      ScreenHeading("Sắp xếp tài khoản", "Thứ tự được lưu trên thiết bị")
    }
    accounts.forEachIndexed { index, account ->
      MoneyCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
          IconBadge(account.glyph(), MaterialTheme.colorScheme.primary)
          Text(account.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
          TextButton(onClick = { onMove(account.id, -1) }, enabled = index > 0) { Text("Lên") }
          TextButton(onClick = { onMove(account.id, 1) }, enabled = index < accounts.lastIndex) { Text("Xuống") }
        }
      }
    }
  }
}

@Composable
internal fun ArchivedAccountsScreen(
  state: AccountResult<List<ManagedAccount>>?,
  onBack: () -> Unit,
  onRestore: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  ScreenColumn(modifier) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
      MoneyIconButton(Glyph.ARROW_LEFT, "Quay lại", onBack)
      ScreenHeading("Tài khoản đã lưu trữ")
    }
    when (state) {
      null -> CircularProgressIndicator()
      is AccountResult.Failure -> EmptyContent(Glyph.WALLET, "Không thể tải dữ liệu", state.error.messageVi)
      is AccountResult.Success -> if (state.value.isEmpty()) {
        EmptyContent(Glyph.WALLET, "Chưa có tài khoản lưu trữ", "Tài khoản có số dư 0 ₫ có thể được lưu trữ từ màn hình chi tiết.")
      } else state.value.forEach { account ->
        MoneyCard(Modifier.fillMaxWidth()) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
            IconBadge(account.glyph(), MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f)) {
              Text(account.name, style = MaterialTheme.typography.titleMedium)
              Text(account.balance.privateVnd(LocalBalancesVisible.current), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = { onRestore(account.id) }) { Text("Khôi phục") }
          }
        }
      }
    }
  }
}

@Composable
private fun MoneyInput(
  label: String,
  digits: String,
  onDigits: (String) -> Unit,
  error: String?,
  enabled: Boolean = true,
) {
  val formatted = remember(digits) { digits.ifEmpty { "" }.groupVnd() }
  OutlinedTextField(
    value = formatted,
    onValueChange = { text -> onDigits(text.filter(Char::isDigit).trimStart('0').takeIf(String::isNotEmpty) ?: if (text.contains('0')) "0" else "") },
    label = { Text(label) },
    suffix = { Text("VND") },
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    singleLine = true,
    enabled = enabled,
    isError = error != null,
    supportingText = error?.let { { Text(it) } },
    modifier = Modifier.fillMaxWidth(),
  )
}

private fun String.groupVnd(): String {
  if (isEmpty()) return this
  return chunkedFromEnd(3).joinToString(".")
}

private fun String.chunkedFromEnd(size: Int): List<String> {
  val first = length % size
  val parts = mutableListOf<String>()
  var index = 0
  if (first > 0) { parts += substring(0, first); index = first }
  while (index < length) { parts += substring(index, index + size); index += size }
  return parts
}
