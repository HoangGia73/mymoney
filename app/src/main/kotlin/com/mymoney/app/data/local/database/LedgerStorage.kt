package com.mymoney.app.data.local.database

import androidx.room.withTransaction
import com.mymoney.app.data.local.entity.LedgerEntryEntity
import com.mymoney.app.data.local.entity.TransactionEntity
import com.mymoney.app.domain.model.LedgerDirection
import com.mymoney.app.model.TransactionType

// Storage primitive used inside the Financial Engine's validation and write transaction.
internal suspend fun MyMoneyDatabase.insertTransactionWithEntries(
  header: TransactionEntity,
  entries: List<LedgerEntryEntity>,
) {
  require(header.amount > 0L)
  require(entries.all { it.transactionId == header.id && it.amount == header.amount })
  require(
    when (header.type) {
      TransactionType.INCOME -> entries.singleOrNull()?.direction == LedgerDirection.IN
      TransactionType.EXPENSE -> entries.singleOrNull()?.direction == LedgerDirection.OUT
      TransactionType.TRANSFER -> entries.size == 2 &&
        entries[0].direction != entries[1].direction &&
        entries[0].accountId != entries[1].accountId
      TransactionType.ADJUSTMENT -> entries.size == 1
    },
  )

  withTransaction {
    transactions().insert(header)
    ledger().insertAll(entries)
  }
}
