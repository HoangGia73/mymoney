package com.mymoney.app.notification

import android.app.NotificationManager
import android.content.Intent
import android.view.View
import android.view.ViewGroup
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.test.core.app.ActivityScenario
import com.mymoney.app.FinancialQaActivity
import com.mymoney.app.ui.screens.settings.PendingScreen
import com.mymoney.app.ui.theme.MyMoneyTheme
import android.content.Context
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.mymoney.app.data.local.database.MyMoneyDatabase
import com.mymoney.app.data.local.entity.ImportState
import com.mymoney.app.data.local.seed.DatabaseSeed
import com.mymoney.app.data.repository.*
import com.mymoney.app.domain.account.*
import com.mymoney.app.domain.finance.*
import com.mymoney.app.domain.model.*
import com.mymoney.app.domain.transaction.TransactionDraft
import com.mymoney.app.model.TransactionType
import java.time.*
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test

// Synthetic Test Data only. No use of getInstance or of production notification files.
internal class ImportFixture(val db: MyMoneyDatabase, val context: Context) {
  val a = DatabaseSeed.accountId("salary")
  val b = DatabaseSeed.accountId("savings")
  val c = DatabaseSeed.accountId("spending")
  val cash = DatabaseSeed.accountId("cash")
  val time = Instant.parse("2026-12-09T17:00:00Z")
  val engine = FinancialEngine(FinancialRepository(db))
  val accounts = AccountManagementUseCase(AccountRepository(db), engine)
  val alerts = AtomicInteger()
  val imports = BankImports(db) { alerts.incrementAndGet() }
  val inbox = NotificationInbox(context, "qa-bank43-test")
  val expense = DatabaseSeed.categoryId(CategoryType.EXPENSE, "food")
  val income = DatabaseSeed.categoryId(CategoryType.INCOME, "salary")
  val route = "CT tu 0001111111 AAA toi 0002222222 BBB tai TECHCOMBANK"
  val ref = "TEST.00000000.ABCD1234. "

  suspend fun setup() {
    inbox.clear()
    DatabaseSeed.apply(db)
    okAccount(accounts.setupDefaultAccounts(mapOf(a to 0L, b to 0L, c to 20000L, cash to 0L),
      LocalDate.of(2026, 11, 1)))
    listOf(a to "0002222222", b to "0003222222", c to "0001111111").forEach { (wallet, number) ->
      okAccount(accounts.changeLink(wallet, BankLinkChange(null, if (wallet == c) Bank.VCB else Bank.TECH, number, true)))
    }
    imports.setStart(LocalDate.of(2026, 11, 1))
  }

  fun okAccount(result: AccountResult<Unit>) = assertTrue(result is AccountResult.Success)
  fun <T> ok(result: FinancialResult<T>): T {
    if (result is FinancialResult.Failure) error(result.error.name)
    return (result as FinancialResult.Success).value
  }

  fun event(incoming: Boolean, details: String = "", balance: String = "10,000",
    offset: Long = 0, key: String = UUID.randomUUID().toString(), amount: String = "10,000"): InboxItem {
    val bank = if (incoming) Bank.TECH else Bank.VCB
    val title = if (incoming) "+ VND $amount" else "Thông báo VCB"
    val body = if (incoming) "Tài khoản: 0002222222 Số dư: VND $balance $details"
      else "Số dư TK VCB 0001111111 -$amount VND lúc 09-12-2026 23:59:59. Số dư $balance VND." +
        (if (details.isBlank()) "" else " Ref $details")
    val post = time.toEpochMilli() + offset
    val event = Delivery(bank, key, 1, null, post, post + 123, false, title, body, null)
    return inbox.accept(event, BankParser.parse(bank, title, body, null) as Recognition.Recognized) { true }.first()
  }

  fun draft(kind: TransactionType, occurred: Instant = time) = when (kind) {
    TransactionType.TRANSFER -> TransactionDraft(kind, 10000, c, null, occurred, "QA", a)
    TransactionType.INCOME -> TransactionDraft(kind, 10000, a, income, occurred, "QA")
    else -> TransactionDraft(kind, 10000, c, expense, occurred, "QA")
  }

