package com.mymoney.app.ui.overview

import com.mymoney.app.domain.finance.FinancialEngine
import com.mymoney.app.domain.finance.FinancialOverview
import com.mymoney.app.domain.finance.FinancialResult
import com.mymoney.app.domain.model.FinancialWindow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

internal class OverviewViewModel(engine: FinancialEngine, scope: CoroutineScope) {
  val windows = MutableStateFlow(cycleWindows(engine))
  val selectedIndex = MutableStateFlow(0)
  init {
    scope.launch {
      while (isActive) {
        val next = windows.value.first().endExclusive.toEpochMilli()
        delay((next - System.currentTimeMillis()).coerceAtLeast(1L))
        windows.value = cycleWindows(engine)
      }
    }
  }

  @OptIn(ExperimentalCoroutinesApi::class)
  val current: StateFlow<FinancialResult<FinancialOverview>?> =
    windows.flatMapLatest { engine.overviewState(it.first()) }.stateIn(scope, SharingStarted.Eagerly, null)

  @OptIn(ExperimentalCoroutinesApi::class)
  val selected: StateFlow<FinancialResult<FinancialOverview>?> = combine(windows, selectedIndex) { items, index -> items[index] }
    .flatMapLatest { if (it == windows.value.first()) current else engine.overviewState(it) }
    .stateIn(scope, SharingStarted.WhileSubscribed(replayExpirationMillis = 0), null)

  fun select(index: Int) {
    if (index in windows.value.indices) selectedIndex.value = index
  }

  private fun cycleWindows(engine: FinancialEngine): List<FinancialWindow> = buildList {
    add(engine.cycles.current())
    repeat(3) { add(engine.cycles.previous(last())) }
  }
}
