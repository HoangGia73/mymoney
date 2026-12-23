package com.mymoney.app.notification

import java.text.Normalizer
import java.time.DateTimeException
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.util.Locale

internal enum class Bank(val appId: String, val label: String, val certificate: String) {
  TECH("vn.com.techcombank.bb.app", "Techcombank Mobile",
    "5EF167700779833951AF6E67A3D8499B95EBE2816DB140345F9AE7A13E480FEB"),
  VCB("com.VCB", "VCB Digibank",
    "1B0887752B1F4C7ECD8BD61B0620AC2F861F4FD5B765FEC0703DEB1EDBBFC888"),
}

internal enum class Direction { IN, OUT }

internal val Bank.displayName get() = when (this) {
  Bank.TECH -> "Techcombank"
  Bank.VCB -> "Vietcombank"
}

internal fun normalizedAccount(input: String): String? {
  if (input.length > 64) return null
  return input.filterNot { it == ' ' || it == '\u00a0' }.takeIf { digits ->
    digits.length in 6..20 && digits.all { it in '0'..'9' } && digits.any { it != '0' }
  }
}

// These values only live during parsing. Never serialize or log this object.
internal class Movement(
  val account: String, val direction: Direction, val amount: Long, val balance: Long,
  val localTime: LocalDateTime?, val description: String?, val reference: String?,
  val source: String?, val destination: String?,
  val destinationBank: Bank? = null,
) {
  val currency = "VND"
}

internal sealed interface Recognition {
  class Recognized(val movement: Movement) : Recognition
  data object Unrecognized : Recognition
  data object Invalid : Recognition
  data object Ignored : Recognition
}

internal object BankParser {
  const val VERSION = 1
  const val MAX_LENGTH = 4096
  private val spaces = Regex("""[\s\p{Z}]+""")
  private val sensitive = Regex(
    """o[ .-]*t[ .-]*p|one[\s-]*time|password|passcode|mật khẩu|mã pin|đăng nhập|xác (?:thực|minh|nhận)|""" +
      """verification|security code|login|ma (?:pin|xac thuc|xac minh)|mã bảo mật|không thành công|thất bại""",
    RegexOption.IGNORE_CASE,
  )
  private val advertisement = Regex("khuyến mãi|khuyến mại|ưu đãi|chủ thẻ vietcomb|mỗi chuyến bay", RegexOption.IGNORE_CASE)
  private val money = Regex("""(?:0|[1-9][0-9]{0,2}(?:,[0-9]{3})*)""")
  private val techTitle = Regex("""\+ VND ([0-9,]+)""")
  private val techBody = Regex("""Tài khoản: ([0-9]{6,20}) Số dư: VND ([0-9,]+)(?: (.+))?""")
  private val vcbBody = Regex(
    """Số dư TK VCB ([0-9]{6,20}) ([+-])([0-9,]+) VND lúc """ +
      """([0-9]{2}-[0-9]{2}-[0-9]{4} [0-9]{2}:[0-9]{2}:[0-9]{2})\. Số dư ([0-9,]+) VND\.(?: Ref (.+))?""",
  )
  private val time = DateTimeFormatter.ofPattern("dd-MM-uuuu HH:mm:ss", Locale.ROOT)
    .withResolverStyle(ResolverStyle.STRICT)
  private val route = Regex("""CT tu ([0-9]{6,20}) [\p{L} ]{1,100} toi ([0-9]{6,20}) [\p{L} ]{1,100} tai ([\p{L} ]{2,60})$""")
  private val dotted = Regex("""^([A-Z]{2,16}\.[0-9]{4,32}\.[A-Z0-9]{4,64})\. """)
  private val hashed = Regex("""#([A-Z]{2,16}#[A-Z0-9]{8,80}#[0-9]{4}-[0-9]{2}-[0-9]{2}#[0-9]{6})$""")

  // Use the same gate before any diagnostic write, including unsupported formats.
  private val auth = Regex(
    """otp|onetime|password|passcode|matkhau|dangnhap|xacthuc|xacminh|xacnhan|ma(pin|baomat|kichhoat|dangky|xacnhan)|""" +
      """verification|securitycode|authentication|authorize|login|token|cvv|cvc|passkey|accesscode|pin(code)?\d|activationcode|""" +
      """khongchiase|donotshare|khongcungcap|yourcode|smartotp|machuanky|kyduyet|maantoan""",
  )
  private val code = Regex("""(?i)(?:^|[^\p{L}])(?:pin|code|pwd|2fa|mfa|mã|ma|mk)\s*[:=–-]?\s*\d|^\s*\d{4,8}\s*$""")

