package com.mymoney.app.ui.screens.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mymoney.app.data.local.dao.TransactionRecord
import com.mymoney.app.domain.account.BankWallet
import com.mymoney.app.domain.finance.*
import com.mymoney.app.domain.model.FinanceZone
import com.mymoney.app.domain.model.TransactionSource
import com.mymoney.app.domain.transaction.TransactionDraft
import com.mymoney.app.model.TransactionType
import com.mymoney.app.model.asDateLabel
import com.mymoney.app.notification.*
import com.mymoney.app.ui.components.*
import com.mymoney.app.ui.privacy.privateVnd
import com.mymoney.app.ui.screens.transaction.TransactionDateDialog
import com.mymoney.app.ui.theme.Space
import com.mymoney.app.ui.theme.moneyColors
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

@Composable
internal fun PendingScreen(
  modifier: Modifier, imports: BankImports, queue: Queue, inbox: List<InboxItem>, visible: Boolean, close: () -> Unit,
) {
  var selected by rememberSaveable { mutableStateOf<String?>(null) }
  var history by rememberSaveable { mutableStateOf(false) }
  var dateDialog by remember { mutableStateOf(false) }
  var failure by remember { mutableStateOf(false) }
  val scope = rememberCoroutineScope()
  val proposal = queue.proposals.singleOrNull { it.id == selected }
  val back = { if (proposal != null) selected = null else if (history) history = false else close() }
  BackHandler(onBack = back)
  if (proposal != null) {
    key(proposal.id) { ReviewScreen(modifier, imports, queue, proposal, inbox, visible, back) }
    return
  }
  if (history) {
    ImportHistory(modifier, imports, visible, back)
    return
  }
  val start = Instant.ofEpochMilli(queue.start).atZone(FinanceZone).toLocalDate()
  LazyColumn(modifier.fillMaxWidth(), contentPadding = PaddingValues(Space.page),
    verticalArrangement = Arrangement.spacedBy(Space.md)) {
    item {
      TextButton(back) { Text("‹  Hộp thư") }
      ScreenHeading("Giao dịch chờ xác nhận", "Còn " + queue.cards.size + " giao dịch cần kiểm tra")
      TextButton({ history = true }) { Text("Lịch sử xử lý  ›") }
      SelectionField("Bắt đầu ghi nhận từ", start.asDateLabel(), "Chọn ngày", { dateDialog = true })
      Text("Tin trước mốc này chỉ dùng để đối chiếu. Kiểm tra cả những khoản đã có trong số dư đầu.",
        style = MaterialTheme.typography.bodySmall)
      if (failure) Text("Không thể lưu ngày bắt đầu.", color = MaterialTheme.colorScheme.error)
    }
    if (queue.cards.isEmpty()) item { Text("Không còn giao dịch chờ xác nhận.") }
    items(queue.cards, key = { it.id }) { p ->
      MoneyCard(Modifier.fillMaxWidth()) {
        Summary(p.event, p.suggested, visible)
        val match = p.match
        Text(if (match.source != null) match.source.name + " → " + match.destination?.name
          else match.wallet?.name ?: "Chưa chọn ví")
        Text(p.reason, style = MaterialTheme.typography.bodyMedium)
        if (p.item.bankOrPostTime() < queue.start) Text("Trước ngày bắt đầu ghi nhận")
        Button({ selected = p.id }) { Text("Kiểm tra giao dịch") }
      }
    }
  }
  if (dateDialog) TransactionDateDialog(start, LocalDate.now(FinanceZone), { date ->
    dateDialog = false
    scope.launch { failure = runCatching { imports.setStart(date) }.isFailure }
  }, { dateDialog = false })
}

