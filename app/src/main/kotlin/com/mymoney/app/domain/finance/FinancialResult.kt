package com.mymoney.app.domain.finance

import com.mymoney.app.model.TransactionType
import java.time.Instant
import java.util.UUID

internal sealed interface FinancialResult<out T> {
  data class Success<T>(val value: T) : FinancialResult<T>
  data class Failure(val error: FinancialError) : FinancialResult<Nothing>
}

internal enum class FinancialError(val messageVi: String) {
  INVALID_AMOUNT("Số tiền giao dịch phải lớn hơn 0 ₫."),
  ACCOUNT_NOT_FOUND("Không tìm thấy tài khoản."),
  ACCOUNT_INACTIVE("Tài khoản đã ngừng hoạt động."),
  INSUFFICIENT_BALANCE("Số tiền vượt số dư khả dụng."),
  SAME_ACCOUNT_TRANSFER("Tài khoản nguồn và đích phải khác nhau."),
  INVALID_CATEGORY("Danh mục không tồn tại hoặc đã ngừng hoạt động."),
  CATEGORY_TYPE_MISMATCH("Danh mục không phù hợp với loại giao dịch."),
  INVALID_TRANSACTION_DATE("Thời điểm giao dịch không hợp lệ."),
  BEFORE_ACCOUNT_OPENING("Thời điểm giao dịch sớm hơn mốc mở sổ."),
  HISTORICAL_NEGATIVE_BALANCE("Giao dịch sẽ làm số dư âm trong lịch sử."),
  DUPLICATE_OPERATION_CONFLICT("Mã thao tác đã được dùng cho nội dung khác."),
  AMOUNT_OVERFLOW("Giá trị tiền vượt giới hạn hỗ trợ."),
  DATA_INTEGRITY_ERROR("Dữ liệu tài chính không nhất quán."),
  DATABASE_ERROR("Không thể truy cập cơ sở dữ liệu cục bộ."),
  UNSUPPORTED_TRANSACTION("Loại hoặc nguồn giao dịch này chưa hỗ trợ chỉnh sửa."),
  STALE_TRANSACTION("Giao dịch đã được thay đổi. Vui lòng tải lại trước khi tiếp tục."),
  ADJUSTMENT_REASON_REQUIRED("Vui lòng nhập lý do điều chỉnh số dư."),
  NO_BALANCE_CHANGE("Số dư thực tế đã khớp với ứng dụng."),
}

internal data class PostingReceipt(
  val operationId: UUID,
  val type: TransactionType,
  val amount: Long,
  val occurredAt: Instant,
)

internal data class EditReceipt(val transactionId: String, val updatedAt: Instant)
internal data class DeleteReceipt(val transactionId: String)
internal data class AdjustmentReceipt(val transactionId: String?, val difference: Long, val resultingBalance: Long)

internal data class BalanceSnapshot(val byAccount: Map<String, Long>, val totalAssets: Long)

internal data class CycleTotals(val income: Long, val expense: Long) {
  val net: Long get() = Math.subtractExact(income, expense)
}

internal class FinancialRuleViolation(val error: FinancialError) : RuntimeException()

internal fun requireFinancial(condition: Boolean, error: FinancialError) {
  if (!condition) throw FinancialRuleViolation(error)
}
