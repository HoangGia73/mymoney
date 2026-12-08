package com.mymoney.app.model

import java.math.MathContext
import java.time.LocalDate

enum class WalletId { SALARY, SAVINGS, SPENDING, CASH }

data class Wallet(
  val id: WalletId,
  val name: String,
  val description: String,
  val balance: Long,
)

fun Wallet.shareOf(totalBalance: Long): Double =
  if (totalBalance == 0L) 0.0
  else balance.toBigDecimal().divide(totalBalance.toBigDecimal(), MathContext.DECIMAL64).toDouble()

enum class Category(val label: String, val type: TransactionType) {
  FOOD("Ăn uống", TransactionType.EXPENSE),
  SHOPPING("Mua sắm", TransactionType.EXPENSE),
  TRANSPORT("Di chuyển", TransactionType.EXPENSE),
  BILLS("Hóa đơn", TransactionType.EXPENSE),
  OTHER_EXPENSE("Chi tiêu khác", TransactionType.EXPENSE),
  SALARY("Lương", TransactionType.INCOME),
  BONUS("Thưởng", TransactionType.INCOME),
  OTHER_INCOME("Thu nhập khác", TransactionType.INCOME),
}

data class Transaction(
  val title: String,
  val date: LocalDate,
  val amount: Long,
  val wallet: WalletId,
  val category: Category,
) {
  val type: TransactionType get() = category.type
  val balanceChange: Long get() = if (type == TransactionType.INCOME) amount else -amount
}

data class CategoryTotal(val category: Category, val amount: Long)

data class CycleSummary(
  val cycle: FinancialCycle,
  val transactions: List<Transaction>,
) {
  val income: Long = transactions.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
  val expense: Long = transactions.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
  val net: Long get() = income - expense
  val expensesByCategory: List<CategoryTotal> = transactions
    .filter { it.type == TransactionType.EXPENSE }
    .groupBy { it.category }
    .map { (category, entries) -> CategoryTotal(category, entries.sumOf { it.amount }) }
    .sortedByDescending { it.amount }
}
