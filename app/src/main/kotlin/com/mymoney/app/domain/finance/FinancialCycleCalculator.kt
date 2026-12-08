package com.mymoney.app.domain.finance

import com.mymoney.app.domain.model.FinancialWindow
import java.time.Clock
import java.time.Instant

internal class FinancialCycleCalculator(private val clock: Clock = Clock.systemUTC()) {
  fun current(): FinancialWindow = FinancialWindow.containing(clock.instant())

  fun previous(window: FinancialWindow = current()): FinancialWindow = containing(window.startInclusive.minusNanos(1))

  fun next(window: FinancialWindow = current()): FinancialWindow = containing(window.endExclusive)

  fun containing(instant: Instant): FinancialWindow = FinancialWindow.containing(instant)
}
