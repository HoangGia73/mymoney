package com.mymoney.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.mymoney.app.domain.model.LedgerDirection
import java.time.Instant
import java.util.UUID

@Entity(
  tableName = "ledger_entries",
  foreignKeys = [
    ForeignKey(
      entity = TransactionEntity::class,
      parentColumns = ["id"],
      childColumns = ["transaction_id"],
      onDelete = ForeignKey.CASCADE,
    ),
    ForeignKey(
      entity = AccountEntity::class,
      parentColumns = ["id"],
      childColumns = ["account_id"],
      onDelete = ForeignKey.RESTRICT,
    ),
  ],
  indices = [
    Index(value = ["transaction_id", "account_id"], unique = true),
    Index(value = ["transaction_id", "direction"], unique = true),
    Index(value = ["account_id"]),
  ],
)
internal data class LedgerEntryEntity(
  @PrimaryKey val id: String = UUID.randomUUID().toString(),
  @ColumnInfo(name = "transaction_id") val transactionId: String,
  @ColumnInfo(name = "account_id") val accountId: String,
  val direction: LedgerDirection,
  val amount: Long,
  @ColumnInfo(name = "created_at") val createdAt: Instant,
)
