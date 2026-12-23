package com.mymoney.app.notification

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal class Delivery(
  val bank: Bank, val key: String, val id: Int, val tag: String?,
  val posted: Long, val received: Long, val grouped: Boolean,
  val title: String?, val text: String?, val bigText: String?,
)

internal class InboxItem(private val json: JSONObject) {
  val data get() = json
  val id = json.getString("id")
  val received = json.getLong("received")
  val posted = json.getLong("posted")
  val bank = Bank.valueOf(json.getString("bank"))
  val direction = Direction.valueOf(json.getString("direction"))
  val amount = json.getLong("amount")
  val balance = json.getLong("balance")
  val account = json.getString("masked")
  val time = json.optString("time")
  val source = json.optString("fromMasked")
  val destination = json.optString("toMasked")
  val hasReference = json.has("reference")
  val accountToken = json.optString("walletToken").ifEmpty { null }
  val destinationBank = json.optString("destinationBank").takeIf { it.isNotEmpty() }?.let(Bank::valueOf)
  val destinationToken = json.optString("destinationToken").ifEmpty { null }
  val selectedWallet = json.optString("selectedWallet").ifEmpty { null }
  val selectedRevision = json.optString("selectedRevision")
  val kind = json.getString("kind")
  val identity = DeliveryIdentity(json.getString("digest"), json.getString("handle"), json.getString("content"))
}

internal enum class DeliveryKind { NEW, REPEATED, UPDATED, SIMILAR }

internal class DeliveryIdentity(val digest: String, val handle: String, val content: String)

internal fun classifyDelivery(
  digest: String, handle: String, content: String, previous: List<DeliveryIdentity>,
): DeliveryKind = when {
  previous.any { it.digest == digest } -> DeliveryKind.REPEATED
  previous.any { it.content == content } -> DeliveryKind.SIMILAR
  previous.any { it.handle == handle } -> DeliveryKind.UPDATED
  else -> DeliveryKind.NEW
}

// Both files use distinct aliases. Keep the original inbox format and keys across updates.
internal open class LocalKeys(private val name: String) {
  private val store by lazy { KeyStore.getInstance("AndroidKeyStore").apply { load(null) } }
  @Synchronized
  protected fun key(algorithm: String): SecretKey {
    val alias = "$name-$algorithm"
    val existing = store.getKey(alias, null)
    if (existing != null) return existing as SecretKey
    val aes = algorithm == "AES"
    val purposes = if (aes) KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
      else KeyProperties.PURPOSE_SIGN
    val spec = KeyGenParameterSpec.Builder(alias, purposes).apply {
      if (aes) {
        setBlockModes(KeyProperties.BLOCK_MODE_GCM)
        setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
      } else setDigests(KeyProperties.DIGEST_SHA256)
    }
    return KeyGenerator.getInstance(algorithm, "AndroidKeyStore").apply { init(spec.build()) }.generateKey()
  }

  fun token(vararg fields: Any?): String {
    val mac = Mac.getInstance("HmacSHA256").apply { init(key("HmacSHA256")) }
    val input = fields.joinToString("") { it?.toString()?.let { s -> "${s.length}:$s" } ?: "-:" }
    return java.util.Base64.getEncoder().encodeToString(mac.doFinal(input.toByteArray()))
  }
}

internal class EncryptedRows(context: Context, name: String) : LocalKeys(name) {
  private val file = AtomicFile(File(context.noBackupFilesDir, name))

  fun clear() {
    file.delete()
    check(!file.baseFile.exists())
  }

  fun load(now: Long): List<JSONObject> {
    if (!file.baseFile.exists() && !File(file.baseFile.path + ".bak").exists()) return emptyList()
    val bytes = file.readFully()
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.DECRYPT_MODE, key("AES"), GCMParameterSpec(128, bytes, 0, 12))
    val array = JSONArray(String(cipher.doFinal(bytes, 12, bytes.size - 12), Charsets.UTF_8))
    val current = List(array.length()) { array.getJSONObject(it) }
      .filter { it.getLong("received") > now - NotificationInbox.RETENTION }
    if (current.size != array.length()) save(current)
    return current
  }

  fun save(items: List<JSONObject>) {
    if (items.isEmpty()) return clear()
    val data = JSONArray().apply { items.forEach { put(it) } }.toString().toByteArray()
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.ENCRYPT_MODE, key("AES"))
    check(cipher.iv.size == 12)
    val encrypted = cipher.doFinal(data)
    val out = file.startWrite()
    try {
      out.write(cipher.iv)
      out.write(encrypted)
      file.finishWrite(out)
    } catch (failure: Exception) {
      file.failWrite(out)
      throw failure
    }
  }
}

