package com.mymoney.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.mymoney.app.data.local.entity.LedgerEntryEntity
import com.mymoney.app.domain.finance.LedgerMovement
import com.mymoney.app.domain.model.LedgerDirection
import kotlinx.coroutines.flow.Flow

internal data class LedgerTotals(val totalIn: Long, val totalOut: Long)

private const val ENTRIES_FOR_TRANSACTION =
  "SELECT * FROM ledger_entries WHERE transaction_id = :transactionId ORDER BY direction DESC, id"

private const val TIMELINE = """
  SELECT e.account_id AS accountId, e.transaction_id AS transactionId,
         t.occurred_at AS occurredAt, t.created_at AS createdAt, e.direction, e.amount
  FROM ledger_entries AS e JOIN transactions AS t ON t.id = e.transaction_id
"""

@Dao
internal interface LedgerEntryDao {
  @Query("SELECT * FROM ledger_entries WHERE id = :id")
  suspend fun findById(id: String): LedgerEntryEntity?

  @Query(ENTRIES_FOR_TRANSACTION)
  fun observeForTransaction(transactionId: String): Flow<List<LedgerEntryEntity>>

  @Query(ENTRIES_FOR_TRANSACTION)
  suspend fun listForTransaction(transactionId: String): List<LedgerEntryEntity>

  @Query(TIMELINE)
  suspend fun listTimeline(): List<LedgerMovement>

  @Query(TIMELINE + " WHERE e.account_id = :accountId")
  suspend fun listTimelineForAccount(accountId: String): List<LedgerMovement>

  @Query("SELECT COUNT(*) FROM ledger_entries WHERE account_id = :accountId")
  suspend fun countForAccount(accountId: String): Int

  suspend fun totalsForAccount(accountId: String): LedgerTotals {
    var totalIn = 0L
    var totalOut = 0L
    for (movement in listTimelineForAccount(accountId)) {
      when (movement.direction) {
        LedgerDirection.IN -> totalIn = Math.addExact(totalIn, movement.amount)
        LedgerDirection.OUT -> totalOut = Math.addExact(totalOut, movement.amount)
      }
    }
    return LedgerTotals(totalIn, totalOut)
  }

  @Insert
  suspend fun insertAll(entries: List<LedgerEntryEntity>)

  @Query("DELETE FROM ledger_entries WHERE transaction_id = :transactionId")
  suspend fun deleteForTransaction(transactionId: String): Int
}
