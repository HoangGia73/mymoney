package com.mymoney.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class FinancialWindowTest {
  @Test
  fun vietnamCycleUsesInclusiveStartAndExclusiveEndAcrossYears() {
    val start = Instant.parse("2026-12-09T17:00:00Z")
    val end = Instant.parse("2027-01-09T17:00:00Z")
    val window = FinancialWindow.containing(start)

    assertEquals(start, window.startInclusive)
    assertEquals(end, window.endExclusive)
    assertFalse(start.minusMillis(1) in window)
    assertTrue(start in window)
    assertTrue(end.minusMillis(1) in window)
    assertFalse(end in window)
    assertEquals(end, FinancialWindow.containing(end).startInclusive)
  }

  @Test
  fun vietnamCycleIncludesLeapDayWithoutFixedMonthLength() {
    val leapDay = Instant.parse("2028-02-29T12:00:00Z")
    val window = FinancialWindow.containing(leapDay)

    assertEquals(Instant.parse("2028-02-09T17:00:00Z"), window.startInclusive)
    assertEquals(Instant.parse("2028-03-09T17:00:00Z"), window.endExclusive)
    assertTrue(leapDay in window)
  }
}
