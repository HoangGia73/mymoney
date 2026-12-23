package com.mymoney.app.notification

import java.time.LocalDateTime
import org.junit.Assert.*
import org.junit.Test

class BankParserTest {
  // Anonymized Phase 4.1 transcription. Visual line wraps removed inside identifiers only.
  private val ref = "XXXXX.0000000000.0000XXXXXX0XX0X0"
  private val memo = "XXXXXX XXX XXXXX XXX chuyen tien.CT tu 1111111111 XXXXXX XXX XXXXX XXX toi " +
    "22222222222222 XXXXXX XXX XXXXX XXX tai TECHCOMBANK"
  private val title = "Thông báo VCB"
  private val tech = "Tài khoản: 22222222222222\nSố dư: VND 740,000\n$ref. $memo"
  private val credit = "Số dư TK VCB 1111111111 +2,000 VND\nlúc 22-12-2026 21:43:55. Số dư 52,000\n" +
    "VND. Ref XXXXXX XXX XXXXX XXX\nchuyen#XXX#0000XXXXXXXX000000000000000000X00X0#0000-00-00#000000"
  private val debit = "Số dư TK VCB 1111111111 -2,000 VND lúc\n22-12-2026 21:44:45. Số dư 50,000 VND. Ref\n$ref. $memo"
  private fun vcb(body: String?, big: String? = null) = BankParser.parse(Bank.VCB, title, body, big)
  private fun read(r: Recognition) = (r as Recognition.Recognized).movement

  @Test fun techIncoming() {
    val m = read(BankParser.parse(Bank.TECH, "+ VND 2,000", null, tech))
    assertEquals(2000L, m.amount)
    assertEquals(740000L, m.balance)
    assertEquals("22222222222222", m.account)
    assertEquals("1111111111", m.source)
    assertEquals(m.account, m.destination)
    assertEquals(ref, m.reference)
    assertEquals(memo, m.description)
    assertEquals(Direction.IN, m.direction)
    assertNull(m.localTime)
  }

  @Test fun vcbCredit() {
    val m = read(vcb(credit))
    assertEquals(2000L, m.amount)
    assertEquals("VND", m.currency)
    assertEquals(52000L, m.balance)
    assertEquals(Direction.IN, m.direction)
    assertNull(m.source)
    assertEquals("1111111111", m.destination)
    assertEquals(LocalDateTime.of(2026, 12, 22, 21, 43, 55), m.localTime)
    assertTrue(m.reference!!.startsWith("XXX#"))
  }

  @Test fun vcbDebit() {
    val m = read(vcb(debit))
    assertEquals(Direction.OUT, m.direction)
    assertEquals(2000L, m.amount)
    assertEquals(50000L, m.balance)
    assertEquals("1111111111", m.source)
    assertEquals("22222222222222", m.destination)
    assertEquals(ref, m.reference)
    assertEquals(45, m.localTime!!.second)
  }

  @Test fun advertisement() {
    assertEquals(Recognition.Ignored, BankParser.parse(Bank.VCB, "CHỦ THẺ VIETCOMB...",
      "Mỗi chuyến bay đều là cơ hội để", null))
  }

  // Synthetic Test Data: negative cases, variants and delivery identities below.
  @Test fun groupingAndOverflow() {
    assertEquals(Long.MAX_VALUE, BankParser.amount("9,223,372,036,854,775,807"))
    listOf("9,223,372,036,854,775,808", "1,23", "0.50", "1.000", "-2", "1 000", "1,00,000", "000").forEach {
      assertNull(BankParser.amount(it))
    }
    listOf("0", "2,00", "9,223,372,036,854,775,808").forEach {
      assertEquals(Recognition.Invalid, vcb(credit.replace("2,000", it)))
    }
  }

  @Test fun invalidTimeAndCurrency() {
    listOf("31-02-2026", "22-13-2026", "22-12-26").forEach {
      assertEquals(Recognition.Invalid, vcb(credit.replace("22-12-2026", it)))
    }
    assertEquals(Recognition.Invalid, vcb(credit.replace("21:43:55", "24:01:01")))
    assertEquals(Recognition.Invalid, vcb(credit.replace("VND", "USD")))
  }

  @Test fun missingTruncatedOrConflicting() {
    assertEquals(Recognition.Invalid, vcb(null))
    assertEquals(Recognition.Invalid, vcb(credit.take(24) + "…"))
    assertEquals(Recognition.Invalid, vcb(credit, debit))
    assertEquals(Recognition.Invalid, vcb(debit.replaceFirst("1111111111", "3333333333")))
    assertEquals(Recognition.Invalid, vcb(credit.replace("1111111111", "***")))
    assertEquals(Recognition.Invalid, vcb(debit + debit))
    assertEquals(Recognition.Invalid, BankParser.parse(Bank.TECH, "+ VND 2,000", "Tài khoản: 1111111111", null))
  }

  @Test fun expandedAndWhitespace() {
    assertEquals(2000L, read(vcb(credit.take(26) + "…", credit)).amount)
    assertEquals(Direction.OUT, read(vcb(debit.replace(" ", " \t\u00a0 "))).direction)
    assertNull(read(vcb(credit.substringBefore(" Ref"))).reference)
    assertEquals(0L, read(vcb(credit.replace("52,000", "0"))).balance)
  }

  @Test fun ignoredSecretsAcrossFields() {
    for (secret in listOf("OTP", "Mã xác thực", "mật khẩu", "Đăng nhập", "Security code")) {
      assertEquals(Recognition.Ignored, vcb(credit, secret))
      assertEquals(Recognition.Ignored, vcb(debit + secret))
      assertEquals(Recognition.Ignored, BankParser.parse(Bank.TECH, secret, tech, null))
    }
  }

  @Test fun unknownFormatsNeverProduceMovements() {
    assertEquals(Recognition.Unrecognized, vcb("Thông báo mới"))
    assertEquals(Recognition.Unrecognized, BankParser.parse(Bank.TECH, "Thông báo", tech, null))
    assertEquals(Recognition.Ignored, vcb("x".repeat(5000)))
  }

  @Test fun callbacksUpdatesRepostsAndDistinctEvents() {
    val prior = listOf(DeliveryIdentity("a", "key", "body"))
    assertEquals(DeliveryKind.REPEATED, classifyDelivery("a", "key", "body", prior))
    assertEquals(DeliveryKind.UPDATED, classifyDelivery("b", "key", "changed", prior))
    assertEquals(DeliveryKind.SIMILAR, classifyDelivery("c", "new", "body", prior))
    assertEquals(DeliveryKind.SIMILAR, classifyDelivery("d", "key", "body", prior))
    assertEquals(DeliveryKind.NEW, classifyDelivery("e", "new", "changed", prior))
  }

  @Test fun rejectOtherAppsDelegatesProfilesAndSummaries() {
    val pkg = Bank.VCB.appId
    assertEquals(Bank.VCB, permittedBank(pkg, pkg, true, false))
    assertNull(permittedBank(pkg, pkg, true, true))
    assertNull(permittedBank(pkg, "delegate", true, false))
    assertNull(permittedBank(pkg, pkg, false, false))
    assertNull(permittedBank("com.vcb", "com.vcb", true, false))
  }
}
