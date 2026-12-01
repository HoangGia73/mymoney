package com.mymoney.app

import com.mymoney.app.data.mock.MockFinance
import com.mymoney.app.model.Category
import com.mymoney.app.model.FinancialCycle
import com.mymoney.app.model.TransactionType
import com.mymoney.app.model.WalletId
import com.mymoney.app.ui.screens.transaction.TransactionDraft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class FinanceTest {
  @Test
  fun cycleChangesOnTenthAcrossYearBoundary() {
    val ninth = LocalDate.of(2026, 1, 9)
    val tenth = ninth.plusDays(1)
    val previous = FinancialCycle.containing(ninth)
    assertEquals(LocalDate.of(2025, 12, 10), previous.start)
    assertEquals(ninth, previous.end)
    assertFalse(tenth in previous)
    assertEquals(tenth, FinancialCycle.containing(tenth).start)
  }

  @Test
  fun currentAndPreviousCyclesReconcileWithWallets() {
    val openingDay = MockFinance(LocalDate.of(2026, 11, 10))
    val sample = MockFinance(LocalDate.of(2026, 11, 30))
    assertTrue(openingDay.summary(openingDay.currentCycle).transactions.isEmpty())
    val current = sample.summary(sample.currentCycle)
    assertEquals(current.net, sample.totalBalance - openingDay.totalBalance)
    assertEquals(sample.wallets.sumOf { it.balance }, sample.totalBalance)
    assertEquals(current.expense, current.expensesByCategory.sumOf { it.amount })
    assertTrue(current.transactions.all { it.date in sample.currentCycle })
    assertTrue(sample.summary(sample.currentCycle.previous()).transactions.isNotEmpty())
    assertTrue(sample.summary(sample.currentCycle.previous(2)).transactions.isEmpty())
  }

  @Test
  fun transferNeedsDistinctWalletsAndPositiveAmount() {
    val today = LocalDate.of(2026, 12, 1)
    val transfer = TransactionDraft(
      date = today,
      account = WalletId.SALARY,
      category = Category.FOOD,
    ).changeType(TransactionType.TRANSFER)
    assertNull(transfer.category)
    assertTrue(transfer.validate("150000", today).destination)
    assertTrue(transfer.copy(destination = WalletId.SALARY).validate("150000", today).destination)
    val valid = transfer.copy(destination = WalletId.CASH)
    assertFalse(valid.validate("150000", today).any)
    assertTrue(valid.validate("0", today).amount)
    assertTrue(valid.copy(date = today.plusDays(1)).validate("150000", today).date)
    assertNull(valid.changeAccount(WalletId.CASH).destination)
  }
}
