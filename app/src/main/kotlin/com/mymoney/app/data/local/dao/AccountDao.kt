package com.mymoney.app.data.local.dao

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.mymoney.app.data.local.entity.AccountEntity
import kotlinx.coroutines.flow.Flow

internal data class AccountBalance(@ColumnInfo(name = "account_id") val accountId: String, val balance: Long)

private const val BALANCES = """
  SELECT a.id AS account_id, (
    SELECT SUM(delta) FROM (
      SELECT a.opening_balance AS delta
      UNION ALL
      SELECT CASE e.direction WHEN 'IN' THEN e.amount ELSE -e.amount END
      FROM ledger_entries AS e WHERE e.account_id = a.id
    )
  ) AS balance
  FROM accounts AS a
"""

@Dao
internal interface AccountDao {
  @Query("SELECT * FROM accounts WHERE id = :id")
  suspend fun findById(id: String): AccountEntity?

  @Query("SELECT * FROM accounts ORDER BY is_active DESC, sort_order, id")
  fun observeAll(): Flow<List<AccountEntity>>

  @Query(BALANCES + " WHERE a.id = :id")
  suspend fun findBalance(id: String): AccountBalance?

  @Query(BALANCES + " ORDER BY a.is_active DESC, a.sort_order, a.id")
  fun observeBalances(): Flow<List<AccountBalance>>

  @Insert
  suspend fun insert(account: AccountEntity)

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertDefaults(accounts: List<AccountEntity>)

  @Update
  suspend fun update(account: AccountEntity): Int
}
