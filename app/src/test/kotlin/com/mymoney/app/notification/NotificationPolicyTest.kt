package com.mymoney.app.notification

import com.mymoney.app.domain.finance.FinancialError
import com.mymoney.app.domain.finance.FinancialResult
import com.mymoney.app.domain.finance.PostingReceipt
import com.mymoney.app.model.TransactionType
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.*
import org.junit.Test

// Synthetic test data only.
class NotificationPolicyTest {
  private val id = UUID.randomUUID()
  private val success = FinancialResult.Success(PostingReceipt(id, TransactionType.INCOME, 1000, Instant.EPOCH))

  @Test fun blockedBeforeRawAndParsedStorage() {
    for (secret in listOf("O.T.P", "ＯＴＰ", "xác nhận", "Mã bảo mật", "Ma xac thuc", "Mật khẩu",
        "passcode", "Smart OTP", "Mã PIN", "Security Code", "Mã kích hoạt", "Đăng nhập", "123456")) {
      assertEquals("FILTER_SECURITY", BankParser.blocked("VCB", null, secret))
      assertEquals("FILTER_SECURITY", BankParser.blocked(secret, "Thông báo", null))
      assertEquals("FILTER_SECURITY", BankParser.blocked(null, secret, null))
    }
    assertEquals("FILTER_AD", BankParser.blocked("ưu đãi", null, null))
    assertEquals("FILTER_LENGTH", BankParser.blocked(null, "x".repeat(4097), null))
    assertNull(BankParser.blocked("Thông báo mới", "Đã chuyển tiền", null))
  }

  @Test fun copyRebuildsOnlyStructure() {
    val result = anonymousShape("Tài khoản: 1111111111\n+2,000 VND. Ref TEST.231904.X1 TRAN ABC")
    assertEquals("Tài khoản: 0000000000\n+0,000 VND. Ref XXXX.000000.XX XXXX XXX", result)
    assertFalse(anonymousShape("TÊN GIẢ 9918;X7").contains("GIẢ"))
  }

  @Test fun noSelfLoopAndSourceReasons() {
    assertNull(permittedBank("com.mymoney.app", "com.mymoney.app", true, false))
    assertEquals("SOURCE_PROFILE", sourceRejection("com.VCB", "com.VCB", false, false))
    assertEquals("SOURCE_DELEGATE", sourceRejection("com.VCB", "other", true, false))
    assertEquals("FILTER_SUMMARY", sourceRejection("com.VCB", "com.VCB", true, true))
  }

  @Test fun separateSignedTitlesAndPrivacy() {
    assertTrue(alertTitle(TransactionType.INCOME, 1000, true)!!.startsWith("Đã ghi nhận thu nhập +1"))
    assertTrue(alertTitle(TransactionType.EXPENSE, 1000, true)!!.startsWith("Đã ghi nhận chi tiêu -1"))
    assertTrue(alertTitle(TransactionType.TRANSFER, 1000, true)!!.startsWith("Đã chuyển khoản 1"))
    assertFalse(alertTitle(TransactionType.INCOME, 1000, false)!!.any(Char::isDigit))
    assertNull(alertTitle(TransactionType.ADJUSTMENT, 1000, true))
    assertFalse(AlertOption.BALANCE.initial || AlertOption.LOCK.initial || AlertOption.ENABLED.initial)
  }

  @Test fun failureAndReplayCannotPublish() = runBlocking {
    val alerts = CreateAlerts({ false }) { fail("failure must not publish") }
    val failure = FinancialResult.Failure(FinancialError.INVALID_AMOUNT)
    assertSame(failure, alerts.create(id.toString()) { failure })
    val retry = CreateAlerts({ true }) { fail("replay must not publish") }
    assertSame(success, retry.create(id.toString()) { success })
  }

  @Test fun simultaneousMatchingRetriesEmitOnce() = runBlocking {
    var committed = false
    var calls = 0
    val alerts = CreateAlerts({ committed }) { assertTrue(committed); calls++ }
    List(2) { async { alerts.create(id.toString()) { yield(); committed = true; success } } }.awaitAll()
    assertEquals(1, calls)
  }

  @Test fun permissionOrDeliveryFailurePreservesReceipt() = runBlocking {
    val alerts = CreateAlerts({ false }) { throw SecurityException() }
    assertSame(success, alerts.create(id.toString()) { success })
    val unavailable = CreateAlerts({ error("read failed") }) { fail() }
    assertSame(success, unavailable.create(id.toString()) { success })
  }
}
