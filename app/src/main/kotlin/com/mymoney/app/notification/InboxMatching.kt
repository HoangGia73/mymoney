package com.mymoney.app.notification

import com.mymoney.app.domain.account.BankWallet

internal class InboxMatch(
  val wallet: BankWallet?,
  val source: BankWallet?,
  val destination: BankWallet?,
  val message: String,
  val choices: List<BankWallet>,
)

// Only suggestions. Recompute against the current Room snapshot, never cache a resolved wallet as a fact.
internal fun matchInbox(item: InboxItem, items: List<InboxItem>, wallets: List<BankWallet>): InboxMatch {
  fun candidates(bank: Bank?, token: String?) = wallets.filter {
    token != null && it.link?.bank == bank && it.link?.token == token
  }
  val matches = candidates(item.bank, item.accountToken)
  val single = matches.singleOrNull()
  val choices = if (matches.isEmpty()) wallets.filter { it.eligible && it.link == null }
    else matches.filter { it.eligible }
  val picked = choices.singleOrNull {
    it.id == item.selectedWallet && it.link?.revision.orEmpty() == item.selectedRevision
  }
  val wallet = single?.takeIf { it.eligible } ?: picked
  val message = when {
    single != null && !single.active -> "Ví đã lưu trữ"
    single != null && single.link?.lastFour == null -> "Cần xác nhận · Không thể xác minh liên kết"
    single?.link?.enabled == false -> "Đã tắt thu nhận"
    picked != null -> "Đã chọn cho thông báo này"
    wallet != null -> "Đã liên kết"
    matches.size > 1 -> "Cần xác nhận · Nhiều ví phù hợp"
    else -> "Cần xác nhận · Chưa xác định ví"
  }
  fun unresolved() = InboxMatch(wallet, null, null, message, choices)
  if (wallet == null || wallet.link == null || item.source.isEmpty() || item.destination.isEmpty()) return unresolved()

  // A matching reference alone is insufficient. Check both full endpoint tokens, direction and value.
  // For an incoming transfer the bank named after "tai" is the destination, never the sending bank.
  val counterpart = if (item.direction == Direction.OUT) {
    candidates(item.destinationBank, item.destinationToken).singleOrNull()
  } else {
    val outgoing = items.singleOrNull { other ->
      other.opposes(item) && !other.conflictingReference(item)
    } ?: return unresolved()
    candidates(outgoing.bank, outgoing.accountToken).singleOrNull()
  }
  if (counterpart == null || !counterpart.eligible || counterpart.id == wallet.id) return unresolved()
  return if (item.direction == Direction.OUT) InboxMatch(wallet, wallet, counterpart, message, choices)
    else InboxMatch(wallet, counterpart, wallet, message, choices)
}

internal fun InboxItem.conflictingReference(other: InboxItem) =
  hasReference && other.hasReference && data.getString("reference") != other.data.getString("reference")

internal fun InboxItem.opposes(other: InboxItem): Boolean {
  if (direction == other.direction || amount != other.amount) return false
  val debit = if (direction == Direction.OUT) this else other
  val credit = if (direction == Direction.IN) this else other
  return debit.destinationBank == credit.bank && credit.accountToken != null &&
    debit.destinationToken == credit.accountToken && debit.accountToken != null &&
    data.has("from") && data.has("to") &&
    data.getString("from") == other.data.optString("from") &&
    data.getString("to") == other.data.optString("to") &&
    (near(posted, other.posted) || near(bankOrPostTime(), other.bankOrPostTime()))
}

internal fun near(a: Long, b: Long, window: Long = 300_000L) =
  a >= 0 && b >= 0 && maxOf(a, b) - minOf(a, b) <= window

internal fun InboxItem.bankOrPostTime(): Long = if (time.isBlank()) posted else
  java.time.LocalDateTime.parse(time).atZone(com.mymoney.app.domain.model.FinanceZone).toInstant().toEpochMilli()
