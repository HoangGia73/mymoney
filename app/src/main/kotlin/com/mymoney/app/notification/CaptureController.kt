package com.mymoney.app.notification

import android.app.Application
import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.service.notification.StatusBarNotification
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class CaptureState(
  val granted: Boolean = false,
  val enabled: Boolean = false,
  val connected: Boolean = false,
  val verified: Set<Bank> = emptySet(),
  val items: List<InboxItem> = emptyList(),
  val warning: String? = null,
  val ready: Boolean = false,
  val diagnostics: Boolean = false,
  val traces: List<Trace> = emptyList(),
  val sources: Map<Bank, String?> = emptyMap(),
  val storageErrors: Int = 0,
  val callbacks: Map<Bank, Int> = emptyMap(),
  val lastCallback: Long? = null,
  val lastError: String? = null,
)

internal interface InboxAccess {
  suspend fun accountNumber(id: String, legacyInput: String? = null): String?
  suspend fun selectWallet(id: String, wallet: String?, revision: String?, legacyInput: String? = null): Boolean
}

internal class CaptureController private constructor(context: Application) : InboxAccess {
  private val source = AndroidBankSource(context)
  private val imports by lazy { BankImports.local(context) }
  private val inbox = NotificationInbox(context) { item ->
    // NotificationInbox and RawHistory share a synchronous serial IO worker. Never block the listener thread.
    kotlinx.coroutines.runBlocking { imports.stage(item) }
  }
  private val history = RawHistory(context)
  private val pipeline = CapturePipeline(history, inbox)
  private val settings by lazy { context.getSharedPreferences("bank_capture", Context.MODE_PRIVATE) }
  private val serial = Dispatchers.IO.limitedParallelism(1)
  private val worker = CoroutineScope(SupervisorJob() + serial)
  private val mutable = MutableStateFlow(CaptureState())
  val state = mutable.asStateFlow()
  private val generation = AtomicLong()
  private val pending = AtomicInteger()
  @Volatile private var connected = false
  @Volatile private var paused = false
  private var lastRebind = -60_000L

  init {
    refresh()
    worker.launch {
      while (true) {
        delay(60_000)
        if (state.value.run { items.isNotEmpty() || enabled || diagnostics || traces.isNotEmpty() || storageErrors > 0 }) refresh()
      }
    }
  }

  private fun submit(action: () -> Unit) {
    worker.launch {
      try {
        action()
      } catch (cancelled: CancellationException) {
        throw cancelled
      } catch (_: Exception) {
        failure("CAPTURE_ERROR")
      }
    }
  }

  fun connection(isConnected: Boolean) {
    connected = isConnected
    if (!isConnected) generation.incrementAndGet()
    refresh()
  }

  fun refresh() = submit { sync() }

  override suspend fun accountNumber(id: String, legacyInput: String?): String? = withContext(serial) {
    try {
      if (!source.granted()) return@withContext null
      val row = inbox.load(System.currentTimeMillis()).singleOrNull { it.id == id } ?: return@withContext null
      inbox.number(row, legacyInput)
    } catch (_: Exception) { null }
  }

  override suspend fun selectWallet(id: String, wallet: String?, revision: String?, legacyInput: String?) =
    withContext(serial) {
      try {
        if (!source.granted()) return@withContext false
        val items = inbox.select(id, wallet, revision, System.currentTimeMillis(), legacyInput)
        mutable.value = state.value.copy(items = items)
        true
      } catch (_: Exception) { false }
    }

  @Suppress("UseKtx")
  fun toggle(enable: Boolean, diagnostics: Boolean = false) {
    generation.incrementAndGet()
    paused = true
    submit {
      val key = if (diagnostics) "diagnostics" else "enabled"
      if (!settings.edit().putBoolean(key, enable && source.granted()).commit()) {
        failure("SETTINGS_STORAGE")
        return@submit
      }
      paused = false
      sync()
    }
  }

  fun clear() {
    generation.incrementAndGet()
    submit {
      try {
        inbox.clear()
        mutable.value = state.value.copy(items = emptyList(), warning = null)
      } catch (_: Exception) { failure("INBOX_STORAGE") }
    }
  }

  fun removeTrace(id: String?) {
    generation.incrementAndGet()
    submit {
      try {
        history.delete(id, System.currentTimeMillis())
        mutable.value = state.value.copy(traces = history.load(System.currentTimeMillis()),
          callbacks = if (id == null) emptyMap() else state.value.callbacks,
          lastCallback = if (id == null) null else state.value.lastCallback,
          lastError = null, storageErrors = if (id == null) 0 else state.value.storageErrors, warning = null)
      } catch (_: Exception) { failure("RAW_STORAGE") }
    }
  }

