package com.mymoney.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.mymoney.app.data.local.entity.TransactionEntity
import com.mymoney.app.domain.model.LedgerDirection
import com.mymoney.app.domain.model.TransactionSource
import com.mymoney.app.model.TransactionType
import kotlinx.coroutines.flow.Flow
import java.time.Instant

private const val IN_RANGE = """
  SELECT * FROM transactions
  WHERE occurred_at >= :startInclusive AND occurred_at < :endExclusive
  ORDER BY occurred_at DESC, id DESC
"""

internal data class AccountTransactionRecord(
  val id: String,
  val type: TransactionType,
  val amount: Long,
  val occurredAt: Instant,
  val note: String?,
  val direction: LedgerDirection,
  val counterpartyName: String?,
)

internal data class TransactionRecord(
  val id: String,
  val type: TransactionType,
  val amount: Long,
  val categoryId: String?,
  val categoryName: String?,
  val categoryIcon: String?,
  val accountId: String,
  val accountName: String,
  val direction: LedgerDirection,
  val destinationId: String?,
  val destinationName: String?,
  val occurredAt: Instant,
  val note: String?,
  val source: TransactionSource,
  val externalReference: String?,
  val createdAt: Instant,
  val updatedAt: Instant,
)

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
    SELECT t.id, t.type, t.amount, t.occurred_at AS occurredAt, t.note, e.direction,
      (SELECT a.name FROM ledger_entries AS other JOIN accounts AS a ON a.id = other.account_id
       WHERE other.transaction_id = t.id AND other.account_id != :accountId AND t.type = 'TRANSFER') AS counterpartyName
    FROM transactions AS t JOIN ledger_entries AS e ON e.transaction_id = t.id
    WHERE e.account_id = :accountId
    ORDER BY t.occurred_at DESC, t.created_at DESC, t.id DESC
    """,
  )
  fun observeRecordsForAccount(accountId: String): Flow<List<AccountTransactionRecord>>

  @Query("SELECT COUNT(*) FROM transactions")
  suspend fun countAll(): Int

  @Query("SELECT * FROM transactions ORDER BY occurred_at ASC, created_at ASC, id ASC")
  suspend fun listAllChronological(): List<TransactionEntity>

  @Query(IN_RANGE)
  fun observeInRange(startInclusive: Instant, endExclusive: Instant): Flow<List<TransactionEntity>>

  @Query(IN_RANGE)
  suspend fun listInRange(startInclusive: Instant, endExclusive: Instant): List<TransactionEntity>

  @Query(
    """
    SELECT t.id, t.type, t.amount,
      t.category_id AS categoryId, c.name AS categoryName, c.icon AS categoryIcon,
      COALESCE((SELECT account_id FROM ledger_entries WHERE transaction_id = t.id AND direction = 'OUT'), MIN(e.account_id)) AS accountId,
      COALESCE((SELECT name FROM accounts WHERE id = (SELECT account_id FROM ledger_entries WHERE transaction_id = t.id AND direction = 'OUT')), MIN(a.name)) AS accountName,
      CASE WHEN t.type = 'TRANSFER' THEN 'OUT' ELSE MIN(e.direction) END AS direction,
      (SELECT account_id FROM ledger_entries WHERE transaction_id = t.id AND direction = 'IN' AND t.type = 'TRANSFER') AS destinationId,
      (SELECT name FROM accounts WHERE id = (SELECT account_id FROM ledger_entries WHERE transaction_id = t.id AND direction = 'IN' AND t.type = 'TRANSFER')) AS destinationName,
      t.occurred_at AS occurredAt, t.note, t.source,
      t.external_reference AS externalReference, t.created_at AS createdAt, t.updated_at AS updatedAt
    FROM transactions AS t
    JOIN ledger_entries AS e ON e.transaction_id = t.id
    JOIN accounts AS a ON a.id = e.account_id
    LEFT JOIN categories AS c ON c.id = t.category_id
    WHERE (:type IS NULL OR t.type = :type)
      AND (:accountId IS NULL OR EXISTS (
        SELECT 1 FROM ledger_entries AS selected_entry
        WHERE selected_entry.transaction_id = t.id AND selected_entry.account_id = :accountId
      ))
      AND (:categoryId IS NULL OR t.category_id = :categoryId)
      AND (:startMillis IS NULL OR t.occurred_at >= :startMillis)
      AND (:endMillis IS NULL OR t.occurred_at < :endMillis)
      AND (:search = '' OR t.note LIKE '%' || :search || '%' OR c.name LIKE '%' || :search || '%'
        OR EXISTS (SELECT 1 FROM ledger_entries AS search_entry JOIN accounts AS search_account ON search_account.id = search_entry.account_id
          WHERE search_entry.transaction_id = t.id AND search_account.name LIKE '%' || :search || '%'))
    GROUP BY t.id
    ORDER BY t.occurred_at DESC, t.created_at DESC, t.id DESC
    LIMIT :limit
    """,
  )
  fun observeHistory(
    type: String?,
    accountId: String?,
    categoryId: String?,
    startMillis: Long?,
    endMillis: Long?,
    search: String,
    limit: Int = 250,
  ): Flow<List<TransactionRecord>>

  @Query(
    """
    SELECT t.id, t.type, t.amount,
      t.category_id AS categoryId, c.name AS categoryName, c.icon AS categoryIcon,
      COALESCE((SELECT account_id FROM ledger_entries WHERE transaction_id = t.id AND direction = 'OUT'), MIN(e.account_id)) AS accountId,
      COALESCE((SELECT name FROM accounts WHERE id = (SELECT account_id FROM ledger_entries WHERE transaction_id = t.id AND direction = 'OUT')), MIN(a.name)) AS accountName,
      CASE WHEN t.type = 'TRANSFER' THEN 'OUT' ELSE MIN(e.direction) END AS direction,
      (SELECT account_id FROM ledger_entries WHERE transaction_id = t.id AND direction = 'IN' AND t.type = 'TRANSFER') AS destinationId,
      (SELECT name FROM accounts WHERE id = (SELECT account_id FROM ledger_entries WHERE transaction_id = t.id AND direction = 'IN' AND t.type = 'TRANSFER')) AS destinationName,
      t.occurred_at AS occurredAt, t.note, t.source,
      t.external_reference AS externalReference, t.created_at AS createdAt, t.updated_at AS updatedAt
    FROM transactions AS t
    JOIN ledger_entries AS e ON e.transaction_id = t.id
    JOIN accounts AS a ON a.id = e.account_id
    LEFT JOIN categories AS c ON c.id = t.category_id
    WHERE t.id = :id
    GROUP BY t.id
    """,
  )
  fun observeRecord(id: String): Flow<TransactionRecord?>

  @Query("SELECT MAX(created_at) FROM transactions WHERE occurred_at = :occurredAt")
  suspend fun latestPostingAt(occurredAt: Instant): Instant?

  @Query(
    """
    SELECT EXISTS (
      SELECT 1 FROM transactions AS t
      WHERE typeof(t.amount) != 'integer' OR t.amount <= 0 OR t.type NOT IN ('INCOME', 'EXPENSE', 'TRANSFER', 'ADJUSTMENT')
        OR (SELECT COUNT(*) FROM ledger_entries AS e WHERE e.transaction_id = t.id)
          != CASE t.type WHEN 'TRANSFER' THEN 2 ELSE 1 END
        OR EXISTS (
          SELECT 1 FROM ledger_entries AS e WHERE e.transaction_id = t.id
            AND (typeof(e.amount) != 'integer' OR e.amount != t.amount OR e.direction NOT IN ('IN', 'OUT')
              OR (t.type = 'INCOME' AND e.direction != 'IN')
              OR (t.type = 'EXPENSE' AND e.direction != 'OUT'))
        )
    )
    """,
  )
  suspend fun hasInvalidLedger(): Boolean

  // Called as part of an aggregate insert. Keep the header and entries in the same transaction.
  @Insert
  suspend fun insert(header: TransactionEntity)

  @Update
  suspend fun update(header: TransactionEntity): Int

  @Query("DELETE FROM transactions WHERE id = :id")
  suspend fun deleteById(id: String): Int
}
