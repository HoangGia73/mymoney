package com.mymoney.app.domain.account

import com.mymoney.app.domain.model.AccountType
import com.mymoney.app.domain.model.LedgerDirection
import com.mymoney.app.model.TransactionType
import java.time.Instant
import java.time.LocalDate

internal sealed interface AccountResult<out T> {
  data class Success<T>(val value: T) : AccountResult<T>
  data class Failure(val error: AccountError) : AccountResult<Nothing>
}

internal enum class AccountError(val messageVi: String) {
  ACCOUNT_NOT_FOUND("Không tìm thấy tài khoản."),
  INVALID_NAME("Tên tài khoản không được để trống."),
  INVALID_OPENING_BALANCE("Số dư ban đầu không được âm."),
  INVALID_OPENING_DATE("Ngày bắt đầu không được ở tương lai."),
  AMOUNT_OVERFLOW("Tổng tài sản vượt giới hạn hỗ trợ."),
  SETUP_ALREADY_COMPLETE("Thiết lập tài khoản đã hoàn tất."),
  ACCOUNT_HAS_HISTORY("Không thể đổi thông tin tài chính sau khi tài khoản đã có lịch sử."),
  DATABASE_HAS_HISTORY("Dữ liệu đã có lịch sử giao dịch nên không thể thiết lập lại số dư."),
  NON_ZERO_BALANCE("Chỉ có thể lưu trữ tài khoản có số dư bằng 0 ₫."),
  DATA_INTEGRITY_ERROR("Dữ liệu tài chính không nhất quán."),
  DATABASE_ERROR("Không thể truy cập cơ sở dữ liệu cục bộ."),
}

internal class AccountRuleViolation(val error: AccountError) : RuntimeException()

internal fun requireAccount(condition: Boolean, error: AccountError) {
  if (!condition) throw AccountRuleViolation(error)
}

internal data class ManagedAccount(
  val id: String,
  val name: String,
  val description: String?,
  val type: AccountType,
  val openingBalance: Long,
  val openingAt: Instant,
  val icon: String,
  val color: Int,
  val isActive: Boolean,
  val sortOrder: Int,
  val balance: Long,
)

internal data class AccountDraft(
  val name: String,
  val description: String?,
  val type: AccountType,
  val openingBalance: Long,
  val openingDate: LocalDate,
  val icon: String,
  val color: Int,
)

internal data class AccountHistoryItem(
  val id: String,
  val type: TransactionType,
  val amount: Long,
  val occurredAt: Instant,
  val note: String?,
  val direction: LedgerDirection,
  val counterpartyName: String? = null,
)

internal data class AccountDetail(
  val account: ManagedAccount,
  val incomeInCycle: Long,
  val expenseInCycle: Long,
  val history: List<AccountHistoryItem>,
  val canEditFinancialFields: Boolean,
)

internal data class WalletSnapshot(val accounts: List<ManagedAccount>, val totalAssets: Long)