  @Suppress("UseKtx")
  private fun sync() {
    val granted = source.granted()
    val enabled = settings.getBoolean("enabled", false)
    val diagnostics = settings.getBoolean("diagnostics", false)
    if (!granted) {
      generation.incrementAndGet()
      paused = true
      mutable.value = CaptureState(connected = connected, ready = true)
      if ((enabled || diagnostics) && !settings.edit().clear().commit()) failure("SETTINGS_STORAGE")
      try { history.delete(null, 0) } catch (_: Exception) { failure("RAW_STORAGE") }
      try { inbox.clear() } catch (_: Exception) { failure("INBOX_STORAGE") }
      return
    }
    val sources = Bank.entries.associateWith { source.failure(it) }
    mutable.value = state.value.copy(
      ready = true, granted = true, enabled = enabled && !paused, diagnostics = diagnostics && !paused,
      connected = connected, sources = sources, verified = sources.filterValues { it == null }.keys,
    )
    val now = System.currentTimeMillis()
    try {
      val items = inbox.load(now)
      if (!settings.getBoolean("legacyReviewed", false)) {
        kotlinx.coroutines.runBlocking { imports.adoptLegacy(items) }
        if (!settings.edit().putBoolean("legacyReviewed", true).commit()) failure("SETTINGS_STORAGE")
      }
      mutable.value = state.value.copy(items = items)
    }
    catch (_: Exception) { failure("INBOX_STORAGE") }
    refreshHistory(now)
    if ((enabled || diagnostics) && !connected && SystemClock.elapsedRealtime() - lastRebind >= 60_000) {
      lastRebind = SystemClock.elapsedRealtime()
      source.reconnect()
    }
  }

  private fun refreshHistory(now: Long) {
    try { mutable.value = state.value.copy(traces = history.load(now)) }
    catch (_: Exception) { failure("RAW_STORAGE") }
  }

  fun enqueue(bank: Bank, sbn: StatusBarNotification, rejection: String?) {
    if (paused || !connected || state.value.run { ready && !enabled && !diagnostics }) return
    val epoch = generation.get()
    val now = System.currentTimeMillis()
    val full = pending.incrementAndGet() > 32
    if (full) pending.decrementAndGet()
    val notification = if (full || rejection != null) null else sbn
    submit {
      try {
        fun active() = !paused && connected && generation.get() == epoch &&
          (state.value.enabled || state.value.diagnostics) && source.granted()
        if (!active()) {
          if (!source.granted()) sync()
          return@submit
        }
        if (state.value.diagnostics) {
          val counts = state.value.callbacks
          mutable.value = state.value.copy(callbacks = counts + (bank to ((counts[bank] ?: 0) + 1)), lastCallback = now)
        }
        val uid = if (Build.VERSION.SDK_INT >= 29) notification?.uid else null
        val reason = rejection ?: if (full) "QUEUE_FULL" else source.failure(bank, uid)
        val rows = pipeline.receive(bank, now, reason, state.value.diagnostics, state.value.enabled, ::active,
          { source.extract(bank, checkNotNull(notification), now) }, ::failure)
        if (!active()) return@submit sync()
        if (rows != null) mutable.value = state.value.copy(items = rows, warning = null)
        if (state.value.diagnostics) refreshHistory(now)
      } finally {
        if (!full) pending.decrementAndGet()
      }
    }
  }

  private fun failure(code: String) {
    val message = when (code) {
      "INVALID" -> "Thiếu dữ liệu hoặc các trường không khớp."
      "FORMAT", "EMPTY" -> "Chưa hỗ trợ định dạng hoặc không có văn bản."
      "QUEUE_FULL" -> "Quá nhiều thông báo. Có thể thiếu dữ liệu."
      "RAW_STORAGE", "INBOX_STORAGE", "SETTINGS_STORAGE" -> "Lỗi lưu trữ. Vui lòng kiểm tra lại."
      else -> if (code.startsWith("SOURCE_")) "Không xác minh được nguồn ngân hàng."
        else "Không thể xử lý thông báo. Vui lòng kiểm tra lại."
    }
    mutable.value = state.value.copy(warning = message, lastError = code,
      storageErrors = state.value.storageErrors + if (code.endsWith("_STORAGE")) 1 else 0)
  }

  companion object {
    @Volatile private var instance: CaptureController? = null
    fun get(context: Context): CaptureController = instance ?: synchronized(this) {
      instance ?: CaptureController(context.applicationContext as Application).also { instance = it }
    }
  }
}
