package com.mymoney.app.domain.finance

import com.mymoney.app.domain.model.LedgerDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.Instant

class BalanceCalculatorTest {
  private val opened = Instant.parse("2026-11-09T17:00:00Z")

  @Test
  fun historicalBalanceIncludesOpeningAndEveryPostingAtTheCutoff() {
    val credit = movement("credit", 80L, LedgerDirection.IN, seconds = 5)
    val debit = movement("debit", 45L, LedgerDirection.OUT, seconds = 10)
    val timeline = listOf(debit, credit)

    assertEquals(0L, BalanceCalculator.balance(10L, opened, timeline, opened.minusMillis(1)))
    assertEquals(10L, BalanceCalculator.balance(10L, opened, timeline, opened))
    assertEquals(90L, BalanceCalculator.balance(10L, opened, timeline, credit.occurredAt))
    assertEquals(45L, BalanceCalculator.balance(10L, opened, timeline, debit.occurredAt))
    assertEquals(45L, BalanceCalculator.balance(10L, opened, timeline))
  }

  @Test
  fun timelineOrderUsesBookingTimeAndThenTransactionIdWhenOccurrenceTies() {
    val first = movement("b", 10L, LedgerDirection.IN, booked = 0)
    val second = movement("c", 10L, LedgerDirection.OUT, booked = 0)
    val third = movement("a", 1L, LedgerDirection.IN, booked = 1)

    assertEquals(1L, BalanceCalculator.balance(0L, opened, listOf(third, second, first)))
    val broken = second.copy(transactionId = "a")
    val exception = assertThrows(FinancialRuleViolation::class.java) {
      BalanceCalculator.balance(0L, opened, listOf(first, broken))
    }
    assertEquals(FinancialError.DATA_INTEGRITY_ERROR, exception.error)
  }

  @Test
  fun persistedAndProposedHistoricalDeficitsAreReportedDistinctly() {
    val lateCredit = movement("last", 10L, LedgerDirection.IN, seconds = 2)
    val earlyDebit = movement("first", 1L, LedgerDirection.OUT, seconds = 1)
    val timeline = listOf(lateCredit, earlyDebit)

    val stored = assertThrows(FinancialRuleViolation::class.java) { BalanceCalculator.balance(0L, opened, timeline) }
    val proposed = assertThrows(FinancialRuleViolation::class.java) { BalanceCalculator.projectedBalance(0L, opened, timeline) }
    assertEquals(FinancialError.DATA_INTEGRITY_ERROR, stored.error)
    assertEquals(FinancialError.HISTORICAL_NEGATIVE_BALANCE, proposed.error)
  }

  @Test
  fun transientOverflowIsRejectedEvenIfLaterDebitWouldRestoreTheBalance() {
    val debit = movement("debit", 1L, LedgerDirection.OUT, seconds = 2)
    val credit = movement("credit", 1L, LedgerDirection.IN, seconds = 1)
    assertThrows(ArithmeticException::class.java) {
      BalanceCalculator.balance(Long.MAX_VALUE, opened, listOf(debit, credit))
    }
    assertThrows(ArithmeticException::class.java) { BalanceCalculator.total(listOf(Long.MAX_VALUE, 1L)) }
    assertEquals(Long.MAX_VALUE, BalanceCalculator.total(listOf(Long.MAX_VALUE - 1L, 1L)))
  }

  @Test
  fun invalidStoredAmountsAndEntriesBeforeOpeningAreRejected() {
    val credit = movement("credit", Long.MIN_VALUE, LedgerDirection.IN)
    val invalidHistories = listOf(listOf(credit), listOf(credit.copy(amount = 1L, occurredAt = opened.minusMillis(1))))
    for (history in invalidHistories) {
      val error = assertThrows(FinancialRuleViolation::class.java) { BalanceCalculator.balance(0L, opened, history) }
      assertEquals(FinancialError.DATA_INTEGRITY_ERROR, error.error)
    }
  }

  private fun movement(id: String, amount: Long, direction: LedgerDirection, seconds: Long = 0, booked: Long = 0) =
    LedgerMovement("account", id, opened.plusSeconds(seconds), opened.plusMillis(booked), direction, amount)
}
