package com.mymoney.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.mymoney.app.model.TransactionType
import java.time.Instant

/** Keeps a deleted manual operation id and its original create payload permanently idempotent. */
@Entity(tableName = "operation_tombstones")
internal data class OperationTombstoneEntity(
  @PrimaryKey @ColumnInfo(name = "operation_id") val operationId: String,
  val type: TransactionType,
  val amount: Long,
  @ColumnInfo(name = "category_id") val categoryId: String?,
  @ColumnInfo(name = "occurred_at") val occurredAt: Instant,
  val note: String?,
  @ColumnInfo(name = "account_directions") val accountDirections: String,
  @ColumnInfo(name = "deleted_at") val deletedAt: Instant,
)