  suspend fun verify(count: Int, legs: Int, salary: Long, spending: Long, plus: Long, minus: Long) {
    assertEquals(count, db.transactions().countAll())
    assertEquals(legs, db.ledger().listTimeline().size)
    assertFalse(db.transactions().hasInvalidLedger())
    val overview = ok(engine.getOverview(engine.cycles.containing(time)))
    assertEquals(salary, overview.accounts.single { it.id == a }.balance)
    assertEquals(spending, overview.accounts.single { it.id == c }.balance)
    assertEquals(salary + spending, overview.totalAssets)
    assertEquals(plus, overview.income)
    assertEquals(minus, overview.expense)
    assertTrue(overview.accounts.all { it.balance >= 0 })
    assertEquals(count, overview.recentTransactions.size)
    val sql = db.openHelper.readableDatabase
    sql.query("PRAGMA integrity_check").use { assertTrue(it.moveToFirst()); assertEquals("ok", it.getString(0)) }
    sql.query("PRAGMA foreign_key_check").use { assertEquals(0, it.count) }
  }
}

class BankImportTest {
  private val context = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
  private fun scenario(block: suspend ImportFixture.() -> Unit) = runBlocking {
    val db = MyMoneyDatabase.configure(Room.inMemoryDatabaseBuilder(context, MyMoneyDatabase::class.java)).build()
    val f = ImportFixture(db, context)
    try { f.setup(); f.block() } finally { f.inbox.clear(); db.close() }
  }

  @Test fun pairedCreditFirstMissingDebitRefAndParallelConfirm() = scenario {
    val credit = event(true, ref + route)
    imports.stage(credit)
    val debit = event(false, route)
    imports.stage(debit)
    val p = imports.observeQueue().first().cards.single()
    assertEquals(credit.id, p.automaticPair?.row?.id)
    assertEquals(c, p.match.source?.id)
    assertEquals(a, p.match.destination?.id)
    verify(0, 0, 0, 20000, 0, 0)
    val review = ok(imports.review(debit.id, draft(TransactionType.TRANSFER), credit.id))
    assertEquals(20000L, ok(review.preview).totalAssets)
    coroutineScope {
      List(6) { async(Dispatchers.IO) { ok(imports.confirm(review)) } }.awaitAll().forEach { assertEquals(debit.id, it) }
    }
    assertEquals(1, alerts.get())
    verify(1, 2, 10000, 10000, 0, 0)
    assertEquals(ImportState.PAIRED, db.imports().get(credit.id)?.state)
    assertEquals(2, imports.history(20).first().size)
    assertTrue(imports.observeQueue().first().cards.isEmpty())
    assertEquals(debit.id, imports.stage(event(false, route)))
    val header = checkNotNull(db.transactions().findById(debit.id))
    assertEquals(TransactionSource.BANK_NOTIFICATION, header.source)
    assertEquals(debit.fingerprint(), header.externalReference)
    val leg = db.ledger().listForTransaction(debit.id)
    assertEquals(c, leg.single { it.direction == LedgerDirection.OUT }.accountId)
    assertEquals(a, leg.single { it.direction == LedgerDirection.IN }.accountId)
  }

  @Test fun earlierIncomeRequiresReviewWhenDebitAppears() = scenario {
    val credit = event(true, ref + route)
    imports.stage(credit)
    ok(imports.confirm(ok(imports.review(credit.id, draft(TransactionType.INCOME), null))))
    val debit = event(false, route)
    imports.stage(debit)
    val review = ok(imports.review(debit.id, draft(TransactionType.TRANSFER), null))
    assertEquals(credit.id, review.candidates.single().id)
    assertEquals(credit.id, review.prior.single().row.id)
    assertTrue(imports.confirm(review) is FinancialResult.Failure)
    verify(1, 1, 10000, 20000, 10000, 0)
  }

