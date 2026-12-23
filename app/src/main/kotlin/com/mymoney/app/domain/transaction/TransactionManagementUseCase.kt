package com.mymoney.app.domain.transaction

import com.mymoney.app.data.local.dao.TransactionRecord
import com.mymoney.app.data.repository.TransactionRepository
import com.mymoney.app.domain.finance.AdjustmentReceipt
import com.mymoney.app.domain.finance.DeleteReceipt
import com.mymoney.app.domain.finance.EditReceipt
import com.mymoney.app.domain.finance.FinancialOverview
import com.mymoney.app.domain.finance.FinancialEngine
import com.mymoney.app.domain.finance.FinancialError
import com.mymoney.app.domain.finance.FinancialResult
import com.mymoney.app.domain.finance.PostingReceipt
import com.mymoney.app.domain.model.FinanceZone
import com.mymoney.app.model.TransactionType
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.ExperimentalCoroutinesApi

internal class TransactionManagementUseCase(
  private val repository: TransactionRepository,
  private val engine: FinancialEngine,
  private val sharedOverview: Flow<FinancialResult<FinancialOverview>?>? = null,
) {
  fun observeEditorData() = editorState().filterNotNull()

  fun editorState(): Flow<FinancialResult<TransactionEditorData>?> = combine(
    repository.observeIncomeCategories(),
    repository.observeExpenseCategories(),
    (sharedOverview ?: engine.observeOverview(engine.cycles.current())),
  ) { income, expense, overview ->
    when (overview) {
      null -> null
      is FinancialResult.Failure -> overview
      is FinancialResult.Success -> FinancialResult.Success(
        TransactionEditorData(
          overview.value.accounts.map { account ->
            TransactionAccount(
              account.id, account.name, account.balance, account.openingAt,
            )
          },
          (income + expense).filter { it.isActive }.map {
            TransactionCategory(it.id, it.name, it.type, it.icon)
          },
          overview.value.totalAssets,
        ),
      )
    }
  }.catch { emit(FinancialResult.Failure(FinancialError.DATABASE_ERROR)) }

  @OptIn(ExperimentalCoroutinesApi::class)
  fun observeHistory(filters: Flow<TransactionFilter>): Flow<FinancialResult<List<TransactionItem>>> =
    filters.flatMapLatest { historyFor(it) }

  fun historyFor(filter: TransactionFilter): Flow<FinancialResult<List<TransactionItem>>> {
    val (start, end) = range(filter)
    return repository.observeHistory(
      filter.type?.name, filter.accountId, filter.categoryId,
      start?.toEpochMilli(), end?.toEpochMilli(), filter.search,
    ).map { rows -> FinancialResult.Success(rows.map { it.toItem() }) as FinancialResult<List<TransactionItem>> }
      .catch { emit(FinancialResult.Failure(FinancialError.DATABASE_ERROR)) }
  }

  fun observeDetail(id: String): Flow<FinancialResult<TransactionItem?>> =
    repository.observeDetail(id).map { FinancialResult.Success(it?.toItem()) as FinancialResult<TransactionItem?> }
      .catch { emit(FinancialResult.Failure(FinancialError.DATABASE_ERROR)) }

  suspend fun create(operationId: String, draft: TransactionDraft): FinancialResult<PostingReceipt> {
    val id = runCatching { UUID.fromString(operationId) }.getOrElse {
      return FinancialResult.Failure(com.mymoney.app.domain.finance.FinancialError.DUPLICATE_OPERATION_CONFLICT)
    }
    return when (draft.type) {
      TransactionType.INCOME -> engine.recordIncome(id, draft.accountId, draft.categoryId ?: return FinancialResult.Failure(com.mymoney.app.domain.finance.FinancialError.INVALID_CATEGORY), draft.amount, draft.occurredAt, draft.note)
      TransactionType.EXPENSE -> engine.recordExpense(id, draft.accountId, draft.categoryId ?: return FinancialResult.Failure(com.mymoney.app.domain.finance.FinancialError.INVALID_CATEGORY), draft.amount, draft.occurredAt, draft.note)
      TransactionType.TRANSFER -> engine.transfer(id, draft.accountId, draft.destinationId ?: return FinancialResult.Failure(com.mymoney.app.domain.finance.FinancialError.ACCOUNT_NOT_FOUND), draft.amount, draft.occurredAt, draft.note)
      TransactionType.ADJUSTMENT ->
        FinancialResult.Failure(com.mymoney.app.domain.finance.FinancialError.UNSUPPORTED_TRANSACTION)
    }
  }

  suspend fun edit(id: String, expectedUpdatedAt: Instant, draft: TransactionDraft): FinancialResult<EditReceipt> =
    if (draft.type == TransactionType.TRANSFER) engine.editTransfer(
      id, expectedUpdatedAt, draft.accountId,
      draft.destinationId ?: return FinancialResult.Failure(com.mymoney.app.domain.finance.FinancialError.ACCOUNT_NOT_FOUND),
      draft.amount, draft.occurredAt, draft.note,
    ) else engine.editTransaction(
      id, expectedUpdatedAt, draft.accountId,
      draft.categoryId ?: return FinancialResult.Failure(com.mymoney.app.domain.finance.FinancialError.INVALID_CATEGORY),
      draft.amount, draft.occurredAt, draft.note,
    )

  suspend fun delete(id: String, expectedUpdatedAt: Instant): FinancialResult<DeleteReceipt> {
    val item = repository.detail(id) ?: return FinancialResult.Failure(com.mymoney.app.domain.finance.FinancialError.UNSUPPORTED_TRANSACTION)
    return if (item.type == TransactionType.TRANSFER) engine.deleteTransfer(id, expectedUpdatedAt)
      else engine.deleteTransaction(id, expectedUpdatedAt)
  }

  suspend fun adjust(operationId: String, accountId: String, actualBalance: Long, reason: String): FinancialResult<AdjustmentReceipt> =
    engine.adjustBalance(UUID.fromString(operationId), accountId, actualBalance, reason)

  private fun range(filter: TransactionFilter): Pair<Instant?, Instant?> = when (filter.period) {
    HistoryPeriod.ALL -> null to null
    HistoryPeriod.CURRENT_CYCLE -> engine.cycles.current().let { it.startInclusive to it.endExclusive }
    HistoryPeriod.PREVIOUS_CYCLE -> engine.cycles.previous().let { it.startInclusive to it.endExclusive }
    HistoryPeriod.CUSTOM -> filter.customStart?.atStartOfDay(FinanceZone)?.toInstant() to
      filter.customEnd?.plusDays(1)?.atStartOfDay(FinanceZone)?.toInstant()
  }

  private fun TransactionRecord.toItem() = TransactionItem(
    id, type, amount, categoryId, categoryName, categoryIcon, accountId, accountName, direction,
    destinationId, destinationName,
    occurredAt, note, source, externalReference, createdAt, updatedAt,
  )
}
