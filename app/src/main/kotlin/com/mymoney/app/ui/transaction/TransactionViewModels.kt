package com.mymoney.app.ui.transaction

import com.mymoney.app.domain.finance.FinancialResult
import com.mymoney.app.domain.transaction.TransactionEditorData
import com.mymoney.app.domain.transaction.TransactionFilter
import com.mymoney.app.domain.transaction.TransactionItem
import com.mymoney.app.domain.transaction.TransactionManagementUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

internal class TransactionEditorViewModel(
  private val useCase: TransactionManagementUseCase,
  scope: CoroutineScope,
) {
  val data: StateFlow<FinancialResult<TransactionEditorData>?> =
    useCase.observeEditorData().stateIn(scope, SharingStarted.Eagerly, null)

  suspend fun create(operationId: String, draft: com.mymoney.app.domain.transaction.TransactionDraft) =
    useCase.create(operationId, draft)

  suspend fun edit(
    id: String,
    expectedUpdatedAt: java.time.Instant,
    draft: com.mymoney.app.domain.transaction.TransactionDraft,
  ) = useCase.edit(id, expectedUpdatedAt, draft)

  suspend fun adjust(operationId: String, accountId: String, actualBalance: Long, reason: String) =
    useCase.adjust(operationId, accountId, actualBalance, reason)
}

internal class TransactionHistoryViewModel(
  useCase: TransactionManagementUseCase,
  scope: CoroutineScope,
) {
  val filter = MutableStateFlow(TransactionFilter())
  val history: StateFlow<FinancialResult<List<TransactionItem>>?> =
    useCase.observeHistory(filter).stateIn(scope, SharingStarted.Eagerly, null)

  fun updateFilter(value: TransactionFilter) { filter.value = value }
}

internal class TransactionDetailViewModel(
  private val id: String,
  private val useCase: TransactionManagementUseCase,
  scope: CoroutineScope,
) {
  val detail: StateFlow<FinancialResult<TransactionItem?>?> =
    useCase.observeDetail(id).stateIn(scope, SharingStarted.Eagerly, null)

  suspend fun delete(expectedUpdatedAt: java.time.Instant) = useCase.delete(id, expectedUpdatedAt)
}
