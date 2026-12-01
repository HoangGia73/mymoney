package com.mymoney.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.mymoney.app.domain.model.TransactionSource
import com.mymoney.app.model.TransactionType
import java.time.Instant
import java.util.UUID

@Entity(
  tableName = "transactions",
  foreignKeys = [
    ForeignKey(
      entity = CategoryEntity::class,
      parentColumns = ["id"],
      childColumns = ["category_id"],
      onDelete = ForeignKey.RESTRICT,
    ),
  ],
  indices = [
    Index(value = ["category_id"]),
    Index(value = ["occurred_at", "id"]),
    Index(value = ["source", "external_reference"], unique = true),
  ],
)
internal data class TransactionEntity(
  @PrimaryKey val id: String = UUID.randomUUID().toString(),
  val type: TransactionType,
  val amount: Long,
  @ColumnInfo(name = "category_id") val categoryId: String?,
  @ColumnInfo(name = "occurred_at") val occurredAt: Instant,
  val note: String? = null,
  val source: TransactionSource = TransactionSource.MANUAL,
  @ColumnInfo(name = "external_reference") val externalReference: String? = null,
  @ColumnInfo(name = "created_at") val createdAt: Instant,
  @ColumnInfo(name = "updated_at") val updatedAt: Instant,
)
