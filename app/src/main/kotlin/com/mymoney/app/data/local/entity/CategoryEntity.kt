package com.mymoney.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.mymoney.app.domain.model.CategoryType
import java.time.Instant
import java.util.UUID

@Entity(tableName = "categories", indices = [Index(value = ["type", "is_active", "sort_order"])])
internal data class CategoryEntity(
  @PrimaryKey val id: String = UUID.randomUUID().toString(),
  val name: String,
  val type: CategoryType,
  val icon: String,
  val color: Int,
  @ColumnInfo(name = "is_active") val isActive: Boolean = true,
  @ColumnInfo(name = "sort_order") val sortOrder: Int,
  @ColumnInfo(name = "created_at") val createdAt: Instant,
  @ColumnInfo(name = "updated_at") val updatedAt: Instant,
)
