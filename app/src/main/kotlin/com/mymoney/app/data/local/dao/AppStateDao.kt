package com.mymoney.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.mymoney.app.data.local.entity.AppStateEntity
import kotlinx.coroutines.flow.Flow

@Dao
internal interface AppStateDao {
  @Query("SELECT * FROM app_state WHERE id = 1")
  fun observe(): Flow<AppStateEntity?>

  @Query("SELECT * FROM app_state WHERE id = 1")
  suspend fun get(): AppStateEntity?

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertIfMissing(state: AppStateEntity)

  @Update
  suspend fun update(state: AppStateEntity): Int
}
