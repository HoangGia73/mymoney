package com.mymoney.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

internal enum class ImportState { PENDING, POSTED, LINKED, REJECTED, PAIRED, LATE }

// Historical IDs deliberately survive ledger deletion. The original evidence is immutable after a decision.
@Entity(tableName = "bank_imports", indices = [
  Index(value = ["fingerprint"], unique = true), Index(value = ["route"]), Index(value = ["scope"]),
  Index(value = ["state", "received"]), Index(value = ["transactionId"]),
])
internal data class BankImport(
  @PrimaryKey val id: String,
  val fingerprint: String,
  val route: String?,
  val scope: String,
  val received: Long,
  val evidence: String,
  val legacy: Boolean,
  val state: ImportState = ImportState.PENDING,
  val processed: Long? = null,
  val transactionId: String? = null,
  val partner: String? = null,
  val wallet: String? = null,
  val destination: String? = null,
  val decision: String? = null,
)

@Entity(tableName = "bank_import_settings")
internal data class ImportSettings(@PrimaryKey val id: Int = 1, val start: Long)
