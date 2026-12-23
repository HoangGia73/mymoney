package com.mymoney.app.notification

import android.app.Notification
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import java.security.MessageDigest

internal fun sourceRejection(pkg: String, poster: String, sameUser: Boolean, summary: Boolean): String? = when {
  pkg != poster -> "SOURCE_DELEGATE"
  !sameUser -> "SOURCE_PROFILE"
  summary -> "FILTER_SUMMARY"
  else -> null
}

internal fun permittedBank(
  pkg: String, poster: String, sameUser: Boolean, summary: Boolean,
): Bank? = if (sourceRejection(pkg, poster, sameUser, summary) != null) null else Bank.entries.find { it.appId == pkg }

internal class AndroidBankSource(private val context: Context) {
  private val component = ComponentName(context, BankNotificationListener::class.java)

  fun granted(): Boolean = if (Build.VERSION.SDK_INT >= 27) {
    context.getSystemService(NotificationManager::class.java).isNotificationListenerAccessGranted(component)
  } else NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

  fun reconnect() = NotificationListenerService.requestRebind(component)

  fun verified(bank: Bank, uid: Int? = null) = failure(bank, uid) == null

  @Suppress("DEPRECATION")
  fun failure(bank: Bank, uid: Int? = null): String? = try {
    val pm = context.packageManager
    val pkg = bank.appId
    val expected = bank.certificate.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    if (uid != null && pm.getPackageUid(pkg, 0) != uid) "SOURCE_UID"
    else if (if (Build.VERSION.SDK_INT >= 28) {
      pm.hasSigningCertificate(pkg, expected, PackageManager.CERT_INPUT_SHA256)
    } else {
      val signer = pm.getPackageInfo(pkg, PackageManager.GET_SIGNATURES).signatures?.singleOrNull()
      signer != null && MessageDigest.getInstance("SHA-256").digest(signer.toByteArray()).contentEquals(expected)
    }) null else "SOURCE_CERT"
  } catch (_: PackageManager.NameNotFoundException) {
    "SOURCE_MISSING"
  } catch (_: SecurityException) {
    "SOURCE_DENIED"
  } catch (_: RuntimeException) {
    "SOURCE_ERROR"
  }

  // Called only on the inbox worker after checking the package, user, UID and signing certificate.
  fun extract(bank: Bank, sbn: StatusBarNotification, received: Long): Delivery {
    val extras = sbn.notification.extras
    fun field(name: String): String? = extras?.getCharSequence(name)?.let {
      if (it.length > BankParser.MAX_LENGTH) throw OversizedField()
      it.toString()
    }
    return Delivery(bank, sbn.key, sbn.id, sbn.tag, sbn.postTime, received, sbn.isGroup,
      field(Notification.EXTRA_TITLE), field(Notification.EXTRA_TEXT), field(Notification.EXTRA_BIG_TEXT))
  }
}

class BankNotificationListener : NotificationListenerService() {
  private val capture by lazy { CaptureController.get(applicationContext) }
  private var active = false

  override fun onListenerConnected() {
    active = true
    capture.connection(true)
  }

  override fun onListenerDisconnected() {
    disconnect()
  }

  override fun onDestroy() {
    disconnect()
    super.onDestroy()
  }

  private fun disconnect() {
    if (active) capture.connection(false)
    active = false
  }

  override fun onNotificationPosted(sbn: StatusBarNotification) {
    if (!active) return
    val pkg = sbn.packageName
    if (pkg == packageName) return
    val bank = Bank.entries.firstOrNull { it.appId == pkg } ?: return
    val poster = if (Build.VERSION.SDK_INT >= 29) sbn.opPkg.orEmpty() else pkg
    val rejection = sourceRejection(pkg, poster, sbn.user == Process.myUserHandle(),
      sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0)
    capture.enqueue(bank, sbn, rejection)
  }
}
