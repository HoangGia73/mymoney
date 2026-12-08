package com.mymoney.app.domain.finance

import com.mymoney.app.domain.model.FinancialWindow
import com.mymoney.app.domain.model.AccountType
import com.mymoney.app.model.TransactionType
import java.time.Instant

internal data class OverviewAccount(
  val id: String,
  val name: String,
  val description: String?,
  val type: AccountType,
  val balance: Long,
  val openingBalance: Long,
  val openingAt: Instant,
  val icon: String,
  val color: Int,
  val sortOrder: Int,
)

internal data class OverviewTransaction(
  val id: String,
  val type: TransactionType,
  val amount: Long,
  val occurredAt: Instant,
  val title: String,
  val accountLabel: String,
)

internal data class OverviewCategory(
  val id: String,
  val name: String,
  val amount: Long,
  val color: Int,
)

internal data class FinancialOverview(
  val window: FinancialWindow,
  val totalAssets: Long,
  val accounts: List<OverviewAccount>,
  val income: Long,
  val expense: Long,
  val recentTransactions: List<OverviewTransaction>,
  val expensesByCategory: List<OverviewCategory>,
) {
  val net: Long get() = Math.subtractExact(income, expense)
}