  @Test fun onlyDebitThenLateCreditDuringCommit() = scenario {
    val debit = event(false, route)
    imports.stage(debit)
    val reached = CompletableDeferred<Unit>()
    val resume = CompletableDeferred<Unit>()
    val service = BankImports(db, afterLedger = { reached.complete(Unit); resume.await() })
    val review = ok(service.review(debit.id, draft(TransactionType.TRANSFER), null))
    val credit = event(true, ref + route)
    coroutineScope {
      val commit = async { ok(service.confirm(review)) }
      withTimeout(10000) { reached.await() }
      val late = async(start = CoroutineStart.UNDISPATCHED) { imports.stage(credit) }
      resume.complete(Unit)
      commit.await()
      late.await()
    }
    assertEquals(ImportState.LATE, db.imports().get(credit.id)?.state)
    assertEquals(debit.id, db.imports().get(credit.id)?.transactionId)
    verify(1, 2, 10000, 10000, 0, 0)
  }

  @Test fun ambiguityRequiresExplicitSelectionAndRejectIsInert() = scenario {
    val debit = event(false, route)
    val first = event(true, ref + route)
    val second = event(true, route, "20,000")
    listOf(debit, first, second).forEach { imports.stage(it) }
    val queue = imports.observeQueue().first()
    assertTrue(queue.proposals.all { it.automaticPair == null })
    assertEquals(2, queue.proposals.single { it.id == debit.id }.pairs.size)
    val ambiguous = ok(imports.review(debit.id, draft(TransactionType.TRANSFER), null))
    assertTrue(imports.confirm(ambiguous) is FinancialResult.Failure)
    ok(imports.confirm(ok(imports.review(debit.id, draft(TransactionType.TRANSFER), second.id))))
    ok(imports.reject(first.id))
    assertEquals(first.id, imports.stage(first))
    assertEquals(ImportState.REJECTED, db.imports().get(first.id)?.state)
    verify(1, 2, 10000, 10000, 0, 0)
    assertEquals(1, alerts.get())
  }

  @Test fun manualLinkOrDistinctAndInboxExpiry() = scenario {
    val id = UUID.randomUUID()
    ok(engine.recordIncome(id, a, income, 10000, time, "manual"))
    val first = event(true, "TEST CREDIT")
    imports.stage(first)
    val review = ok(imports.review(first.id, draft(TransactionType.INCOME), null))
    assertEquals(id.toString(), review.candidates.single().id)
    assertTrue(imports.confirm(review) is FinancialResult.Failure)
    ok(imports.confirm(review, linkId = id.toString()))
    assertEquals("manual", db.transactions().findById(id.toString())?.note)
    assertEquals(0, alerts.get())
    val next = event(true, "TEST CREDIT", "20,000", 2000)
    imports.stage(next)
    assertTrue(inbox.load(next.received + NotificationInbox.RETENTION).isEmpty())
    val distinct = ok(imports.review(next.id, draft(TransactionType.INCOME, time.plusSeconds(2)), null))
    ok(imports.confirm(distinct, distinct = true))
    verify(2, 2, 20000, 20000, 20000, 0)
    assertEquals(1, alerts.get())
  }

  @Test fun rollbackStaleMappingInsufficientFundsAndRetry() = scenario {
    val debit = event(false)
    imports.stage(debit)
    val cmd = draft(TransactionType.EXPENSE)
    val review = ok(imports.review(debit.id, cmd, null))
    val crash = BankImports(db, afterLedger = { error("abort before decision") })
    assertTrue(crash.confirm(review) is FinancialResult.Failure)
    verify(0, 0, 0, 20000, 0, 0)
    assertEquals(ImportState.PENDING, db.imports().get(debit.id)?.state)
    val revision = checkNotNull(db.bankMappings().find(c)).revision
    okAccount(accounts.changeLink(c, BankLinkChange(revision, Bank.VCB, enabled = false)))
    assertTrue(imports.confirm(review) is FinancialResult.Failure)
    okAccount(accounts.changeLink(c, BankLinkChange(db.bankMappings().find(c)?.revision, Bank.VCB, enabled = true)))
    assertTrue(imports.confirm(review) is FinancialResult.Failure)
    ok(imports.confirm(ok(imports.review(debit.id, cmd, null))))
    val next = event(false, amount = "11,000", balance = "0")
    imports.stage(next)
    val failed = ok(imports.review(next.id, cmd.copy(amount = 11000), null))
    assertEquals(FinancialResult.Failure(FinancialError.INSUFFICIENT_BALANCE), imports.confirm(failed))
    assertEquals(1, alerts.get())
    assertEquals(next.id, imports.observeQueue().first().cards.single().id)
    verify(1, 1, 0, 10000, 0, 10000)
  }

