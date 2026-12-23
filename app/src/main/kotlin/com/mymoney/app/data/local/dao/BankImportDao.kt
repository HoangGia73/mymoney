package com.mymoney.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import com.mymoney.app.data.local.entity.BankImport
import com.mymoney.app.data.local.entity.ImportSettings
import com.mymoney.app.data.local.entity.ImportState
import kotlinx.coroutines.flow.Flow

internal class InboxStatus(val id: String, val fingerprint: String, val state: ImportState)

@Dao
internal interface BankImportDao {
  @Insert suspend fun insert(event: BankImport)
  @Update suspend fun update(event: BankImport): Int
  @Query("SELECT * FROM bank_imports WHERE id = :id")
  suspend fun get(id: String): BankImport?
  @Query("SELECT id, fingerprint, state FROM bank_imports WHERE fingerprint IN (:keys)")
  fun statuses(keys: List<String>): Flow<List<InboxStatus>>
  @Query("SELECT * FROM bank_imports WHERE fingerprint = :key")
  suspend fun exact(key: String): BankImport?
  @Query("SELECT * FROM bank_imports WHERE scope = :key AND state != 'PENDING'")
  suspend fun previous(key: String): List<BankImport>
  @Query("SELECT * FROM bank_imports WHERE route = :key")
  suspend fun related(key: String): List<BankImport>
  @Query("SELECT * FROM bank_imports WHERE state = 'PENDING' ORDER BY received DESC, id")
  suspend fun pending(): List<BankImport>
  @Query("SELECT * FROM bank_imports WHERE state != 'PENDING' ORDER BY processed DESC, id LIMIT :limit")
  fun history(limit: Int): Flow<List<BankImport>>
  @Query("SELECT * FROM bank_import_settings WHERE id = 1")
  suspend fun settings(): ImportSettings?
  @Upsert suspend fun save(settings: ImportSettings)
}
