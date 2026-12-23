package com.mymoney.app.notification

import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.mymoney.app.data.local.database.MyMoneyDatabase
import com.mymoney.app.data.local.seed.DatabaseSeed
import com.mymoney.app.data.repository.FinancialRepository
import com.mymoney.app.data.repository.TransactionRepository
import com.mymoney.app.domain.finance.FinancialEngine
import com.mymoney.app.domain.finance.FinancialResult
import com.mymoney.app.domain.model.CategoryType
import com.mymoney.app.domain.transaction.TransactionDraft
import com.mymoney.app.domain.transaction.TransactionManagementUseCase
import com.mymoney.app.model.TransactionType
import com.mymoney.app.ui.transaction.TransactionEditorViewModel
import java.io.File
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.cancelChildren
import org.junit.Assert.*
import org.junit.Test

// Synthetic Test Data. No production database or real bank application used.
class CaptureAndAlertsTest {
  private val context = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
  private val now = System.currentTimeMillis()
  private val name = "qa421-diagnostics"
  private val raw = RawHistory(context, name)
  private val inbox = NotificationInbox(context, "qa421-inbox")
  private val pipeline = CapturePipeline(raw, inbox)
  private val sample = "Số dư TK VCB 1111111111 +2,000 VND lúc 22-12-2026 21:43:55. Số dư 52,000 VND."
  private fun event(body: String) = Delivery(Bank.VCB, "private-key", 19, "private-tag", now, now, false,
    "Thông báo VCB", body, null)

  @Test fun rawBeforeParserAndNoPosting() = runBlocking {
    val db = MyMoneyDatabase.configure(Room.inMemoryDatabaseBuilder(context, MyMoneyDatabase::class.java)).build()
    try {
      DatabaseSeed.apply(db, Instant.EPOCH)
      val engine = FinancialEngine(FinancialRepository(db))
      val before = engine.getBalances()
      raw.delete(null, now)
      inbox.clear()
      val unsupported = "Định dạng thử nghiệm 1111111111"
      val first = CapturePipeline(raw, inbox) {
        assertEquals("CAPTURED", RawHistory(context, name).load(now).single().code)
        error("synthetic parser failure")
      }
      first.receive(Bank.VCB, now, null, true, true, { true }, { event(unsupported) }, {})
      val row = raw.load(now).single()
      assertEquals("PARSER_ERROR", row.code)
      assertEquals(unsupported, row.text)
      assertFalse(row.anonymous().contains("1111111111"))
      assertFalse(row.json.toString().contains("private-"))
      assertFalse(File(context.noBackupFilesDir, name).readText().contains(unsupported))
      pipeline.receive(Bank.VCB, now, null, true, true, { true }, { event(unsupported) }, {})
      assertEquals("FORMAT", raw.load(now).single().code)
      assertEquals(1, raw.load(now).single().repeated)
      pipeline.receive(Bank.VCB, now, null, true, false, { true }, { event(sample) }, {})
      assertEquals("OFF", raw.load(now).first().storage)
      assertTrue(inbox.load(now).isEmpty())
      repeat(2) { pipeline.receive(Bank.VCB, now, null, true, true, { true }, { event(sample) }, {}) }
      assertEquals("DUPLICATE", raw.load(now).first().storage)
      assertEquals(1, inbox.load(now).size)
      assertEquals(2, raw.load(now).size)
      raw.delete(row.id, now)
      assertEquals(1, raw.load(now).size)
      assertTrue(raw.load(now + NotificationInbox.RETENTION).isEmpty())
      assertEquals(before, engine.getBalances())
      assertEquals(0, db.transactions().countAll())
      assertTrue(db.ledger().listTimeline().isEmpty())
    } finally { raw.delete(null, now); inbox.clear(); db.close() }
  }

  @Test fun rejectionNeverExtractsUnknownSourceOrStoresSecrets() {
    raw.delete(null, now)
    try {
      pipeline.receive(Bank.VCB, now, "SOURCE_CERT", true, true, { true }, { throw AssertionError() }, {})
      assertEquals("SOURCE_CERT", raw.load(now).single().code)
      for (s in listOf("Mã OTP 555555", "Mật khẩu ABCXYZ", "ưu đãi 555555")) {
        pipeline.receive(Bank.VCB, now, null, true, true, { true }, { event(s) }, {})
      }
      assertEquals(3, raw.load(now).size)
      assertEquals(4, raw.load(now).sumOf { it.count })
      assertTrue(raw.load(now).all { !it.captured && it.title == null && it.text == null && it.big == null })
      assertTrue(raw.load(now).take(2).all { it.bank == null && it.code.startsWith("FILTER_") })
      assertTrue(raw.load(now).none { it.json.toString().contains("555555") })
    } finally { raw.delete(null, now) }
  }