@Composable
private fun Summary(event: Evidence, type: TransactionType, visible: Boolean) {
  val item = event.item
  val tint = when (type) {
    TransactionType.INCOME -> MaterialTheme.moneyColors.income
    TransactionType.EXPENSE -> MaterialTheme.moneyColors.expense
    else -> MaterialTheme.colorScheme.onSurfaceVariant
  }
  Text(type.label + " · " + item.amount.privateVnd(visible), color = tint, style = MaterialTheme.typography.titleLarge)
  Text(item.bank.label + " · ••••" + item.account + if (item.direction == Direction.IN) " · Báo có" else " · Báo nợ")
  if (event.row.legacy) Text("Tin cũ trước khi bật ghi nhận", color = MaterialTheme.colorScheme.error)
  if (item.source.isNotBlank() && item.destination.isNotBlank()) Text("••••" + item.source + " → ••••" + item.destination)
  if (visible && item.data.has("memo")) Text(item.data.getString("memo"))
  Text((if (item.time.isBlank()) "Giờ đăng · " else "Giờ ngân hàng · ") + displayTime(item.bankOrPostTime()),
    style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun ImportHistory(modifier: Modifier, imports: BankImports, visible: Boolean, back: () -> Unit) {
  var limit by remember { mutableIntStateOf(40) }
  var error by remember { mutableStateOf(false) }
  val records by remember(limit) { imports.history(limit).catch { error = true } }
    .collectAsStateWithLifecycle(initialValue = null)
  LazyColumn(modifier.fillMaxWidth(), contentPadding = PaddingValues(Space.page),
    verticalArrangement = Arrangement.spacedBy(Space.md)) {
    item {
      TextButton(back) { Text("‹  Giao dịch chờ") }
      ScreenHeading("Lịch sử xử lý")
      when {
        error -> Text("Không thể đọc lịch sử.", color = MaterialTheme.colorScheme.error)
        records == null -> Text("Đang tải lịch sử…")
        records.isNullOrEmpty() -> Text("Chưa xử lý giao dịch nào.")
      }
    }
    items(records.orEmpty(), key = { it.first.row.id }) { (event, record) ->
      val row = event.row
      MoneyCard(Modifier.fillMaxWidth()) {
        Text(row.state.label + " · " + displayTime(checkNotNull(row.processed)))
        Summary(event, if (row.destination != null) TransactionType.TRANSFER else
          if (event.item.direction == Direction.IN) TransactionType.INCOME else TransactionType.EXPENSE, visible)
        Text("Tin " + row.id.take(8) + (row.partner?.let { " · Ghép với " + it.take(8) } ?: ""))
        row.transactionId?.let { id ->
          Text("Giao dịch " + id)
          if (record == null) Text("Giao dịch đã xóa") else RecordSummary(record, visible)
        }
      }
    }
    if (records?.size == limit) item { TextButton({ limit += 40 }) { Text("Xem thêm") } }
  }
}

@Composable
private fun RecordSummary(record: TransactionRecord, visible: Boolean) {
  Text((if (record.source == TransactionSource.MANUAL) "Nhập tay" else "Ngân hàng") + " · " +
    record.type.label + " · " + record.amount.privateVnd(visible))
  Text(record.accountName + (record.destinationName?.let { " → " + it } ?: "") +
    " · " + displayTime(record.occurredAt.toEpochMilli()))
  if (visible) (record.note ?: record.categoryName)?.let { Text(it) }
  if (record.updatedAt != record.createdAt) Text("Đã chỉnh sửa · " + displayTime(record.updatedAt.toEpochMilli()))
}

@Composable
private fun <T> Picker(title: String, choices: List<T>, current: T?, label: (T) -> String, choose: (T) -> Unit) {
  var open by remember { mutableStateOf(false) }
  SelectionField(title, current?.let(label), if (choices.isEmpty()) "Không có lựa chọn" else "Chọn…",
    { if (choices.isNotEmpty()) open = true })
  if (open) ChoiceDialog(title, choices, current, label, { choose(it); open = false }, { open = false })
}

private fun BankWallet.description() = name + (link?.let { " · ••••" + it.lastFour } ?: "")

@Composable
private fun ReviewScreen(
  modifier: Modifier, imports: BankImports, queue: Queue, p: Proposal,
  inbox: List<InboxItem>, visible: Boolean, back: () -> Unit,
) {
  val item = p.item
  val data by remember(imports) { imports.transactions.observeEditorData() }.collectAsStateWithLifecycle(initialValue = null)
  var type by remember(p.suggested) { mutableStateOf(p.suggested) }
  var pairId by remember(p.automaticPair?.row?.id) { mutableStateOf(p.automaticPair?.row?.id) }
  val transfer = type == TransactionType.TRANSFER
  val pair = p.pairs.singleOrNull { transfer && it.row.id == pairId }
  val incoming = item.direction == Direction.IN
  val partnerWallet = queue.proposals.singleOrNull { it.id == pair?.row?.id }?.match?.wallet
  val other = if (incoming) p.match.source else p.match.destination
  var walletId by remember(p.match.wallet?.id) { mutableStateOf(p.match.wallet?.id) }
  var otherId by remember(pairId, other?.id) { mutableStateOf(partnerWallet?.id ?: other?.id) }
  val wallet = p.match.choices.singleOrNull { it.id == walletId }
  val eligible = queue.wallets.filter { it.eligible && it.id != walletId }
  val opposite = eligible.singleOrNull { it.id == otherId }
  val account = if (incoming && transfer) opposite else wallet
  val destination = if (!transfer) null else if (incoming) wallet else opposite
  val categories = (data as? FinancialResult.Success)?.value?.categories.orEmpty().filter { it.type.name == type.name }
  var category by remember(type) { mutableStateOf<String?>(null) }
  var note by remember { mutableStateOf("") }
  val proposedAt = if (item.time.isBlank() && pair != null && pair.item.time.isNotBlank())
    pair.item.bankOrPostTime() else item.bankOrPostTime()
  val local = Instant.ofEpochMilli(proposedAt).atZone(FinanceZone)
  var date by remember(proposedAt) { mutableStateOf(local.toLocalDate()) }
  var time by remember(proposedAt) { mutableStateOf(local.toLocalTime().withNano(0).toString()) }
  val at = runCatching {
    if (date == local.toLocalDate() && time == local.toLocalTime().withNano(0).toString()) local.toInstant()
    else date.atTime(LocalTime.parse(time)).atZone(FinanceZone).toInstant()
  }.getOrNull()
  var calendar by remember { mutableStateOf(false) }
  var busy by remember { mutableStateOf(false) }
  var reject by remember { mutableStateOf(false) }
  var error by remember { mutableStateOf<String?>(null) }
  var showSource by remember { mutableStateOf(false) }
  val scope = rememberCoroutineScope()
  val draft = if (account == null || at == null || (transfer && destination == null)) null
    else TransactionDraft(type, item.amount, account.id, category, at, note, destination?.id)
  var check by remember(draft, queue, pairId) { mutableStateOf<FinancialResult<Review>?>(null) }
  val review = (check as? FinancialResult.Success)?.value
  var distinct by remember(review) { mutableStateOf(false) }
  LaunchedEffect(draft, queue, pairId) {
    if (draft != null) {
      try {
        kotlinx.coroutines.delay(180)
        check = imports.review(p.id, draft, pair?.row?.id)
      }
      catch (cancelled: CancellationException) { throw cancelled }
      catch (_: Exception) { check = FinancialResult.Failure(FinancialError.DATABASE_ERROR) }
    }
  }
  fun submit(action: suspend () -> FinancialResult<*>) {
    if (busy) return
    busy = true
    scope.launch {
      try {
        // The Room invalidation can remove this card before the post-commit alert is sent.
        val result = kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) { action() }
        if (result is FinancialResult.Failure) error = result.error.messageVi else back()
      } catch (cancelled: CancellationException) { throw cancelled }
      catch (_: Exception) { error = "Không thể hoàn tất. Kiểm tra lịch sử xử lý." }
      finally { busy = false }
    }
  }
  Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(Space.page),
    verticalArrangement = Arrangement.spacedBy(Space.md)) {
    TextButton(back, enabled = !busy) { Text("‹  Giao dịch chờ") }
    MoneyCard(Modifier.fillMaxWidth()) {
      Summary(p.event, type, visible)
      Text(p.reason)
      if (item.source.isNotEmpty() && item.destination.isNotEmpty() && !p.transfer)
        Text("Chưa xác minh đủ hai ví. Nếu chuyển giữa ví của bạn, chọn Chuyển tiền và kiểm tra cả hai đầu.")
      Text("Đăng " + displayTime(item.posted) + " · Nhận " + displayTime(item.received))
      Text("Số dư ngân hàng " + item.balance.privateVnd(visible))
      val sources = inbox.filter { it.id == item.id || it.id == pair?.row?.id }
      if (sources.isNotEmpty()) TextButton({ showSource = !showSource }) {
        Text(if (showSource) "Ẩn thông báo" else "Xem thông báo nguồn")
      }
      if (showSource) sources.forEach { NotificationRow(it, visible) {} }
    }
    Picker("Loại giao dịch", TransactionType.entries.filter { it != TransactionType.ADJUSTMENT }, type,
      { it.label }) { type = it }
    if (p.pairs.isNotEmpty() && transfer) {
      Picker("Thông báo đối ứng", p.pairs, pair, {
        it.item.bank.displayName + " ••••" + it.item.account + " · " + displayTime(it.item.posted) +
          " · " + it.row.id.take(6) + if (it.item.conflictingReference(item)) " · Khác mã" else ""
      }) { pairId = it.row.id }
      if (pair != null) {
        Summary(pair, type, visible)
        Text("Số dư ngân hàng " + pair.item.balance.privateVnd(visible))
        TextButton({ pairId = null }) { Text("Bỏ ghép · xét riêng tin này") }
      }
    }
    Picker(if (!transfer) "Ví" else if (incoming) "Ví đích" else "Ví nguồn",
      p.match.choices, wallet, { it.description() }) { walletId = it.id }
    if (transfer) {
      Picker(if (incoming) "Ví nguồn" else "Ví đích", if (partnerWallet == null) eligible else listOf(partnerWallet),
        opposite, { it.description() }) { otherId = it.id }
    } else {
      Picker("Danh mục", categories, categories.find { it.id == category }, { it.name }) { category = it.id }
      if (data is FinancialResult.Failure) Text("Không thể tải danh mục.")
    }
    SelectionField("Ngày giao dịch", date.asDateLabel(), "Chọn ngày", { calendar = true })
    OutlinedTextField(time, { if (it.length <= 8) time = it }, label = { Text("Giờ Việt Nam · HH:mm:ss") },
      singleLine = true, isError = at == null, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(note, { if (it.length <= 250) note = it }, label = { Text("Ghi chú (tùy chọn)") },
      modifier = Modifier.fillMaxWidth())
    if (draft != null && check == null) Text("Đang đối chiếu…")
    (check as? FinancialResult.Failure)?.let { Text(it.error.messageVi, color = MaterialTheme.colorScheme.error) }
    if (review != null) {
      review.candidates.forEach { candidate ->
        MoneyCard(Modifier.fillMaxWidth()) {
          Text("Nghi trùng · đối chiếu giao dịch", style = MaterialTheme.typography.titleMedium)
          RecordSummary(candidate, visible)
          Text("Mã " + candidate.id.take(8))
          if (pair == null || (candidate.type == TransactionType.TRANSFER &&
              candidate.accountId == draft?.accountId && candidate.destinationId == draft.destinationId)) {
            TextButton({ submit { imports.confirm(review, linkId = candidate.id) } }, enabled = !busy) {
              Text("Cùng giao dịch · liên kết, không ghi thêm")
            }
          }
        }
      }
      (review.prior + p.similar).forEach { prior ->
        MoneyCard(Modifier.fillMaxWidth()) {
          Text("Tin tương tự · " + prior.row.state.label)
          Summary(prior, if (prior.item.direction == Direction.IN) TransactionType.INCOME else TransactionType.EXPENSE, visible)
        }
      }
      val warning = review.candidates.isNotEmpty() || review.prior.isNotEmpty() ||
        p.similar.isNotEmpty() || (p.pairs.isNotEmpty() && pair == null)
      if (p.pairs.isNotEmpty() && pair == null) {
        Text("Còn tin đối ứng chưa ghép. Nếu cùng một chuyển khoản, chọn Chuyển tiền và ghép hai tin.",
          color = MaterialTheme.colorScheme.error)
      }
      if (warning) Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Checkbox(distinct, { distinct = it })
        Text("Tôi đã đối chiếu. Đây là giao dịch khác.")
      }
      when (val preview = review.preview) {
        is FinancialResult.Success -> MoneyCard(Modifier.fillMaxWidth()) {
          Text("Số dư My Money dự kiến", style = MaterialTheme.typography.titleMedium)
          listOfNotNull(account, destination).forEach {
            Text(it.name + " · " + preview.value.byAccount.getValue(it.id).privateVnd(visible))
          }
          Text("Tổng tài sản · " + preview.value.totalAssets.privateVnd(visible))
        }
        is FinancialResult.Failure -> Text(if (proposedAt < queue.start || (at != null && at.toEpochMilli() < queue.start))
          "Trước mốc bắt đầu ghi nhận. Kiểm tra ngày trong Giao dịch chờ." else preview.error.messageVi,
          color = MaterialTheme.colorScheme.error)
      }
      Button({ submit { imports.confirm(review, distinct = distinct) } }, modifier = Modifier.fillMaxWidth(),
        enabled = !busy && (!warning || distinct) && review.preview is FinancialResult.Success) {
        Text(if (busy) "Đang xử lý…" else "Xác nhận ghi sổ")
      }
    }
    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    TextButton({ reject = true }, enabled = !busy) { Text("Từ chối tin này", color = MaterialTheme.colorScheme.error) }
  }
  if (calendar) TransactionDateDialog(date, LocalDate.now(FinanceZone), { date = it; calendar = false }, { calendar = false })
  if (reject) AlertDialog(onDismissRequest = { reject = false }, title = { Text("Từ chối thông báo này?") },
    text = { Text("Lưu quyết định vào lịch sử. Số dư không thay đổi. Tin đối ứng vẫn được giữ riêng.") },
    confirmButton = { TextButton({ reject = false; submit { imports.reject(p.id) } }) { Text("Từ chối") } },
    dismissButton = { TextButton({ reject = false }) { Text("Quay lại") } })
}
