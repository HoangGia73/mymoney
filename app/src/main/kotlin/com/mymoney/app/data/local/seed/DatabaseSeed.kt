package com.mymoney.app.data.local.seed

import androidx.room.withTransaction
import com.mymoney.app.data.local.database.MyMoneyDatabase
import com.mymoney.app.data.local.entity.AccountEntity
import com.mymoney.app.data.local.entity.AppStateEntity
import com.mymoney.app.data.local.entity.CategoryEntity
import com.mymoney.app.domain.model.AccountType
import com.mymoney.app.domain.model.CategoryType
import java.time.Instant
import java.util.UUID

internal object DatabaseSeed {
  suspend fun apply(database: MyMoneyDatabase, now: Instant = Instant.now()) {
    database.withTransaction {
      database.accounts().insertDefaults(accounts(now))
      database.appState().insertIfMissing(
        AppStateEntity(accountSetupComplete = database.transactions().countAll() > 0, updatedAt = now),
      )
      database.categories().insertDefaults(
        categories(CategoryType.EXPENSE, expenses, now) + categories(CategoryType.INCOME, income, now),
      )
    }
  }

  fun accountId(key: String): String = stableId("account/$key")

  fun categoryId(type: CategoryType, key: String): String = stableId("category/${type.name}/$key")

  private fun stableId(key: String): String =
    UUID.nameUUIDFromBytes("com.mymoney.app/default/$key".toByteArray(Charsets.UTF_8)).toString()

  private fun accounts(now: Instant) = listOf(
    account("salary", "Techcombank", AccountType.BANK, "bank", 0xFF631E2B.toInt(), 0, now),
    account("savings", "Techcombank tích lũy", AccountType.SAVINGS, "savings", 0xFF442B56.toInt(), 1, now),
    account("spending", "Vietcombank", AccountType.BANK, "wallet", 0xFF104437.toInt(), 2, now),
    account("cash", "Tiền mặt", AccountType.CASH, "cash", 0xFF54391C.toInt(), 3, now),
  )

  private fun account(
    key: String, name: String, type: AccountType, icon: String, color: Int, order: Int, now: Instant,
  ) = AccountEntity(
    id = accountId(key), name = name, type = type, openingBalance = 0L, openingAt = now,
    icon = icon, color = color, sortOrder = order, createdAt = now, updatedAt = now,
  )

  private fun categories(type: CategoryType, defaults: List<CategorySeed>, now: Instant) =
    defaults.mapIndexed { index, item ->
      CategoryEntity(
        id = categoryId(type, item.key), name = item.name, type = type, icon = item.icon,
        color = item.color, sortOrder = index, createdAt = now, updatedAt = now,
      )
    }

  private data class CategorySeed(val key: String, val name: String, val icon: String, val color: Int)

  private val expenses = listOf(
    CategorySeed("food", "Ăn uống", "food", 0xFF10B981.toInt()),
    CategorySeed("coffee", "Cà phê", "coffee", 0xFFB28556.toInt()),
    CategorySeed("transport", "Di chuyển", "car", 0xFF4EADE3.toInt()),
    CategorySeed("shopping", "Mua sắm", "bag", 0xFF8B79EA.toInt()),
    CategorySeed("bills", "Hóa đơn", "receipt", 0xFFE4A346.toInt()),
    CategorySeed("entertainment", "Giải trí", "entertainment", 0xFFE16F93.toInt()),
    CategorySeed("health", "Sức khỏe", "health", 0xFFFB7185.toInt()),
    CategorySeed("education", "Giáo dục", "education", 0xFF558BEA.toInt()),
    CategorySeed("family", "Gia đình", "family", 0xFFB078D4.toInt()),
    CategorySeed("other", "Khác", "receipt", 0xFF94A3B8.toInt()),
  )

  private val income = listOf(
    CategorySeed("salary", "Lương", "salary", 0xFF34D399.toInt()),
    CategorySeed("bonus", "Thưởng", "bonus", 0xFFE4A346.toInt()),
    CategorySeed("side-income", "Thu nhập phụ", "income", 0xFF4EADE3.toInt()),
    CategorySeed("interest", "Lãi tiết kiệm", "savings", 0xFF8B79EA.toInt()),
    CategorySeed("other", "Khác", "income", 0xFF94A3B8.toInt()),
  )
}
