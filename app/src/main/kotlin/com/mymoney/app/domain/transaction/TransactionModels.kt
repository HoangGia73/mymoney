package com.mymoney.app.domain.transaction

import com.mymoney.app.domain.model.CategoryType
import com.mymoney.app.domain.model.LedgerDirection
import com.mymoney.app.domain.model.TransactionSource
import com.mymoney.app.model.TransactionType
import java.time.Instant
import java.time.LocalDate

internal data class TransactionAccount(
  val id: String,
  val name: String,
  val balance: Long,
  val openingAt: Instant,
)

internal data class TransactionCategory(
  val id: String,
  val name: String,
  val type: CategoryType,
  val icon: String,
)

internal data class TransactionEditorData(
  val accounts: List<TransactionAccount>,
  val categories: List<TransactionCategory>,
  val totalAssets: Long,
)

internal data class TransactionItem(
  val id: String,
  val type: TransactionType,
  val amount: Long,
  val categoryId: String?,
  val categoryName: String?,
  val categoryIcon: String?,
  val accountId: String,
  val accountName: String,
  val direction: LedgerDirection,
  val destinationId: String? = null,
  val destinationName: String? = null,
  val occurredAt: Instant,
  val note: String?,
  val source: TransactionSource,
  val externalReference: String?,
  val createdAt: Instant,
  val updatedAt: Instant,
) {
  val editable: Boolean
    get() = (source == TransactionSource.MANUAL || externalReference?.startsWith("bank-v1:") == true) &&
      (type == TransactionType.INCOME || type == TransactionType.EXPENSE || type == TransactionType.TRANSFER)
}

internal enum class HistoryPeriod { ALL, CURRENT_CYCLE, PREVIOUS_CYCLE, CUSTOM }

internal data class TransactionFilter(
  val type: TransactionType? = null,
  val accountId: String? = null,
  val categoryId: String? = null,
  val period: HistoryPeriod = HistoryPeriod.CURRENT_CYCLE,
  val customStart: LocalDate? = null,
  val customEnd: LocalDate? = null,
  val search: String = "",
)

internal data class TransactionDraft(
  val type: TransactionType,
  val amount: Long,
  val accountId: String,
  val categoryId: String?,
  val occurredAt: Instant,
  val note: String?,
  val destinationId: String? = null,
)
