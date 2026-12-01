package com.mymoney.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.mymoney.app.data.local.entity.CategoryEntity
import com.mymoney.app.domain.model.CategoryType
import kotlinx.coroutines.flow.Flow

@Dao
internal interface CategoryDao {
  @Query("SELECT * FROM categories WHERE id = :id")
  suspend fun findById(id: String): CategoryEntity?

  @Query("SELECT * FROM categories WHERE type = :type ORDER BY is_active DESC, sort_order, id")
  fun observeByType(type: CategoryType): Flow<List<CategoryEntity>>

  @Insert
  suspend fun insert(category: CategoryEntity)

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertDefaults(categories: List<CategoryEntity>)

  @Update
  suspend fun update(category: CategoryEntity): Int
}
