package com.mymoney.app.ui.transaction

import android.os.Bundle
import androidx.savedstate.SavedStateRegistry
import com.mymoney.app.domain.finance.FinancialResult
import com.mymoney.app.domain.model.FinanceZone
import com.mymoney.app.domain.transaction.HistoryPeriod
import com.mymoney.app.model.TransactionType
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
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
  private val alerts: com.mymoney.app.notification.CreateAlerts? = null,
) {
  val data: StateFlow<FinancialResult<TransactionEditorData>?> =
    useCase.editorState().stateIn(scope, SharingStarted.WhileSubscribed(replayExpirationMillis = 0), null)

  suspend fun create(operationId: String, draft: com.mymoney.app.domain.transaction.TransactionDraft) =
    alerts?.create(operationId) { useCase.create(operationId, draft) } ?: useCase.create(operationId, draft)

  suspend fun edit(
    id: String,
    expectedUpdatedAt: java.time.Instant,
    draft: com.mymoney.app.domain.transaction.TransactionDraft,
  ) = useCase.edit(id, expectedUpdatedAt, draft)

  suspend fun adjust(operationId: String, accountId: String, actualBalance: Long, reason: String) =
    useCase.adjust(operationId, accountId, actualBalance, reason)
}

internal data class HistoryDay(val date: LocalDate, val entries: List<TransactionItem>)

private const val FILTER_KEY = "transaction-history-filter"

@OptIn(ExperimentalCoroutinesApi::class)
internal class TransactionHistoryViewModel(
  useCase: TransactionManagementUseCase,
  scope: CoroutineScope,
  registry: SavedStateRegistry? = null,
) {
  val filter = MutableStateFlow(registry?.consumeRestoredStateForKey(FILTER_KEY)?.let { state ->
    TransactionFilter(
      type = state.getString("type")?.let(TransactionType::valueOf),
      accountId = state.getString("account"),
      categoryId = state.getString("category"),
      period = HistoryPeriod.valueOf(state.getString("period", HistoryPeriod.CURRENT_CYCLE.name)),
      customStart = state.getString("start")?.let(LocalDate::parse),
      customEnd = state.getString("end")?.let(LocalDate::parse),
      search = state.getString("search", ""),
    )
  } ?: TransactionFilter())

  init {
    // Only restore user choices. Read financial rows again from Room after recreation.
    registry?.registerSavedStateProvider(FILTER_KEY) {
      val value = filter.value
      Bundle().apply {
        putString("type", value.type?.name)
        putString("account", value.accountId)
        putString("category", value.categoryId)
        putString("period", value.period.name)
        putString("start", value.customStart?.toString())
        putString("end", value.customEnd?.toString())
        putString("search", value.search)
      }
    }
  }

  val history: StateFlow<FinancialResult<List<HistoryDay>>?> = filter.flatMapLatest { requested ->
    useCase.historyFor(requested).map<FinancialResult<List<TransactionItem>>, FinancialResult<List<HistoryDay>>?> { result ->
      when (result) {
        is FinancialResult.Failure -> result
        is FinancialResult.Success -> FinancialResult.Success(
          result.value.groupBy { it.occurredAt.atZone(FinanceZone).toLocalDate() }
            .map { (date, rows) -> HistoryDay(date, rows) },
        )
      }
    }.onStart { emit(null) }
  }.buffer(0).flowOn(Dispatchers.Default)
    .stateIn(scope, SharingStarted.WhileSubscribed(replayExpirationMillis = 0), null)

  fun updateFilter(value: TransactionFilter) { filter.value = value }
}

internal class TransactionDetailViewModel(
  private val id: String,
  private val useCase: TransactionManagementUseCase,
  scope: CoroutineScope,
) {
  val detail: StateFlow<FinancialResult<TransactionItem?>?> =
    useCase.observeDetail(id).stateIn(scope, SharingStarted.WhileSubscribed(replayExpirationMillis = 0), null)

  suspend fun delete(expectedUpdatedAt: java.time.Instant) = useCase.delete(id, expectedUpdatedAt)
}
