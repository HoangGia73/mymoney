package com.mymoney.app.notification

import android.content.Context
import org.json.JSONObject
import java.util.UUID

// Clipboard output is rebuilt from a small vocabulary. Never substitute merely known account formats.
internal fun anonymousShape(value: String?): String {
  if (value == null) return "—"
  val labels = setOf("Thông", "báo", "VCB", "TK", "Tài", "khoản", "Số", "dư", "VND", "lúc", "Ref", "CT",
    "tu", "toi", "tai", "chuyen", "tien", "TECHCOMBANK")
  return Regex("""[\p{L}\p{M}\p{N}]+|.""", RegexOption.DOT_MATCHES_ALL).findAll(value).joinToString("") {
    val word = it.value
    when {
      word in labels -> word
      word.length == 1 && word.first() in " \n\t\r+-,.:#/*…" -> word
      word.all(Char::isDigit) -> "0".repeat(word.length)
      else -> "X".repeat(word.length)
    }
  }
}

internal class Trace(val json: JSONObject) {
  val id = json.getString("id")
  val received = json.getLong("received")
  val bank = json.optString("bank").takeIf { it.isNotEmpty() }?.let(Bank::valueOf)
  val code = json.getString("code")
  val storage = json.optString("storage")
  val captured = json.has("key")
  val repeated = json.optInt("repeat")
  val count = json.optInt("count", 1)
  val recognized = code == "OK"
  val title = json.optString("title").takeIf { json.has("title") }
  val text = json.optString("text").takeIf { json.has("text") }
  val big = json.optString("big").takeIf { json.has("big") }
  val status get() = when (code) {
    "OK" -> "Đã phân tích thành công"
    "CAPTURED" -> "Đã hứng · Chưa có kết quả phân tích"
    "INVALID" -> "Không nhận diện được · Thiếu, sai hoặc mâu thuẫn dữ liệu"
    "FORMAT" -> "Không nhận diện được · Định dạng chưa hỗ trợ"
    "EMPTY" -> "Không nhận diện được · Android không cung cấp văn bản"
    "PARSER_ERROR" -> "Lỗi phân tích"
    "EXTRAS_ERROR" -> "Không đọc được trường văn bản"
    "QUEUE_FULL" -> "Hàng đợi đầy"
    else -> if (code.startsWith("SOURCE_")) "Không xác minh được nguồn" else "Bị bộ lọc từ chối"
  }
  fun anonymous() = buildString {
    appendLine("My Money 4.2.1 · " + (bank?.appId ?: "—"))
    appendLine("Parser $code · Inbox $storage · lặp $repeated")
    if (captured) {
      appendLine("Title " + anonymousShape(title))
      appendLine("Text " + anonymousShape(text))
      append("BigText " + anonymousShape(big))
    }
  }
}

internal class RawHistory(context: Context, name: String = "bank-diagnostics-v1") {
  private val file = EncryptedRows(context, name)
  fun load(now: Long) = file.load(now).map(::Trace)
  fun delete(id: String?, now: Long) {
    if (id == null) file.clear() else file.save(file.load(now).filterNot { it.getString("id") == id })
  }

  private fun append(record: JSONObject): Trace {
    val old = file.load(record.getLong("received"))
    val prior = if (record.has("fingerprint")) old.firstOrNull {
      it.optString("fingerprint") == record.getString("fingerprint")
    } else null
    if (prior != null) {
      // Never extend retention or duplicate the original payload on callback replay.
      val updated = prior.put("repeat", prior.optInt("repeat") + 1)
        .put("last", record.getLong("received"))
      file.save(listOf(updated) + old.filterNot { it === prior })
      return Trace(updated)
    }
    record.put("id", UUID.randomUUID().toString())
    file.save(listOf(record) + old.take(NotificationInbox.MAX_ITEMS - 1))
    return Trace(record)
  }

