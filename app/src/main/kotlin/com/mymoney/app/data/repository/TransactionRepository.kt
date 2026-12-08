package com.mymoney.app.data.repository

import com.mymoney.app.data.local.dao.TransactionRecord
import com.mymoney.app.data.local.database.MyMoneyDatabase
import com.mymoney.app.domain.model.CategoryType

internal class TransactionRepository(private val database: MyMoneyDatabase) {
  fun observeAccounts() = database.accounts().observeActive()
  fun observeIncomeCategories() = database.categories().observeByType(CategoryType.INCOME)
  fun observeExpenseCategories() = database.categories().observeByType(CategoryType.EXPENSE)

  fun observeHistory(
    type: String?, accountId: String?, categoryId: String?, startMillis: Long?, endMillis: Long?, search: String,
  ) = database.transactions().observeHistory(type, accountId, categoryId, startMillis, endMillis, search.trim())

  fun observeDetail(id: String) = database.transactions().observeRecord(id)
  suspend fun detail(id: String) = database.transactions().findById(id)
}
