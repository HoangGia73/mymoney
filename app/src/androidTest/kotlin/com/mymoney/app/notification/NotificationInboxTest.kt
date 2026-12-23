package com.mymoney.app.notification

import android.app.Notification
import android.content.Intent
import android.os.Process
import android.os.SystemClock
import android.service.notification.StatusBarNotification
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.mymoney.app.FinancialQaActivity
import com.mymoney.app.data.local.database.MyMoneyDatabase
import com.mymoney.app.data.local.seed.DatabaseSeed
import com.mymoney.app.data.repository.FinancialRepository
import com.mymoney.app.domain.finance.FinancialEngine
import com.mymoney.app.domain.finance.FinancialResult
import java.io.File
import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

// Synthetic Test Data. Isolated QA inbox and in-memory financial database only.
class NotificationInboxTest {
  private val instrumentation = InstrumentationRegistry.getInstrumentation()
  private val context = instrumentation.targetContext.applicationContext
  private val file = "phase42-test-inbox"
  private val inbox = NotificationInbox(context, file)
  private val title = "Thông báo VCB"
  private val body = "Số dư TK VCB 1111111111 +2,000 VND lúc 22-12-2026 21:43:55. Số dư 52,000 VND."
  private val now = System.currentTimeMillis()
  private fun add(post: Long, text: String = body, key: String = "one", allow: Boolean = true): List<InboxItem> {
    val parsed = BankParser.parse(Bank.VCB, title, text, null) as Recognition.Recognized
    return inbox.accept(Delivery(Bank.VCB, key, 7, "tag", post, now, true, title, text, null), parsed) { allow }
  }

  @Test fun encryptedDedupReopenAndNoPosting() = runBlocking {
    inbox.clear()
    val db = MyMoneyDatabase.configure(Room.inMemoryDatabaseBuilder(context, MyMoneyDatabase::class.java)).build()
    try {
      val at = Instant.parse("2026-11-01T00:00:00Z")
      DatabaseSeed.apply(db, at)
      val account = checkNotNull(db.accounts().findById(DatabaseSeed.accountId("spending")))
      db.accounts().update(account.copy(openingBalance = 75000L))
      val engine = FinancialEngine(FinancialRepository(db))
      val before = (engine.getBalances() as FinancialResult.Success).value
      assertEquals(75000L, before.totalAssets)
      assertTrue(add(1, allow = false).isEmpty())
      val first = add(1).single()
      assertEquals(first.id, add(1).single().id)
      assertEquals("UPDATED", add(1, body.replace("52,000", "54,000")).first().kind)
      assertEquals("SIMILAR", add(2).first().kind)
      assertEquals(4, add(2, key = "two").size)
      assertEquals(4, add(1).size)
      val reopened = NotificationInbox(context, file).load(now)
      assertEquals(4, reopened.size)
      assertEquals(first.id, reopened.last().id)
      assertFalse(reopened.first().data.toString().contains("1111111111"))
      assertFalse(File(context.noBackupFilesDir, file).readText().contains("amount"))
      assertEquals(before, (engine.getBalances() as FinancialResult.Success).value)
      assertEquals(before.totalAssets, (engine.getTotalAssets() as FinancialResult.Success).value)
      assertEquals(0, db.transactions().countAll())
      assertEquals(0, db.ledger().listTimeline().size)
      assertFalse(db.transactions().hasInvalidLedger())
      db.openHelper.readableDatabase.query("PRAGMA integrity_check").use {
        assertTrue(it.moveToFirst())
        assertEquals("ok", it.getString(0))
      }
      db.openHelper.readableDatabase.query("PRAGMA foreign_key_check").use { assertEquals(0, it.count) }
      assertTrue(inbox.load(now + NotificationInbox.RETENTION).isEmpty())
    } finally {
      db.close()
      inbox.clear()
    }
  }

  @Suppress("DEPRECATION")
  @Test fun androidExtrasAndUntrustedPackage() {
    val n = Notification().apply {
      extras = android.os.Bundle().apply {
        putCharSequence(Notification.EXTRA_TITLE, title)
        putCharSequence(Notification.EXTRA_TEXT, body.take(20) + "…")
        putCharSequence(Notification.EXTRA_BIG_TEXT, body)
      }
    }
    val sbn = StatusBarNotification(Bank.VCB.appId, Bank.VCB.appId, 12, "child", Process.myUid(),
      Process.myPid(), 0, n, Process.myUserHandle(), now)
    val source = AndroidBankSource(context)
    assertFalse(source.verified(Bank.VCB, Process.myUid()))
    val event = checkNotNull(source.extract(Bank.VCB, sbn, now + 5))
    assertEquals(12, event.id)
    assertEquals("child", event.tag)
    assertEquals(sbn.key, event.key)
    assertEquals(now, event.posted)
    assertEquals(now + 5, event.received)
    assertTrue(BankParser.parse(event.bank, event.title, event.text, event.bigText) is Recognition.Recognized)
  }

  @Test fun hostRecovery() {
    val step = InstrumentationRegistry.getArguments().getString("inboxStep")
    assumeTrue(step != null)
    if (step == "prepare") {
      inbox.clear()
      add(42)
      context.openFileOutput("phase42-ready", 0).use { it.write(1); it.fd.sync() }
      SystemClock.sleep(60000)
      fail("Host did not stop the process")
    } else {
      val restored = inbox.load(now).single()
      assertEquals(2000L, restored.amount)
      assertEquals(restored.id, add(42).single().id)
      inbox.clear()
    }
  }

  @Test fun settingsAndPermissionState() {
    val expected = AndroidBankSource(context).granted()
    val intent = Intent(context, FinancialQaActivity::class.java).putExtra("phase383", true)
    ActivityScenario.launch<FinancialQaActivity>(intent).use { scenario ->
      fun awaitText(label: String, click: Boolean = false) {
        val deadline = SystemClock.elapsedRealtime() + 25000
        while (SystemClock.elapsedRealtime() < deadline) {
          var ok = false
          scenario.onActivity { activity ->
            fun scan(n: SemanticsNode) {
              if (ok) return
              if (n.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == label }) {
                ok = !click || n.config.getOrNull(SemanticsActions.OnClick)?.action?.invoke() == true
              }
              if (!ok) n.children.forEach { scan(it) }
            }
            fun visit(v: View) {
              if (v is RootForTest) scan(v.semanticsOwner.rootSemanticsNode)
              else if (v is ViewGroup) for (i in 0 until v.childCount) visit(v.getChildAt(i))
            }
            visit(activity.window.decorView)
          }
          if (ok) return
          SystemClock.sleep(100)
        }
        fail("Missing UI label: $label")
      }
      awaitText("Cài đặt", true)
      awaitText("Tự động ghi nhận giao dịch", true)
      awaitText(if (expected) "Đã cấp quyền đọc thông báo" else "Chưa cấp quyền đọc thông báo")
      awaitText("Đang tắt")
      if (expected && InstrumentationRegistry.getArguments().getString("qaToggle") == "true") {
        awaitText("Thu nhận thông báo", true)
        awaitText("Đang bật")
        awaitText("Thu nhận thông báo", true)
        awaitText("Đang tắt")
      }
    }
  }
}
