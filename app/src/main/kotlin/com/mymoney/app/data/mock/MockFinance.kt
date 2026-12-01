package com.mymoney.app.data.mock

import com.mymoney.app.model.Category
import com.mymoney.app.model.CycleSummary
import com.mymoney.app.model.FinancialCycle
import com.mymoney.app.model.Transaction
import com.mymoney.app.model.Wallet
import com.mymoney.app.model.WalletId
import java.time.LocalDate

class MockFinance(today: LocalDate) {
  val currentCycle = FinancialCycle.containing(today)
  val cycles = List(4) { currentCycle.previous(it.toLong()) }

  private val entries = (
    sampleEntries(currentCycle.previous(), 1_350_000, today) +
      sampleEntries(currentCycle, 0, today)
    ).sortedByDescending { it.date }

  val wallets = listOf(
    Wallet(WalletId.SALARY, "Techcombank", "Tài khoản nhận lương", 1_850_000),
    Wallet(WalletId.SAVINGS, "Techcombank tích lũy", "Tài khoản tiết kiệm", 32_500_000),
    Wallet(WalletId.SPENDING, "Vietcombank", "Tài khoản chi tiêu", 9_450_000),
    Wallet(WalletId.CASH, "Tiền mặt", "Chi tiêu hằng ngày", 1_800_000),
  ).map { wallet ->
    wallet.copy(balance = wallet.balance + entries.filter { it.wallet == wallet.id }.sumOf { it.balanceChange })
  }

  val totalBalance: Long = wallets.sumOf { it.balance }

  fun summary(cycle: FinancialCycle): CycleSummary =
    CycleSummary(cycle, entries.filter { it.date in cycle })

  private fun sampleEntries(cycle: FinancialCycle, extra: Long, today: LocalDate): List<Transaction> {
    fun date(offset: Long) = cycle.start.plusDays(offset)
    return listOf(
      Transaction("Lương tháng", date(1), 22_500_000, WalletId.SALARY, Category.SALARY),
      Transaction("Thưởng dự án", date(2), 2_000_000, WalletId.SALARY, Category.BONUS),
      Transaction("Điện, nước và internet", date(3), 1_450_000 + extra, WalletId.SPENDING, Category.BILLS),
      Transaction("Mua đồ gia dụng", date(8), 1_680_000, WalletId.SPENDING, Category.SHOPPING),
      Transaction("Siêu thị cuối tuần", date(12), 875_000, WalletId.SPENDING, Category.FOOD),
      Transaction("Di chuyển trong tuần", date(15), 320_000, WalletId.SPENDING, Category.TRANSPORT),
      Transaction("Cà phê cuối tuần", date(20), 145_000, WalletId.CASH, Category.FOOD),
    ).filter { it.date <= today }
  }
}
