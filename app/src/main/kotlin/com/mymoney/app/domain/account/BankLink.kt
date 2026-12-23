package com.mymoney.app.domain.account

import com.mymoney.app.notification.Bank

// Never include the submitted number in generated toString(), navigation or saved state.
internal class BankLinkChange(
  val expectedRevision: String?,
  val bank: Bank?,
  val number: String? = null,
  val enabled: Boolean = false,
)

internal class BankLink(
  val bank: Bank,
  val token: String,
  val lastFour: String?,
  val enabled: Boolean,
  val revision: String,
) {
  val status get() = when {
    lastFour == null -> "Cần xác nhận"
    enabled -> "Đã liên kết"
    else -> "Đã tắt thu nhận"
  }
}

internal class BankWallet(val id: String, val name: String, val active: Boolean, val link: BankLink?) {
  val eligible get() = active && (link == null || (link.enabled && link.lastFour != null))
}
