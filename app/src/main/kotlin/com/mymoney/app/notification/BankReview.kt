package com.mymoney.app.notification

import com.mymoney.app.data.local.dao.TransactionRecord
import com.mymoney.app.data.local.entity.BankImport
import com.mymoney.app.data.local.entity.ImportState
import com.mymoney.app.domain.account.BankWallet
import com.mymoney.app.domain.finance.BalanceSnapshot
import com.mymoney.app.domain.finance.FinancialResult
import com.mymoney.app.domain.transaction.TransactionDraft
import com.mymoney.app.model.TransactionType
import org.json.JSONObject

internal class Evidence(val row: BankImport, val item: InboxItem)

internal fun BankImport.openEvidence(): Evidence {
  val json = JSONObject(AccountVault.decrypt(evidence, "import:$id:$fingerprint"))
  return Evidence(this, InboxItem(json).also { check(it.id == id) })
}

internal fun InboxItem.snapshot(): String = JSONObject(data.toString()).apply {
  remove("sealed") // Full numbers are only needed for the separate Inbox link dialog.
}.toString()

internal fun InboxItem.fingerprint(): String {
  // Match a financial occurrence across callback handles and memo updates. Never trust a reference alone.
  val reference = data.optString("reference").ifBlank { null }
  val occurrence = time.ifBlank { if (reference == null) posted.toString() else null }
  return "bank-v1:" + AccountVault.token("event-v1", bank, data.getString("account"), direction,
    amount, balance, occurrence, reference, data.optString("from"), data.optString("to"))
}

internal fun InboxItem.suspect(other: InboxItem): Boolean =
  bank == other.bank && direction == other.direction && data.getString("account") == other.data.getString("account") &&
    ((amount == other.amount && (near(bankOrPostTime(), other.bankOrPostTime(), 86_400_000L) ||
      identity.content == other.identity.content)) ||
      (identity.handle == other.identity.handle && near(posted, other.posted)) ||
      (hasReference && data.getString("reference") == other.data.optString("reference")))

internal class Proposal(
  val event: Evidence, val match: InboxMatch, val pairs: List<Evidence>, val similar: List<Evidence>,
  val automaticPair: Evidence?,
) {
  val item get() = event.item
  val id get() = event.row.id
  val transfer get() = match.source != null || pairs.isNotEmpty()
  val suggested get() = when {
    transfer -> TransactionType.TRANSFER
    item.direction == Direction.IN -> TransactionType.INCOME
    else -> TransactionType.EXPENSE
  }
  val reason get() = when {
    pairs.isNotEmpty() && automaticPair == null -> "Cần chọn tin đối ứng · nhiều khả năng ghép hoặc khác tham chiếu"
    similar.isNotEmpty() -> "Nghi trùng thông báo · cần đối chiếu"
    match.wallet == null -> match.message
    transfer -> "Có thể là chuyển nội bộ · kiểm tra hai ví"
    item.kind == "UPDATED" || item.kind == "SIMILAR" -> "Nội dung thay đổi hoặc tương tự · kiểm tra trùng"
    else -> "Chờ xác nhận · kiểm tra ví, giờ và danh mục"
  }
}

internal class Queue(
  val start: Long, val wallets: List<BankWallet>, val proposals: List<Proposal>,
) {
  // Present only one card for a mutually unique transfer. Both events remain individually addressable.
  val cards = proposals.filterNot { it.automaticPair != null && it.item.direction == Direction.IN }
}

internal fun propose(events: List<Evidence>, wallets: List<BankWallet>, start: Long): Queue {
  val items = events.map { it.item }
  val matches = events.associate { it.row.id to matchInbox(it.item, items, wallets) }
  val candidates = events.associate { e ->
    e.row.id to events.filter { other ->
      e.item.opposes(other.item) && matches.getValue(e.row.id).wallet?.link != null &&
        matches.getValue(other.row.id).wallet?.link != null &&
        matches.getValue(e.row.id).wallet?.id != matches.getValue(other.row.id).wallet?.id
    }
  }
  return Queue(start, wallets, events.map { e ->
    val pairs = candidates.getValue(e.row.id)
    val unique = pairs.singleOrNull()?.takeIf {
      candidates.getValue(it.row.id).size == 1 && !it.item.conflictingReference(e.item)
    }
    Proposal(e, matches.getValue(e.row.id), pairs,
      events.filter { it !== e && e.item.suspect(it.item) }, unique)
  })
}

internal class Review(
  val proposal: Proposal, val draft: TransactionDraft, val pairId: String?,
  val candidates: List<TransactionRecord>, val prior: List<Evidence>,
  val preview: FinancialResult<BalanceSnapshot>, val revision: String,
)

internal val ImportState.label get() = when (this) {
  ImportState.PENDING -> "Chờ xác nhận"
  ImportState.POSTED -> "Đã ghi sổ"
  ImportState.LINKED -> "Trùng · đã liên kết"
  ImportState.PAIRED -> "Đã ghép chuyển khoản"
  ImportState.LATE -> "Đã liên kết tin đến muộn"
  ImportState.REJECTED -> "Đã từ chối"
}
