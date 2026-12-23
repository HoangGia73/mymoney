package com.mymoney.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.mymoney.app.notification.Bank

@Entity(
  tableName = "bank_account_mappings",
  foreignKeys = [ForeignKey(
    entity = AccountEntity::class, parentColumns = ["id"], childColumns = ["wallet_id"],
    onDelete = ForeignKey.RESTRICT,
  )],
  indices = [Index(value = ["bank", "account_token"], unique = true)],
)
internal class BankAccountMapping(
  @PrimaryKey @ColumnInfo(name = "wallet_id") val walletId: String,
  val bank: Bank,
  @ColumnInfo(name = "account_token") val token: String,
  @ColumnInfo(name = "encrypted_number") val encryptedNumber: String,
  val enabled: Boolean,
  // A fresh UUID on every change, including unlink followed by relink.
  val revision: String,
  @ColumnInfo(name = "confirmed_at") val confirmedAt: Long,
)