  // Rejected secrets only contribute a reason and expiry timestamp. No key, ID or payload.
  fun reject(bank: Bank, now: Long, reason: String) {
    if (!reason.startsWith("FILTER_")) {
      append(JSONObject().put("received", now).put("code", reason).put("bank", bank.name))
      return
    }
    // A daily bucket is sufficient for expiry. Never persist individual filtered callbacks.
    val day = now - now % 86_400_000L
    val bucket = "$reason-$day"
    val old = file.load(now)
    val count = old.find { it.getString("id") == bucket }?.optInt("count") ?: 0
    val counter = JSONObject().put("received", day).put("id", bucket).put("code", reason).put("count", count + 1)
    file.save(listOf(counter) + old.filterNot { it.getString("id") == bucket }.take(NotificationInbox.MAX_ITEMS - 1))
  }

  fun capture(event: Delivery): Trace {
    require(BankParser.blocked(event.title, event.text, event.bigText) == null)
    return append(JSONObject().apply {
      put("received", event.received)
      put("bank", event.bank.name)
      put("code", "CAPTURED")
      put("key", file.token("key", event.key).take(12))
      put("notificationId", event.id)
      put("fingerprint", file.token(event.bank, event.key, event.id, event.tag, event.posted,
        event.title, event.text, event.bigText))
      put("title", event.title)
      put("text", event.text)
      put("big", event.bigText)
    })
  }

  fun finish(trace: Trace, code: String, storage: String) {
    val all = file.load(trace.received)
    all.first { it.getString("id") == trace.id }.put("code", code).put("storage", storage)
    file.save(all)
  }
}

internal class CapturePipeline(
  val history: RawHistory,
  val inbox: NotificationInbox,
  private val parse: (Delivery) -> Recognition = { BankParser.parse(it.bank, it.title, it.text, it.bigText) },
) {
  // All calls on the serial capture worker. The extractor is lazy so a rejected source cannot expose extras.
  fun receive(
    bank: Bank, now: Long, rejection: String?, diagnose: Boolean, saveInbox: Boolean,
    active: () -> Boolean, extract: () -> Delivery, error: (String) -> Unit,
  ): List<InboxItem>? {
    fun <T> diagnostic(block: () -> T): T? {
      if (!diagnose || !active()) return null
      return try { block() } catch (_: Exception) { error("RAW_STORAGE"); null }
    }
    fun reject(reason: String): List<InboxItem>? {
      diagnostic { history.reject(bank, now, reason) }
      if (!reason.startsWith("FILTER_")) error(reason)
      return null
    }
    if ((!diagnose && !saveInbox) || !active()) return null
    if (rejection != null) return reject(rejection)
    val event = try { extract() } catch (_: OversizedField) {
      return reject("FILTER_LENGTH")
    } catch (_: Exception) { return reject("EXTRAS_ERROR") }
    if (event.bank != bank) return reject("SOURCE_PACKAGE")
    BankParser.blocked(event.title, event.text, event.bigText)?.let { return reject(it) }
    val trace = diagnostic { history.capture(event) }
    if (!active()) return null
    val result = try { parse(event) } catch (_: Exception) { null }
    val code = when {
      result == null -> "PARSER_ERROR"
      result is Recognition.Recognized -> "OK"
      listOf(event.title, event.text, event.bigText).all { it.isNullOrBlank() } -> "EMPTY"
      result == Recognition.Invalid -> "INVALID"
      else -> "FORMAT"
    }
    var storage = "SKIPPED"
    var items: List<InboxItem>? = null
    if (result is Recognition.Recognized) {
      storage = "OFF"
      if (saveInbox && active()) {
        storage = "SAVED"
        try {
          items = inbox.accept(event, result, { storage = "DUPLICATE" }, active)
        } catch (_: Exception) {
          storage = "INBOX_STORAGE"
          error(storage)
        }
      }
    } else error(code)
    if (trace != null) diagnostic { history.finish(trace, code, storage) }
    return items
  }
}

internal class OversizedField : Exception()
