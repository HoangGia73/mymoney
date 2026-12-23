package com.mymoney.app.notification

import com.mymoney.app.data.local.entity.ImportState
import org.junit.Assert.*
import org.junit.Test

class BankReviewTest {
  @Test fun timeWindowIncludesEdgesWithoutOverflow() {
    assertTrue(near(0L, 300000L))
    assertTrue(near(300000L, 0L))
    assertFalse(near(300001L, 0L))
    assertFalse(near(-1L, 0L))
    assertFalse(near(Long.MIN_VALUE, Long.MAX_VALUE))
  }

  @Test fun decisionsHaveDistinctVietnameseLabels() {
    assertEquals(ImportState.entries.size, ImportState.entries.map { it.label }.distinct().size)
  }

  @Test fun realShapeDoesNotRequireSymmetricReferences() {
    val route = "CT tu 0001111111 AAA toi 0002222222 BBB tai TECHCOMBANK"
    val out = (BankParser.parse(Bank.VCB, "Thông báo VCB",
      "Số dư TK VCB 0001111111 -10,000 VND lúc 09-12-2026 23:59:59. Số dư 3,000 VND. Ref $route", null)
      as Recognition.Recognized).movement
    val credit = (BankParser.parse(Bank.TECH, "+ VND 10,000",
      "Tài khoản: 0002222222 Số dư: VND 15,000 TEST.00000000.ABCD1234. $route", null)
      as Recognition.Recognized).movement
    assertNull(out.reference)
    assertNotNull(credit.reference)
    assertEquals(out.account, credit.source)
    assertEquals(out.destinationBank, Bank.TECH)
    assertEquals(out.destination, credit.account)
    assertEquals(out.amount, credit.amount)
    assertNull(credit.localTime)
  }
}
