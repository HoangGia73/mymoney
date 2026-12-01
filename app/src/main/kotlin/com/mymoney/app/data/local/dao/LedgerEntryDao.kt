package com.mymoney.app.data.local.dao

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.mymoney.app.data.local.entity.LedgerEntryEntity
import kotlinx.coroutines.flow.Flow

internal data class LedgerTotals(
  @ColumnInfo(name = "total_in") val totalIn: Long,
  @ColumnInfo(name = "total_out") val totalOut: Long,
)

@Dao
internal interface LedgerEntryDao {
  @Query("SELECT * FROM ledger_entries WHERE id = :id")
  suspend fun findById(id: String): LedgerEntryEntity?

  @Query("SELECT * FROM ledger_entries WHERE transaction_id = :transactionId ORDER BY direction DESC, id")
  fun observeForTransaction(transactionId: String): Flow<List<LedgerEntryEntity>>

  @Query(
    """
    SELECT COALESCE(SUM(CASE WHEN direction = 'IN' THEN amount ELSE 0 END), 0) AS total_in,
           COALESCE(SUM(CASE WHEN direction = 'OUT' THEN amount ELSE 0 END), 0) AS total_out
    FROM ledger_entries WHERE account_id = :accountId
    """,
  )
  suspend fun totalsForAccount(accountId: String): LedgerTotals

  @Insert
  suspend fun insertAll(entries: List<LedgerEntryEntity>)
}
