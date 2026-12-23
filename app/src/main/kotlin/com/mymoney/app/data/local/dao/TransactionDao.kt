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
  val createdAt: Instant,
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

internal data class ReportAmount(val type: TransactionType, val amount: Long)
internal data class ReportRow(val type: TransactionType, val amount: Long, val categoryId: String?, val occurredAt: Instant)

private const val BEFORE = """
  t.occurred_at <= :beforeMillis AND (:beforeId IS NULL OR t.occurred_at < :beforeMillis
    OR t.created_at < :beforeCreated OR (t.created_at = :beforeCreated AND t.id < :beforeId))
"""
private const val ORDER_PAGE = """
  ORDER BY t.occurred_at DESC, t.created_at DESC, t.id DESC LIMIT :limit
"""
private const val RECORDS = """
  SELECT t.id, t.type, t.amount, t.category_id AS categoryId, c.name AS categoryName, c.icon AS categoryIcon,
    e.account_id AS accountId, a.name AS accountName, e.direction,
    dest.account_id AS destinationId, da.name AS destinationName,
    t.occurred_at AS occurredAt, t.note, t.source, t.external_reference AS externalReference,
    t.created_at AS createdAt, t.updated_at AS updatedAt
  FROM transactions t CROSS JOIN ledger_entries e ON e.transaction_id = t.id
    AND (t.type != 'TRANSFER' OR e.direction = 'OUT')
  CROSS JOIN accounts a ON a.id = e.account_id
  LEFT JOIN ledger_entries dest ON t.type = 'TRANSFER' AND dest.transaction_id = t.id AND dest.direction = 'IN'
  LEFT JOIN accounts da ON da.id = dest.account_id
  LEFT JOIN categories c ON c.id = t.category_id
"""

@Dao
internal interface TransactionDao {
  @Query(RECORDS + " WHERE t.amount = :amount AND t.occurred_at BETWEEN :start AND :end AND t.type != 'ADJUSTMENT' ORDER BY t.occurred_at DESC, t.id")
  suspend fun similar(amount: Long, start: Long, end: Long): List<TransactionRecord>

  @Query(RECORDS + " WHERE t.id = :id")
  suspend fun record(id: String): TransactionRecord?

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

  @Query("""
    SELECT t.id, t.type, t.amount, t.occurred_at AS occurredAt, t.created_at AS createdAt,
      t.note, e.direction, a.name AS counterpartyName
    FROM transactions t CROSS JOIN ledger_entries e ON e.transaction_id = t.id AND e.account_id = :accountId
    LEFT JOIN ledger_entries other ON t.type = 'TRANSFER' AND other.transaction_id = t.id AND other.account_id != :accountId
    LEFT JOIN accounts a ON a.id = other.account_id
    WHERE """ + BEFORE + ORDER_PAGE)
  suspend fun accountPage(
    accountId: String, limit: Int, beforeMillis: Long, beforeCreated: Long, beforeId: String?,
  ): List<AccountTransactionRecord>

  @Query("""
    SELECT t.type, t.amount FROM transactions t CROSS JOIN ledger_entries e
      ON e.transaction_id = t.id AND e.account_id = :accountId
    WHERE t.occurred_at >= :start AND t.occurred_at < :end AND t.type IN ('INCOME','EXPENSE')
  """)
  suspend fun accountAmounts(accountId: String, start: Instant, end: Instant): List<ReportAmount>

  @Query("SELECT DISTINCT category_id FROM transactions WHERE category_id IS NOT NULL")
  suspend fun categoryIds(): List<String>

  @Query("SELECT * FROM transactions ORDER BY occurred_at DESC, created_at DESC, id DESC LIMIT 5")
  suspend fun recent(): List<TransactionEntity>

  @Query("""
    SELECT type, amount, category_id AS categoryId, occurred_at AS occurredAt FROM transactions
    WHERE occurred_at BETWEEN :start AND :end AND type IN ('INCOME','EXPENSE')
    ORDER BY occurred_at
  """)
  suspend fun reporting(start: Long, end: Long): List<ReportRow>

  @Query("""
    SELECT type, amount, category_id AS categoryId, occurred_at AS occurredAt FROM transactions
    WHERE id != :excluded AND type IN ('INCOME','EXPENSE') ORDER BY occurred_at
  """)
  suspend fun proposed(excluded: String): List<ReportRow>

  @Query("SELECT COUNT(*) FROM transactions")
  suspend fun countAll(): Int

  @Query("SELECT * FROM transactions ORDER BY occurred_at ASC, created_at ASC, id ASC")
  suspend fun listAllChronological(): List<TransactionEntity>

  @Query(IN_RANGE)
  fun observeInRange(startInclusive: Instant, endExclusive: Instant): Flow<List<TransactionEntity>>

  @Query(IN_RANGE)
  suspend fun listInRange(startInclusive: Instant, endExclusive: Instant): List<TransactionEntity>

  @Query(RECORDS + " WHERE " + BEFORE + """
    AND (:type IS NULL OR t.type = :type)
    AND (:accountId IS NULL OR e.account_id = :accountId OR dest.account_id = :accountId)
    AND (:categoryId IS NULL OR t.category_id = :categoryId)
    AND t.occurred_at >= COALESCE(:startMillis, -9223372036854775808)
    AND (:endMillis IS NULL OR t.occurred_at < :endMillis)
    AND (:search = '' OR t.note LIKE '%' || :search || '%' OR c.name LIKE '%' || :search || '%'
      OR a.name LIKE '%' || :search || '%' OR da.name LIKE '%' || :search || '%')
    """ + ORDER_PAGE)
  fun observeHistory(
    type: String?,
    accountId: String?,
    categoryId: String?,
    startMillis: Long?,
    endMillis: Long?,
    search: String,
    limit: Int = 250,
    beforeMillis: Long = Long.MAX_VALUE,
    beforeCreated: Long = Long.MAX_VALUE,
    beforeId: String? = null,
  ): Flow<List<TransactionRecord>>

  @Query(RECORDS + " WHERE t.id = :id")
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
