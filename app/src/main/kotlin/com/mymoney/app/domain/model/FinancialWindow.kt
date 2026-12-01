package com.mymoney.app.domain.model

import com.mymoney.app.model.FinancialCycle
import java.time.Instant
import java.time.ZoneId

internal val FinanceZone: ZoneId = ZoneId.of("Asia/Ho_Chi_Minh")

internal data class FinancialWindow(val startInclusive: Instant, val endExclusive: Instant) {
  operator fun contains(instant: Instant): Boolean = instant >= startInclusive && instant < endExclusive

  companion object {
    fun containing(instant: Instant): FinancialWindow {
      val cycle = FinancialCycle.containing(instant.atZone(FinanceZone).toLocalDate())
      return FinancialWindow(
        startInclusive = cycle.start.atStartOfDay(FinanceZone).toInstant(),
        endExclusive = cycle.end.plusDays(1).atStartOfDay(FinanceZone).toInstant(),
      )
    }
  }
}
