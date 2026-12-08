package com.mymoney.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.mymoney.app.data.local.entity.OperationTombstoneEntity

@Dao
internal interface OperationTombstoneDao {
  @Query("SELECT * FROM operation_tombstones WHERE operation_id = :operationId")
  suspend fun findById(operationId: String): OperationTombstoneEntity?

  @Insert
  suspend fun insert(tombstone: OperationTombstoneEntity)
}
