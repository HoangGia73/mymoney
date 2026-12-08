package com.mymoney.app.domain.transaction

import com.mymoney.app.domain.model.LedgerDirection
import com.mymoney.app.domain.model.TransactionSource
import com.mymoney.app.model.TransactionType
import java.time.Instant
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TransactionModelsTest {
  private val now = Instant.parse("2026-12-01T00:00:00Z")

  @Test
  fun manualIncomeExpenseAndTransferAreEditable() {
    assertTrue(item(TransactionType.INCOME, TransactionSource.MANUAL).editable)
    assertTrue(item(TransactionType.EXPENSE, TransactionSource.MANUAL).editable)
    assertTrue(item(TransactionType.TRANSFER, TransactionSource.MANUAL).editable)
    assertFalse(item(TransactionType.ADJUSTMENT, TransactionSource.MANUAL).editable)
    assertFalse(item(TransactionType.INCOME, TransactionSource.BANK_NOTIFICATION).editable)
  }

  private fun item(type: TransactionType, source: TransactionSource) = TransactionItem(
    id = "id", type = type, amount = 1L, categoryId = null, categoryName = null, categoryIcon = null,
    accountId = "account", accountName = "Tài khoản", direction = LedgerDirection.IN,
    occurredAt = now, note = null, source = source, externalReference = null, createdAt = now, updatedAt = now,
  )
}