  @Test fun legacyCutoffCycleBoundaryEditDeleteReplayAndNotificationFailure() = scenario {
    val debit = event(false)
    debit.data.remove("importVersion")
    imports.adoptLegacy(listOf(debit))
    assertTrue(imports.observeQueue().first().cards.single().event.row.legacy)
    val cmd = draft(TransactionType.EXPENSE, Instant.ofEpochMilli(debit.bankOrPostTime()))
    imports.setStart(LocalDate.of(2026, 12, 10))
    assertTrue(imports.confirm(ok(imports.review(debit.id, cmd, null))) is FinancialResult.Failure)
    imports.setStart(LocalDate.of(2026, 12, 9))
    val service = BankImports(db) { error("delivery denied") }
    ok(service.confirm(ok(service.review(debit.id, cmd, null))))
    verify(1, 1, 0, 10000, 0, 0)
    assertEquals(10000L, ok(engine.getOverview(engine.cycles.containing(time.minusSeconds(1)))).expense)
    val id = debit.id
    val tx = checkNotNull(db.transactions().findById(id))
    ok(engine.editTransaction(id, tx.updatedAt, c, expense, 8000, time, "edited"))
    verify(1, 1, 0, 12000, 0, 8000)
    ok(engine.deleteTransaction(id, checkNotNull(db.transactions().findById(id)).updatedAt))
    assertNotNull(db.tombstones().findById(id))
    assertEquals(id, imports.stage(event(false, "UPDATED MEMO", offset = 5000)))
    assertTrue(imports.observeQueue().first().cards.isEmpty())
    verify(0, 0, 0, 20000, 0, 0)
  }

  @Test fun pipelinePersistsBeforeCleanupAndUpdatesDoNotRepost() = scenario {
    val file = NotificationInbox(context, "qa-bank43-test") { runBlocking { imports.stage(it) } }
    val raw = RawHistory(context, "qa-bank43-raw")
    val pipeline = CapturePipeline(raw, file)
    val at = time.toEpochMilli()
    try {
      fun send(memo: String) = pipeline.receive(Bank.TECH, at, null, true, true, { true }, {
        Delivery(Bank.TECH, "same", 1, null, at, at, false, "+ VND 10,000",
          "Tài khoản: 0002222222 Số dư: VND 10,000 $memo", null)
      }, { error(it) })
      send("TEST")
      send("TEST")
      send("UPDATED")
      val row = db.imports().pending().single()
      assertFalse(row.evidence.contains("0002222222"))
      file.clear()
      raw.delete(null, at)
      assertEquals(0, alerts.get())
      ok(imports.confirm(ok(imports.review(row.id, draft(TransactionType.INCOME), null))))
      send("TEST")
      assertTrue(db.imports().pending().isEmpty())
      verify(1, 1, 10000, 20000, 10000, 0)
    } finally { raw.delete(null, at) }
  }

  @Test fun explicitSelectionConflictAndUnmappedBeforeLink() = scenario {
    val debit = event(false, ref + route)
    val credit = event(true, "TEST.11111111.ABCD1234. " + route)
    val revision = db.bankMappings().find(a)?.revision
    okAccount(accounts.changeLink(a, BankLinkChange(revision, null)))
    imports.stage(credit)
    imports.stage(debit)
    val before = imports.observeQueue().first()
    assertNull(before.cards.single { it.id == credit.id }.match.wallet)
    assertTrue(before.cards.none { it.automaticPair != null })
    okAccount(accounts.changeLink(a, BankLinkChange(null, Bank.TECH, "0002222222", true)))
    val after = imports.observeQueue().first()
    assertTrue(after.cards.all { it.automaticPair == null && it.pairs.size == 1 })
    val wrong = draft(TransactionType.TRANSFER).copy(destinationId = b)
    assertTrue(imports.review(debit.id, wrong, credit.id) is FinancialResult.Failure)
    ok(imports.confirm(ok(imports.review(debit.id, draft(TransactionType.TRANSFER), credit.id))))
    assertEquals(ImportState.PAIRED, imports.statuses(listOf(credit)).first()[credit.id]?.state)
    verify(1, 2, 10000, 10000, 0, 0)
  }

