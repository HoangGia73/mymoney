package com.mymoney.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.mymoney.app.data.local.entity.AccountEntity
import kotlinx.coroutines.flow.Flow

private const val ORDERED_ACCOUNTS = "SELECT * FROM accounts ORDER BY is_active DESC, sort_order, id"
private const val ACTIVE_ACCOUNTS = "SELECT * FROM accounts WHERE is_active = 1 ORDER BY sort_order, id"
private const val ARCHIVED_ACCOUNTS = "SELECT * FROM accounts WHERE is_active = 0 ORDER BY sort_order, id"

@Dao
internal interface AccountDao {
  @Query("SELECT * FROM accounts WHERE id = :id")
  suspend fun findById(id: String): AccountEntity?

  @Query("SELECT * FROM accounts WHERE id = :id")
  fun observeById(id: String): Flow<AccountEntity?>

  @Query(ORDERED_ACCOUNTS)
  fun observeAll(): Flow<List<AccountEntity>>

  @Query(ACTIVE_ACCOUNTS)
  fun observeActive(): Flow<List<AccountEntity>>

  @Query(ARCHIVED_ACCOUNTS)
  fun observeArchived(): Flow<List<AccountEntity>>

  @Query(ORDERED_ACCOUNTS)
  suspend fun listAll(): List<AccountEntity>

  @Query(ACTIVE_ACCOUNTS)
  suspend fun listActive(): List<AccountEntity>

  @Query("SELECT COALESCE(MAX(sort_order), -1) FROM accounts")
  suspend fun maxSortOrder(): Int

  @Query("SELECT EXISTS (SELECT 1 FROM accounts WHERE typeof(opening_balance) != 'integer' OR opening_balance < 0)")
  suspend fun hasInvalidOpeningBalance(): Boolean

  @Insert
  suspend fun insert(account: AccountEntity)

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertDefaults(accounts: List<AccountEntity>)

  @Update
  suspend fun update(account: AccountEntity): Int
}