  fun blocked(title: String?, text: String?, bigText: String?): String? {
    val fields = listOfNotNull(title, text, bigText)
    if (fields.any { it.length > MAX_LENGTH }) return "FILTER_LENGTH"
    val normalized = fields.map { spaces.replace(Normalizer.normalize(it, Normalizer.Form.NFC), " ").trim() }
    val compact = Normalizer.normalize(normalized.joinToString(""), Normalizer.Form.NFKD)
      .lowercase(Locale.ROOT).replace('đ', 'd').filter { it in 'a'..'z' || it.isDigit() }
    if (auth.containsMatchIn(compact) || normalized.any { sensitive.containsMatchIn(it) || code.containsMatchIn(it) })
      return "FILTER_SECURITY"
    if (normalized.any(advertisement::containsMatchIn)) return "FILTER_AD"
    return null
  }

  fun amount(value: String): Long? =
    if (value.length <= 25 && money.matches(value)) value.replace(",", "").toLongOrNull() else null

  fun parse(bank: Bank, title: String?, text: String?, bigText: String?): Recognition {
    val parts = listOf(title, text, bigText)
    if (blocked(title, text, bigText) != null) return Recognition.Ignored
    val (heading, short, expanded) = parts.map {
      spaces.replace(Normalizer.normalize(it.orEmpty(), Normalizer.Form.NFC), " ").trim()
    }
    val body = expanded.ifBlank { short }
    if (bank == Bank.VCB && heading != "Thông báo VCB") return Recognition.Unrecognized
    if (bank == Bank.TECH && !heading.startsWith("+ VND ")) return Recognition.Unrecognized
    if (body.isEmpty() || body.contains('…') || body.contains("...")) return Recognition.Invalid
    if (short.isNotEmpty() && expanded.isNotEmpty() && short != expanded) {
      val prefix = short.removeSuffix("…").removeSuffix("...").trimEnd()
      if (prefix.isEmpty() || !expanded.startsWith(prefix) ||
        (prefix == short && expanded.getOrNull(prefix.length)?.isDigit() == true)
      ) return Recognition.Invalid
    }
    val account: String
    val direction: Direction
    val value: Long
    val balance: Long
    val occurred: LocalDateTime?
    val details: String
    when (bank) {
      Bank.TECH -> {
        val m = techBody.matchEntire(body)?.groupValues ?: return Recognition.Invalid
        value = techTitle.matchEntire(heading)?.groupValues?.get(1)?.let(::amount) ?: return Recognition.Invalid
        account = m[1]
        direction = Direction.IN
        balance = amount(m[2]) ?: return Recognition.Invalid
        occurred = null
        details = m[3]
      }
      Bank.VCB -> {
        if (!body.startsWith("Số dư TK VCB ")) return Recognition.Unrecognized
        val m = vcbBody.matchEntire(body)?.groupValues ?: return Recognition.Invalid
        account = m[1]
        direction = if (m[2] == "+") Direction.IN else Direction.OUT
        value = amount(m[3]) ?: return Recognition.Invalid
        occurred = try {
          LocalDateTime.parse(m[4], time)
        } catch (_: DateTimeException) { return Recognition.Invalid }
        balance = amount(m[5]) ?: return Recognition.Invalid
        details = m[6]
      }
    }
    if (value == 0L || normalizedAccount(account) == null || occurred?.year == 0 ||
      (bank == Bank.TECH && details.firstOrNull()?.isDigit() == true) ||
      details.contains("Số dư") || details.contains("Tài khoản:") ||
      details.contains(" VND") || details.contains("Ref ")
    ) return Recognition.Invalid
    val endpoints = route.find(details)?.groupValues
    if (details.contains("CT tu") && (endpoints == null ||
        details.indexOf("CT tu") != details.lastIndexOf("CT tu"))) return Recognition.Invalid
    val from = endpoints?.get(1)
    val to = endpoints?.get(2)
    val destinationBank = Bank.entries.singleOrNull { it.displayName.equals(endpoints?.get(3), ignoreCase = true) }
    val sameAccount = from == to && direction == Direction.OUT && destinationBank == bank
    if (endpoints != null && (sameAccount || normalizedAccount(from!!) == null || normalizedAccount(to!!) == null ||
        (direction == Direction.IN && destinationBank != null && destinationBank != bank) ||
        (if (direction == Direction.IN) to else from) != account)) {
      return Recognition.Invalid
    }
    val ref = dotted.find(details) ?: hashed.find(details)
    val memo = if (ref == null) details else details.removeRange(ref.range)
    return Recognition.Recognized(Movement(
      account, direction, value, balance, occurred, memo.takeIf { it.isNotBlank() },
      ref?.groupValues?.get(1), from ?: account.takeIf { direction == Direction.OUT },
      to ?: account.takeIf { direction == Direction.IN },
      if (direction == Direction.IN) bank else destinationBank,
    ))
  }
}