  @Test fun equalTimeAmountWrongEndpointOrDistantPostNeverPairs() = scenario {
    val debit = event(false, route)
    val different = event(true, ref + route.replace("0001111111", "0031111111"))
    val late = event(true, route, "20,000", 900000)
    listOf(debit, different, late).forEach { imports.stage(it) }
    val queue = imports.observeQueue().first()
    assertEquals(3, queue.cards.size)
    assertTrue(queue.cards.all { it.pairs.isEmpty() })
    verify(0, 0, 0, 20000, 0, 0)
  }

  @Test fun composePairReviewPreviewAndSingleConfirmation() = scenario {
    val debit = event(false, route)
    val credit = event(true, ref + route)
    listOf(debit, credit).forEach { imports.stage(it) }
    val events = imports.observeQueue()
    val intent = Intent(context, FinancialQaActivity::class.java).putExtra("phase383", true)
    ActivityScenario.launch<FinancialQaActivity>(intent).use { scenario ->
      scenario.onActivity { activity ->
        activity.setContent {
          MyMoneyTheme(darkTheme = true) {
            events.collectAsState(initial = null).value?.let {
              PendingScreen(Modifier, imports, it, listOf(debit, credit), true) {}
            }
          }
        }
      }
      suspend fun await(label: String, click: Boolean = false) {
        withTimeout(18000) {
          var ok = false
          while (!ok) {
            scenario.onActivity { activity ->
              fun scan(node: SemanticsNode) {
                if (ok) return
                if (node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == label })
                  ok = !click || node.config.getOrNull(SemanticsActions.OnClick)?.action?.invoke() == true
                if (!ok) node.children.forEach(::scan)
              }
              fun visit(v: View) {
                if (v is RootForTest) scan(v.semanticsOwner.rootSemanticsNode)
                else if (v is ViewGroup) for (i in 0 until v.childCount) visit(v.getChildAt(i))
              }
              visit(activity.window.decorView)
            }
            delay(100)
          }
        }
      }
      await("Kiểm tra giao dịch", true)
      await("Số dư My Money dự kiến")
      verify(0, 0, 0, 20000, 0, 0)
      await("Xác nhận ghi sổ", true)
      await("Không còn giao dịch chờ xác nhận.")
      await("Lịch sử xử lý  ›", true)
      await("Lịch sử xử lý")
      verify(1, 2, 10000, 10000, 0, 0)
    }
  }

  @Test fun androidAlertsRespectPermissionAndNoReplay() = scenario {
    val manager = context.getSystemService(NotificationManager::class.java)
    val service = BankImports(db, publish = PostingAlerts(context, imports.transactions, engine)::publish)
    val prefs = alertPrefs(context)
    val saved = prefs.all.toMap()
    val ids = mutableSetOf<String>()
    try {
      prefs.edit().clear().putBoolean("ENABLED", true).commit()
      for ((item, type) in listOf(event(true) to TransactionType.INCOME, event(false) to TransactionType.EXPENSE,
        event(false, route, "0") to TransactionType.TRANSFER)) {
        ids += item.id
        service.stage(item)
        val review = ok(service.review(item.id, draft(type), null))
        assertFalse(manager.activeNotifications.any { it.tag == item.id })
        repeat(2) { ok(service.confirm(review, distinct = true)) }
        if (context.canNotify()) {
          withTimeout(5000) { while (manager.activeNotifications.none { it.tag == item.id }) delay(100) }
          val n = manager.activeNotifications.single { it.tag == item.id }
          assertEquals("posting." + type.name, n.notification.channelId)
          assertNull(permittedBank(n.packageName, n.packageName, true, false))
        }
      }
      delay(350)
      assertEquals(if (context.canNotify()) 3 else 0, manager.activeNotifications.count { it.tag in ids })
      verify(3, 4, 20000, 0, 10000, 10000)
    } finally {
      ids.forEach { manager.cancel(it, 1) }
      prefs.edit().clear().apply { saved.forEach { (k, v) -> putBoolean(k, v as Boolean) } }.commit()
    }
  }
}
