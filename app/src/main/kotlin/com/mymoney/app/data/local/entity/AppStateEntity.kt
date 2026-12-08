package com.mymoney.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.Instant

@Entity(tableName = "app_state")
internal data class AppStateEntity(
  @PrimaryKey val id: Int = SINGLETON_ID,
  @ColumnInfo(name = "account_setup_complete") val accountSetupComplete: Boolean,
  @ColumnInfo(name = "updated_at") val updatedAt: Instant,
) {
  companion object {
    const val SINGLETON_ID = 1
  }
}
