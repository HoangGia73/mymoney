package com.mymoney.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.mymoney.app.data.local.entity.BankAccountMapping

@Dao
internal interface BankMappingDao {
  @Query("SELECT * FROM bank_account_mappings WHERE wallet_id = :walletId")
  suspend fun find(walletId: String): BankAccountMapping?

  @Query("SELECT * FROM bank_account_mappings")
  suspend fun all(): List<BankAccountMapping>

  @Insert
  suspend fun insert(mapping: BankAccountMapping)

  @Update
  suspend fun update(mapping: BankAccountMapping): Int

  @Query("DELETE FROM bank_account_mappings WHERE wallet_id = :walletId")
  suspend fun remove(walletId: String): Int
}
