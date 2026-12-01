package com.mymoney.app.data.repository

import com.mymoney.app.data.local.database.MyMoneyDatabase
import com.mymoney.app.domain.model.CategoryType
import com.mymoney.app.domain.model.FinancialWindow

/** Read access for future screens. Phase 3.1 screens continue to consume their mock data. */
internal class LocalFinanceRepository(private val database: MyMoneyDatabase) {
  fun observeAccounts() = database.accounts().observeAll()
  fun observeBalances() = database.accounts().observeBalances()
  fun observeCategories(type: CategoryType) = database.categories().observeByType(type)
  fun observeAccountHistory(accountId: String) = database.transactions().observeForAccount(accountId)
  fun observeTransactions(window: FinancialWindow) =
    database.transactions().observeInRange(window.startInclusive, window.endExclusive)
}
