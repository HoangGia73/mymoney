package com.mymoney.app.domain.finance

import com.mymoney.app.domain.finance.FinancialError.DATA_INTEGRITY_ERROR
import com.mymoney.app.domain.finance.FinancialError.HISTORICAL_NEGATIVE_BALANCE
import com.mymoney.app.domain.model.LedgerDirection
import java.time.Instant

internal data class LedgerMovement(
  val accountId: String,
  val transactionId: String,
  val occurredAt: Instant,
  val createdAt: Instant,
  val direction: LedgerDirection,
  val amount: Long,
)

internal object BalanceCalculator {
  private val order = compareBy(LedgerMovement::occurredAt, LedgerMovement::createdAt, LedgerMovement::transactionId)

  /** The cutoff includes every posting at that instant. Before opening, the account contributes zero. */
  fun balance(
    openingBalance: Long,
    openingAt: Instant,
    movements: List<LedgerMovement>,
    asOf: Instant? = null,
    negativeBalanceError: FinancialError = DATA_INTEGRITY_ERROR,
  ): Long {
    requireFinancial(openingBalance >= 0L, DATA_INTEGRITY_ERROR)
    var current = openingBalance
    var atCutoff = if (asOf != null && asOf < openingAt) 0L else openingBalance
    for (movement in movements.sortedWith(order)) {
      requireFinancial(movement.amount > 0L && movement.occurredAt >= openingAt, DATA_INTEGRITY_ERROR)
      current = when (movement.direction) {
        LedgerDirection.IN -> Math.addExact(current, movement.amount)
        LedgerDirection.OUT -> Math.subtractExact(current, movement.amount)
      }
      requireFinancial(current >= 0L, negativeBalanceError)
      if (asOf == null || movement.occurredAt <= asOf) atCutoff = current
    }
    return atCutoff
  }

  // Uses the same validation for a hypothetical history as for persisted rows. The caller
  // first validates the original history, then can substitute or remove movements in a later phase.
  fun projectedBalance(openingBalance: Long, openingAt: Instant, movements: List<LedgerMovement>): Long =
    balance(openingBalance, openingAt, movements, negativeBalanceError = HISTORICAL_NEGATIVE_BALANCE)

  fun total(balances: Iterable<Long>): Long = balances.fold(0L, Math::addExact)
}
