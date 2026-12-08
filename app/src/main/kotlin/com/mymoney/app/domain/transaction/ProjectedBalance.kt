package com.mymoney.app.domain.transaction

import com.mymoney.app.model.TransactionType

/** Reverse the original posting before previewing its replacement. Engine validates history on save. */
internal fun projectedBalance(current: Long, accountId: String, original: TransactionItem?, type: TransactionType,
  sourceId: String, destinationId: String?, amount: Long): Long? = runCatching {
  require(amount > 0)
  var delta = 0L
  if (original != null) {
    if (original.accountId == accountId) delta = if (original.type == TransactionType.INCOME)
      Math.subtractExact(delta, original.amount) else Math.addExact(delta, original.amount)
    if (original.type == TransactionType.TRANSFER && original.destinationId == accountId)
      delta = Math.subtractExact(delta, original.amount)
  }
  if (sourceId == accountId) delta = if (type == TransactionType.INCOME) Math.addExact(delta, amount) else Math.subtractExact(delta, amount)
  if (type == TransactionType.TRANSFER && destinationId == accountId) delta = Math.addExact(delta, amount)
  val balance = Math.addExact(current, delta)
  require(balance >= 0)
  balance
}.getOrNull()