// The serial capture worker persists independent evidence before the bounded inbox can evict anything.
internal class NotificationInbox(
  context: Context, private val name: String = "bank-inbox-v1",
  private val persist: (InboxItem) -> Unit = {},
) {
  private val rows = EncryptedRows(context, name)
  fun clear() = rows.clear()
  fun load(now: Long) = rows.load(now).map(::InboxItem)

  fun number(item: InboxItem, legacyInput: String? = null): String? {
    val token = item.accountToken
    if (token == null) {
      val digits = normalizedAccount(legacyInput ?: return null) ?: return null
      return digits.takeIf { rows.token("account", it) == item.data.getString("account") }
    }
    return AccountVault.open(item.data.getString("sealed"), "inbox:${item.id}:${item.bank}", item.bank, token)
  }

  // Keep explicit choices with the event so expiry, removal and permission revocation also clear them.
  fun select(id: String, wallet: String?, revision: String?, now: Long, legacyInput: String? = null): List<InboxItem> {
    val items = rows.load(now)
    val item = items.single { it.getString("id") == id }
    if (legacyInput != null && !item.has("walletToken")) {
      val old = InboxItem(item)
      item.protectAccount(old.bank, checkNotNull(number(old, legacyInput)))
    }
    item.put("selectedWallet", wallet)
    item.put("selectedRevision", revision)
    persist(InboxItem(item))
    rows.save(items)
    return items.map(::InboxItem)
  }

  private fun JSONObject.protectAccount(bank: Bank, digits: String) {
    put("walletToken", AccountVault.identity(bank, digits))
    put("sealed", AccountVault.seal(digits, "inbox:${getString("id")}:$bank"))
  }

  fun accept(event: Delivery, parsed: Recognition.Recognized, onRepeat: () -> Unit = {}, allowed: () -> Boolean): List<InboxItem> {
    val old = load(event.received)
    val m = parsed.movement
    val handle = rows.token("key", event.bank, event.key, event.id, event.tag)
    val content = rows.token("body", event.bank, m.account, m.direction, m.amount, m.balance, m.localTime,
      m.reference, m.source, m.destination, m.description)
    val digest = rows.token("delivery", handle, event.posted, content)
    val kind = classifyDelivery(digest, handle, content, old.map { it.identity })
    if (kind == DeliveryKind.REPEATED) { onRepeat(); return old }
    val item = InboxItem(JSONObject().apply {
      put("id", UUID.randomUUID().toString())
      put("version", BankParser.VERSION)
      put("importVersion", 1)
      put("memo", m.description?.replace(Regex("""\p{N}+"""), "•")?.take(200))
      put("bank", event.bank.name)
      put("handle", handle)
      put("digest", digest)
      put("content", content)
      put("kind", kind.name)
      put("groupChild", event.grouped)
      put("posted", event.posted)
      put("received", event.received)
      put("direction", m.direction.name)
      put("amount", m.amount)
      put("currency", m.currency)
      put("balance", m.balance)
      put("time", m.localTime?.toString())
      put("masked", m.account.takeLast(4))
      put("account", rows.token("account", m.account))
      protectAccount(event.bank, m.account)
      if (m.destinationBank != null && m.destination != null) {
        put("destinationBank", m.destinationBank.name)
        put("destinationToken", AccountVault.identity(m.destinationBank, m.destination))
      }
      m.source?.let { put("from", rows.token("account", it)); put("fromMasked", it.takeLast(4)) }
      m.destination?.let { put("to", rows.token("account", it)); put("toMasked", it.takeLast(4)) }
      m.reference?.let { put("reference", rows.token("reference", it)) }
    })
    val updated = listOf(item) + old.take(MAX_ITEMS - 1)
    if (!allowed()) return old
    persist(item)
    rows.save(updated.map { it.data })
    return updated
  }

  companion object {
    const val RETENTION = 7L * 24 * 60 * 60 * 1000
    const val MAX_ITEMS = 200
  }
}
