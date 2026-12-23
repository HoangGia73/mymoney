package com.mymoney.app.notification

import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec

// This version owns separate AES and HMAC aliases, independent of Inbox retention and diagnostic files.
internal object AccountVault : LocalKeys("wallet-account-v1") {
  fun identity(bank: Bank, digits: String): String {
    require(normalizedAccount(digits) == digits)
    return token("account-v1", bank.name, digits)
  }

  fun seal(digits: String, context: String): String {
    require(normalizedAccount(digits) == digits)
    return encrypt(digits, context)
  }

  fun encrypt(value: String, context: String): String {
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.ENCRYPT_MODE, key("AES"))
    cipher.updateAAD(context.toByteArray())
    check(cipher.iv.size == 12)
    return "v1." + Base64.getEncoder().encodeToString(cipher.iv + cipher.doFinal(value.toByteArray()))
  }

  fun open(value: String, context: String, bank: Bank, expected: String): String {
    val digits = decrypt(value, context)
    check(identity(bank, digits) == expected)
    return digits
  }

  fun decrypt(value: String, context: String): String {
    require(value.startsWith("v1."))
    val bytes = Base64.getDecoder().decode(value.substring(3))
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.DECRYPT_MODE, key("AES"), GCMParameterSpec(128, bytes, 0, 12))
    cipher.updateAAD(context.toByteArray())
    return String(cipher.doFinal(bytes, 12, bytes.size - 12), Charsets.UTF_8)
  }
}
