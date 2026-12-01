package com.mymoney.app

import com.mymoney.app.data.mock.MockFinance
import com.mymoney.app.model.Category
import com.mymoney.app.model.FinancialCycle
import com.mymoney.app.model.TransactionType
import com.mymoney.app.model.Wallet
import com.mymoney.app.model.WalletId
import com.mymoney.app.model.shareOf
import com.mymoney.app.ui.screens.transaction.AmountIssue
import com.mymoney.app.ui.screens.transaction.TransactionDraft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class FinanceTest {
  private val today = LocalDate.of(2026, 12, 1)
  private val finance = MockFinance(today)
  private val wallets = finance.wallets
  private val expense = TransactionDraft(today, account = WalletId.SPENDING, category = Category.FOOD)
  private val transfer = expense.changeType(TransactionType.TRANSFER).copy(destination = WalletId.CASH)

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
  fun reconciledMockWalletsHaveTheExpectedBalances() {
    assertEquals(
      mapOf(WalletId.SALARY to 50_350_000L, WalletId.SAVINGS to 32_500_000L, WalletId.SPENDING to 450_000L, WalletId.CASH to 1_010_000L),
      wallets.associate { it.id to it.balance },
    )
    assertEquals(84_310_000L, finance.totalBalance)
  }

  @Test
  fun expenseBelowBalanceIsValid() {
    val preview = expense.validate("350000", today, wallets)
    assertFalse(preview.errors.any)
    assertEquals(100_000L, preview.sourceAfter)
  }

  @Test
  fun expenseEqualToBalanceCanLeaveZero() {
    val preview = expense.validate("450000", today, wallets)
    assertFalse(preview.errors.any)
    assertEquals(0L, preview.sourceAfter)
  }

  @Test
  fun expenseAboveBalanceIsRejected() {
    val preview = expense.validate("450001", today, wallets)
    assertEquals(AmountIssue.INSUFFICIENT_FUNDS, preview.errors.amount)
    assertNull(preview.sourceAfter)
  }

  @Test
  fun transferAboveSourceBalanceIsRejected() {
    val preview = transfer.validate("450001", today, wallets)
    assertEquals(AmountIssue.INSUFFICIENT_FUNDS, preview.errors.amount)
    assertNull(preview.sourceAfter)
    assertNull(preview.destinationAfter)
  }

  @Test
  fun transferCanUseAllAvailableFundsWithoutChangingTotalAssets() {
    val preview = transfer.validate("450000", today, wallets)
    assertFalse(preview.errors.any)
    assertEquals(0L, preview.sourceAfter)
    assertEquals(1_460_000L, preview.destinationAfter)
  }

  @Test
  fun transferRequiresADifferentDestination() {
    assertNull(transfer.category)
    assertTrue(transfer.copy(destination = null).validate("150000", today, wallets).errors.destination)
    assertTrue(transfer.copy(destination = WalletId.SPENDING).validate("150000", today, wallets).errors.destination)
    assertNull(transfer.changeAccount(WalletId.CASH).destination)
  }

  @Test
  fun zeroAmountIsRejected() {
    assertEquals(AmountIssue.NON_POSITIVE, expense.validate("0", today, wallets).errors.amount)
  }

  @Test
  fun zeroTotalAssetsProduceFiniteZeroShares() {
    val emptyWallets = wallets.map { it.copy(balance = 0L) }
    val total = emptyWallets.sumOf(Wallet::balance)
    assertEquals(0L, total)
    emptyWallets.forEach { assertEquals(0.0, it.shareOf(total), 0.0) }
    assertEquals(1.0, wallets.sumOf { it.shareOf(finance.totalBalance) }, 1e-12)
  }

  @Test
  fun incomeCanExceedTheAvailableBalanceAndIncreaseIt() {
    val income = expense.changeType(TransactionType.INCOME).copy(category = Category.SALARY)
    val preview = income.validate("1000000", today, wallets)
    assertFalse(preview.errors.any)
    assertEquals(1_450_000L, preview.sourceAfter)
    assertTrue(income.copy(date = today.plusDays(1)).validate("1000000", today, wallets).errors.date)
  }

  @Test
  fun incomeAndTransferRejectProjectedBalanceOverflow() {
    val maxedWallets = wallets.map { if (it.id == WalletId.CASH) it.copy(balance = Long.MAX_VALUE) else it }
    val income = TransactionDraft(today, type = TransactionType.INCOME, account = WalletId.CASH, category = Category.SALARY)
    assertEquals(AmountIssue.BALANCE_OVERFLOW, income.validate("1", today, maxedWallets).errors.amount)
    assertEquals(AmountIssue.BALANCE_OVERFLOW, transfer.validate("1", today, maxedWallets).errors.amount)
  }
}
