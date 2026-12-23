package com.mymoney.app.notification

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import com.mymoney.app.MainActivity
import com.mymoney.app.R
import com.mymoney.app.data.repository.TransactionRepository
import com.mymoney.app.domain.finance.FinancialEngine
import com.mymoney.app.domain.finance.FinancialResult
import com.mymoney.app.domain.finance.PostingReceipt
import com.mymoney.app.domain.transaction.TransactionManagementUseCase
import com.mymoney.app.model.TransactionType
import com.mymoney.app.model.asVnd
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal enum class AlertOption(val label: String, val initial: Boolean = false) {
  ENABLED("Thông báo giao dịch"),
  INCOME("Khi có thu nhập", true),
  EXPENSE("Khi có chi tiêu", true),
  TRANSFER("Khi chuyển khoản nội bộ", true),
  BALANCE("Hiển thị số dư trong thông báo"),
  LOCK("Hiển thị nội dung tài chính trên màn hình khóa"),
}

internal fun alertPrefs(context: Context) = context.getSharedPreferences("posting_alerts", Context.MODE_PRIVATE)
internal fun Context.option(option: AlertOption) = alertPrefs(this).getBoolean(option.name, option.initial)
internal fun Context.canNotify(): Boolean =
  (Build.VERSION.SDK_INT < 33 || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
    getSystemService(NotificationManager::class.java).areNotificationsEnabled()

internal fun alertTitle(type: TransactionType, amount: Long, visible: Boolean): String? {
  val money = if (visible) amount.asVnd() else "••••••"
  return when (type) {
    TransactionType.INCOME -> "Đã ghi nhận thu nhập +$money"
    TransactionType.EXPENSE -> "Đã ghi nhận chi tiêu -$money"
    TransactionType.TRANSFER -> "Đã chuyển khoản $money"
    TransactionType.ADJUSTMENT -> null
  }
}

internal const val OPEN_TRANSACTION = "com.mymoney.app.OPEN_TRANSACTION"
internal fun Intent.transactionTarget(): String? {
  if (action != OPEN_TRANSACTION || data?.scheme != "mymoney" || data?.host != "transaction") return null
  val id = data?.lastPathSegment ?: return null
  return runCatching { UUID.fromString(id).toString() }.getOrNull()?.takeIf { it == id }
}

// The Engine returns the same receipt on retry. Serialize only competing creates for the same ID.
// The persisted header is the replay guard across process restarts, including permission changes.
internal class CreateAlerts(
  private val exists: suspend (String) -> Boolean,
  private val publish: suspend (PostingReceipt) -> Unit,
) {
  suspend fun create(id: String, commit: suspend () -> FinancialResult<PostingReceipt>): FinancialResult<PostingReceipt> {
    val canonical = runCatching { UUID.fromString(id).toString() }.getOrNull() ?: return commit()
    return locks[canonical.hashCode() and 31].withLock {
      val isNew = try { !exists(canonical) } catch (cancelled: CancellationException) {
        throw cancelled
      } catch (_: Exception) { false }
      val result = commit()
      if (isNew && result is FinancialResult.Success && result.value.operationId.toString() == canonical &&
        result.value.type != TransactionType.ADJUSTMENT) {
        try { publish(result.value) } catch (cancelled: CancellationException) {
          throw cancelled
        } catch (_: Exception) {
          // Delivery is best effort. Never turn a committed operation into a failed save.
        }
      }
      result
    }
  }

  companion object { private val locks = Array(32) { Mutex() } }
}

internal class PostingAlerts(
  private val context: Context,
  private val useCase: TransactionManagementUseCase,
  private val engine: FinancialEngine,
) {
  fun hook(repository: TransactionRepository) = CreateAlerts({ repository.detail(it) != null }, ::publish)

  suspend fun publish(receipt: PostingReceipt) = withContext(Dispatchers.IO) {
    val type = receipt.type
    if (type == TransactionType.ADJUSTMENT || !context.option(AlertOption.ENABLED) ||
      !context.option(AlertOption.valueOf(type.name)) || !context.canNotify()) return@withContext
    val id = receipt.operationId.toString()
    val item = (useCase.observeDetail(id).first() as? FinancialResult.Success)?.value ?: return@withContext
    if (item.type != type || item.amount != receipt.amount) return@withContext
    val visible = context.getSharedPreferences("appearance", Context.MODE_PRIVATE).getBoolean("balances_visible", true)
    val title = alertTitle(type, receipt.amount, visible) ?: return@withContext
    val message = if (!visible) "Mở My Money để xem chi tiết" else if (type == TransactionType.TRANSFER) {
      item.accountName + " → " + (item.destinationName ?: return@withContext)
    } else {
      val balance = if (context.option(AlertOption.BALANCE))
        (engine.getBalance(item.accountId) as? FinancialResult.Success)?.value else null
      listOfNotNull(item.accountName, item.note?.takeIf { it.isNotBlank() } ?: item.categoryName,
        balance?.let { "Số dư " + it.asVnd() }).joinToString(" · ")
    }
    val channel = "posting." + type.name
    val manager = context.getSystemService(NotificationManager::class.java)
    manager.createNotificationChannel(NotificationChannel(channel, AlertOption.valueOf(type.name).label,
      NotificationManager.IMPORTANCE_DEFAULT))
    val open = Intent(context, MainActivity::class.java).apply {
      action = OPEN_TRANSACTION
      data = Uri.parse("mymoney://transaction/$id")
      flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
    }
    val click = PendingIntent.getActivity(context, 0, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    fun builder() = Notification.Builder(context, channel).setSmallIcon(R.drawable.ic_posting)
      .setContentIntent(click).setAutoCancel(true).setOnlyAlertOnce(true)
    val notification = builder().setContentTitle(title).setContentText(message)
      .setStyle(Notification.BigTextStyle().bigText(message))
    if (context.option(AlertOption.LOCK) && visible) notification.setVisibility(Notification.VISIBILITY_PUBLIC)
    else notification.setVisibility(Notification.VISIBILITY_SECRET)
      .setPublicVersion(builder().setContentTitle("My Money").setContentText("Đã lưu giao dịch").build())
    if (Build.VERSION.SDK_INT >= 33 &&
      context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return@withContext
    manager.notify(id, 1, notification.build())
  }
}
