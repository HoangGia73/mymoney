package com.mymoney.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.mymoney.app.domain.model.AccountType
import java.time.Instant
import java.util.UUID

@Entity(tableName = "accounts", indices = [Index(value = ["is_active", "sort_order"])])
internal data class AccountEntity(
  @PrimaryKey val id: String = UUID.randomUUID().toString(),
  val name: String,
  val description: String? = null,
  val type: AccountType,
  @ColumnInfo(name = "opening_balance") val openingBalance: Long,
  @ColumnInfo(name = "opening_at") val openingAt: Instant,
  val icon: String,
  val color: Int,
  @ColumnInfo(name = "is_active") val isActive: Boolean = true,
  @ColumnInfo(name = "sort_order") val sortOrder: Int,
  @ColumnInfo(name = "created_at") val createdAt: Instant,
  @ColumnInfo(name = "updated_at") val updatedAt: Instant,
)