  @Test fun storageFailuresStayIsolated() {
    val errors = mutableListOf<String>()
    try {
      raw.delete(null, now)
      inbox.clear()
      File(context.noBackupFilesDir, name).writeBytes(byteArrayOf(0))
      pipeline.receive(Bank.VCB, now, null, true, true, { true }, { event(sample) }, { errors.add(it) })
      assertEquals(listOf("RAW_STORAGE"), errors)
      assertEquals(1, inbox.load(now).size)
      raw.delete(null, now)
      File(context.noBackupFilesDir, "qa421-inbox").writeBytes(byteArrayOf(0))
      pipeline.receive(Bank.VCB, now, null, true, true, { true }, { event(sample) }, { errors.add(it) })
      assertEquals("INBOX_STORAGE", raw.load(now).single().storage)
      assertTrue(raw.load(now).single().captured)
    } finally { raw.delete(null, now); inbox.clear() }
  }

  @Test fun transactionNotifications() = runBlocking {
    val expected = InstrumentationRegistry.getArguments().getString("alertsAllowed")?.toBoolean() ?: context.canNotify()
    assertEquals(expected, context.canNotify())
    val db = MyMoneyDatabase.configure(Room.inMemoryDatabaseBuilder(context, MyMoneyDatabase::class.java)).build()
    val manager = context.getSystemService(NotificationManager::class.java)
    val prefs = alertPrefs(context)
    val saved = prefs.all.toMap()
    val ids = List(4) { UUID.randomUUID().toString() }
    fun active() = manager.activeNotifications.filter { it.tag in ids }
    try {
      prefs.edit().clear().putBoolean("ENABLED", true).putBoolean("BALANCE", true).commit()
      val at = Instant.ofEpochMilli(now - 1000)
      DatabaseSeed.apply(db, at.minusSeconds(1))
      val engine = FinancialEngine(FinancialRepository(db))
      val repo = TransactionRepository(db)
      val useCase = TransactionManagementUseCase(repo, engine)
      val alerts = PostingAlerts(context, useCase, engine)
      val editor = TransactionEditorViewModel(useCase, this, alerts.hook(repo))
      val source = DatabaseSeed.accountId("salary")
      val dest = DatabaseSeed.accountId("cash")
      val income = TransactionDraft(TransactionType.INCOME, 50000L, source,
        DatabaseSeed.categoryId(CategoryType.INCOME, "salary"), at, "QA")
      val expense = TransactionDraft(TransactionType.EXPENSE, 2000L, source,
        DatabaseSeed.categoryId(CategoryType.EXPENSE, "food"), at, "QA")
      val transfer = TransactionDraft(TransactionType.TRANSFER, 2000L, source, null, at, "QA", dest)
      assertTrue(editor.create(ids[3], expense) is FinancialResult.Failure)
      assertTrue(active().isEmpty())
      listOf(income, expense, transfer).forEachIndexed { i, draft ->
        assertTrue(editor.create(ids[i], draft) is FinancialResult.Success)
        val target = Intent(OPEN_TRANSACTION, Uri.parse("mymoney://transaction/" + ids[i]))
        assertEquals(ids[i], target.transactionTarget())
        if (expected) {
          val end = SystemClock.elapsedRealtime() + 5000
          while (active().none { it.tag == ids[i] } && SystemClock.elapsedRealtime() < end) SystemClock.sleep(100)
          val sbn = active().single { it.tag == ids[i] }
          val n = sbn.notification
          assertEquals("posting." + draft.type.name, n.channelId)
          assertEquals(alertTitle(draft.type, draft.amount, true), n.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
          val body = n.extras.getCharSequence(Notification.EXTRA_TEXT).toString()
          assertTrue(body.contains("Techcombank"))
          if (i == 2) assertTrue(body.contains("Tiền mặt")) else assertTrue(body.contains("Số dư") && body.contains("QA"))
          assertNotNull(n.contentIntent)
          assertEquals(Notification.VISIBILITY_SECRET, n.visibility)
          assertEquals("My Money", n.publicVersion.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
          assertNull(permittedBank(sbn.packageName, sbn.packageName, true, false))
        }
      }
      assertEquals(3, db.transactions().countAll())
      assertEquals(4, db.ledger().listTimeline().size)
      SystemClock.sleep(350)
      assertEquals(if (expected) 3 else 0, active().size)
      ids.forEach { manager.cancel(it, 1) }
      SystemClock.sleep(300)
      assertTrue(editor.create(ids[0], income) is FinancialResult.Success)
      val old = checkNotNull(repo.detail(ids[1]))
      assertTrue(editor.edit(ids[1], old.updatedAt, expense.copy(note = "QA2")) is FinancialResult.Success)
      assertTrue(useCase.delete(ids[2], checkNotNull(repo.detail(ids[2])).updatedAt) is FinancialResult.Success)
      assertTrue(editor.create(ids[2], transfer) is FinancialResult.Success)
      prefs.edit().putBoolean("INCOME", false).commit()
      assertTrue(editor.create(ids[3], income) is FinancialResult.Success)
      SystemClock.sleep(500)
      assertTrue(active().isEmpty())
    } finally {
      ids.forEach { manager.cancel(it, 1) }
      prefs.edit().clear().apply { saved.forEach { (k, v) -> putBoolean(k, v as Boolean) } }.commit()
      coroutineContext.cancelChildren()
      db.close()
    }
  }
}
