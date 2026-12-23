package com.mymoney.app.notification

import org.junit.Assert.*
import org.junit.Test

class AccountMappingTest {
  @Test fun normalizeOnlyFormattingSpacesAndPreserveLeadingZeros() {
    assertEquals("0012345678", normalizedAccount(" 0012 3456\u00a078 "))
    assertNotEquals(normalizedAccount("0012345678"), normalizedAccount("12345678"))
    assertEquals("12345678901234567890", normalizedAccount("12345678901234567890"))
    listOf("", "000000", "1234", "12-3456", "12345X6", "••••1234", "１２３４５６", "123456789012345678901")
      .forEach { assertNull(normalizedAccount(it)) }
  }

  @Test fun transferBankComesFromTheRouteAndNeverFromWalletOrder() {
    val prefix = "Số dư TK VCB 0012345678 -2,000 VND lúc 22-12-2026 21:44:45. Số dư 50,000 VND. " +
      "Ref CT tu 0012345678 AAA toi 0022345678 BBB tai "
    fun parse(name: String) = (BankParser.parse(Bank.VCB, "Thông báo VCB", prefix + name, null)
      as Recognition.Recognized).movement
    assertEquals(Bank.TECH, parse("TECHCOMBANK").destinationBank)
    assertEquals(Bank.VCB, parse("Vietcombank").destinationBank)
    assertNull(parse("Unknown").destinationBank)
    assertEquals("0012345678", parse("TECHCOMBANK").source)
  }
}
