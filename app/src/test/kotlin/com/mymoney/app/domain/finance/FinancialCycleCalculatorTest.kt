package com.mymoney.app.domain.finance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class FinancialCycleCalculatorTest {
  @Test
  fun injectedClockUsesMidnightVietnamOnDayTenAndMovesAcrossYears() {
    val boundary = Instant.parse("2027-01-09T17:00:00Z")
    val before = FinancialCycleCalculator(Clock.fixed(boundary.minusMillis(1), ZoneOffset.UTC))
    val atBoundary = FinancialCycleCalculator(Clock.fixed(boundary, ZoneOffset.UTC))

    assertEquals(Instant.parse("2026-12-09T17:00:00Z"), before.current().startInclusive)
    assertEquals(before.current(), atBoundary.previous())
    assertEquals(boundary, atBoundary.current().startInclusive)
    assertEquals(atBoundary.current(), before.next())
    assertFalse(boundary in before.current())
    assertTrue(boundary in atBoundary.current())
  }

  @Test
  fun leapDayIsInFebruaryCycleAndPreviousAndNextShareExclusiveBoundaries() {
    val leapDay = Instant.parse("2028-02-29T12:00:00Z")
    val calculator = FinancialCycleCalculator(Clock.fixed(leapDay, ZoneOffset.ofHours(-8)))
    val cycle = calculator.current()

    assertTrue(leapDay in cycle)
    assertEquals(Instant.parse("2028-02-09T17:00:00Z"), cycle.startInclusive)
    assertEquals(Instant.parse("2028-03-09T17:00:00Z"), cycle.endExclusive)
    assertEquals(cycle.startInclusive, calculator.previous().endExclusive)
    assertEquals(cycle.endExclusive, calculator.next().startInclusive)
  }
  @Test fun everyMonthBoundaryIsIndependentOfClockZone() {
    for(year in 2026..2028) for(month in 1..12) {
      val boundary=java.time.LocalDate.of(year,month,10).atStartOfDay(java.time.ZoneId.of("Asia/Ho_Chi_Minh")).toInstant()
      for(zone in listOf("UTC","America/Los_Angeles","Pacific/Kiritimati")) {
        val calculator=FinancialCycleCalculator(Clock.fixed(boundary,java.time.ZoneId.of(zone)))
        assertEquals(boundary,calculator.current().startInclusive)
        assertEquals(calculator.previous(),calculator.containing(boundary.minusMillis(1)))
        assertEquals(calculator.current().endExclusive,calculator.next().startInclusive)
        assertFalse(boundary in calculator.previous())
      }
    }
  }}
