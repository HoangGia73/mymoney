package com.mymoney.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.mymoney.app.data.local.entity.TransactionEntity
import com.mymoney.app.domain.model.TransactionSource
import kotlinx.coroutines.flow.Flow
import java.time.Instant

@Dao
internal interface TransactionDao {
  @Query("SELECT * FROM transactions WHERE id = :id")
  suspend fun findById(id: String): TransactionEntity?

  @Query("SELECT * FROM transactions WHERE source = :source AND external_reference = :reference")
  suspend fun findByExternalReference(source: TransactionSource, reference: String): TransactionEntity?

  @Query(
    """
    SELECT t.* FROM transactions AS t
    JOIN ledger_entries AS e ON e.transaction_id = t.id
    WHERE e.account_id = :accountId
    ORDER BY t.occurred_at DESC, t.id DESC
    """,
  )
  fun observeForAccount(accountId: String): Flow<List<TransactionEntity>>

  @Query(
    """
    SELECT * FROM transactions
    WHERE occurred_at >= :startInclusive AND occurred_at < :endExclusive
    ORDER BY occurred_at DESC, id DESC
    """,
  )
  fun observeInRange(startInclusive: Instant, endExclusive: Instant): Flow<List<TransactionEntity>>

  // Called as part of an aggregate insert. Keep the header and entries in the same transaction.
  @Insert
  suspend fun insert(header: TransactionEntity)
}
