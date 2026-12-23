package com.mymoney.app.data.local

import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.view.inspector.WindowInspector
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.AnnotatedString
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.mymoney.app.FinancialQaActivity
import com.mymoney.app.data.local.database.MyMoneyDatabase
import com.mymoney.app.data.repository.AccountRepository
import com.mymoney.app.data.repository.FinancialRepository
import com.mymoney.app.domain.account.AccountManagementUseCase
import com.mymoney.app.domain.account.AccountResult
import com.mymoney.app.domain.finance.FinancialEngine
import com.mymoney.app.notification.*
import com.mymoney.app.ui.account.AccountEditorViewModel
import com.mymoney.app.ui.screens.settings.InboxWalletActions
import com.mymoney.app.ui.theme.MyMoneyTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class Phase383NavigationTest {
  private val context = InstrumentationRegistry.getInstrumentation().targetContext
  private lateinit var scenario: ActivityScenario<FinancialQaActivity>

  private fun nodes(activity: FinancialQaActivity): List<SemanticsNode> = buildList {
    fun visit(node: SemanticsNode) {
      add(node)
      node.children.forEach { visit(it) }
    }
    fun root(view: View) {
      if (view is RootForTest) visit(view.semanticsOwner.rootSemanticsNode)
      else if (view is ViewGroup) for (i in 0 until view.childCount) root(view.getChildAt(i))
    }
    if (Build.VERSION.SDK_INT >= 29) WindowInspector.getGlobalWindowViews().forEach { root(it) }
    else root(activity.window.decorView)
  }

  private fun SemanticsNode.text() = config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }
  private fun waitFor(label: String, test: (List<SemanticsNode>) -> Boolean = { list -> list.any { label in it.text() } }) {
    val deadline = SystemClock.uptimeMillis()+20000
    do {
      var ready = false
      scenario.onActivity { ready = test(nodes(it)) }
      if (ready) return
      SystemClock.sleep(16)
    } while (SystemClock.uptimeMillis() < deadline)
    fail("QA UI timeout: $label")
  }

  private fun tap(label: String, times: Int = 1) {
    waitFor(label) { list -> list.any { label in it.text() && SemanticsActions.OnClick in it.config && SemanticsProperties.Disabled !in it.config } }
    scenario.onActivity { activity ->
      val node = nodes(activity).last { label in it.text() && SemanticsActions.OnClick in it.config && SemanticsProperties.Disabled !in it.config }
      val action = checkNotNull(node.config[SemanticsActions.OnClick].action)
      repeat(times) { assertTrue(action()) }
    }
  }

  private fun input(text: String) {
    waitFor("edit field") { list -> list.any { SemanticsActions.SetText in it.config } }
    scenario.onActivity { activity ->
      val node = nodes(activity).first { SemanticsActions.SetText in it.config }
      assertTrue(node.config[SemanticsActions.SetText].action!!(AnnotatedString(text)))
    }
  }

  private fun withApp(failure: Boolean = false, block: () -> Unit) {
    context.deleteDatabase("phase383-interaction.db")
    val intent = Intent(context,FinancialQaActivity::class.java).putExtra("phase383",true).putExtra("failWrites",failure)
    scenario = ActivityScenario.launch(intent)
    try {
      waitFor("Xem tất cả")
      block()
    } finally { scenario.close() }
  }

  @Test fun bankLinkIsMaskedAfterRecreationAndCanBeRemoved() = withApp {
    tap("Ví tiền")
    tap("Techcombank")
    waitFor("Chưa liên kết")
    tap("Chỉnh sửa")
    waitFor("Chỉnh sửa tài khoản")
    tap("Liên kết tài khoản ngân hàng")
    tap("Chọn ngân hàng")
    tap("Techcombank")
    waitFor("secure input") { nodes -> nodes.any { SemanticsProperties.Password in it.config } }
    val number = "0011223344"
    scenario.onActivity { activity ->
      val field = nodes(activity).single { SemanticsProperties.Password in it.config && SemanticsActions.SetText in it.config }
      assertTrue(field.config[SemanticsActions.SetText].action!!(AnnotatedString(number)))
    }
    tap("Xác nhận")
    waitFor("Cần xác nhận · Lưu tài khoản để áp dụng")
    tap("Lưu tài khoản")
    waitFor("Đã tắt thu nhận")
    scenario.recreate()
    waitFor("Techcombank  ·  ••••3344")
    scenario.onActivity { activity -> assertFalse(nodes(activity).any { number in it.text() }) }
    tap("Xem đầy đủ")
    waitFor("revealed on demand") { nodes -> nodes.any { number in it.text() } }
    tap("Ẩn")
    waitFor("masked again") { nodes -> nodes.none { number in it.text() } }
    tap("Hủy liên kết")
    waitFor("Hủy liên kết ngân hàng?")
    tap("Hủy liên kết")
    waitFor("Chưa liên kết")
  }

  @Test fun inboxConfirmationLinksOnlySelectedWalletWithoutPosting() = withApp {
    // Synthetic Test Data. Exercise the actual Inbox actions without granting listener access.
    val inbox = NotificationInbox(context, "qa-link-actions")
    inbox.clear()
    try {
      val now = System.currentTimeMillis()
      val title = "+ VND 2,000"
      val text = "Tài khoản: 0011112222 Số dư: VND 9,000"
      val event = Delivery(Bank.TECH, "qa", 1, null, now, now, false, title, text, null)
      val item = mutableStateOf(inbox.accept(event, BankParser.parse(Bank.TECH, title, text, null)
        as Recognition.Recognized) { true }.single())
      val access = object : InboxAccess {
        override suspend fun accountNumber(id: String, legacyInput: String?) = withContext(Dispatchers.IO) {
          inbox.number(inbox.load(now).single { it.id == id }, legacyInput)
        }
        override suspend fun selectWallet(id: String, wallet: String?, revision: String?, legacyInput: String?): Boolean {
          item.value = withContext(Dispatchers.IO) { inbox.select(id, wallet, revision, now, legacyInput).single() }
          return true
        }
      }
      lateinit var db: MyMoneyDatabase
      scenario.onActivity { activity ->
        db = activity.qaDatabase
        val editor = AccountEditorViewModel(AccountManagementUseCase(
          AccountRepository(db), FinancialEngine(FinancialRepository(db))))
        activity.setContent {
          val state by editor.bankWallets.collectAsState(initial = null)
          val wallets = (state as? AccountResult.Success)?.value.orEmpty()
          val row = item.value
          MyMoneyTheme(true) {
            Column { InboxWalletActions(row, matchInbox(row, listOf(row), wallets), wallets, access, editor) }
          }
        }
      }
      tap("Chọn ví cho giao dịch này")
      tap("Chọn ví đang hoạt động")
      tap("Techcombank")
      tap("Xác nhận chọn ví")
      waitFor("Đã chọn cho thông báo này · Techcombank")
      runBlocking { assertTrue(db.bankMappings().all().isEmpty()) }
      tap("Liên kết với ví")
      tap("Chọn ví đang hoạt động")
      tap("Techcombank tích lũy")
      tap("Xác nhận liên kết")
      waitFor("Đã liên kết · Techcombank tích lũy")
      runBlocking {
        assertEquals(1, db.bankMappings().all().size)
        assertEquals(0, db.transactions().countAll())
        assertTrue(db.ledger().listTimeline().isEmpty())
      }
    } finally { inbox.clear() }
  }

  @Test fun rapidTabsAndSearchSurviveRecreation() = withApp {
    scenario.onActivity { activity ->
      val actions = nodes(activity).filter { SemanticsProperties.Selected in it.config && SemanticsActions.OnClick in it.config }
      repeat(4) {
        for (label in listOf("Ví tiền","Cài đặt","Thống kê","Trang chủ")) {
          assertTrue(actions.last { label in it.text() }.config[SemanticsActions.OnClick].action!!())
        }
      }
    }
    tap("Xem tất cả")
    input("qa-383")
    fun assertSearch() = waitFor("search restored") { list ->
      list.any { it.config.getOrNull(SemanticsProperties.EditableText)?.text=="qa-383" }
    }
    assertSearch()
    tap("Trang chủ")
    tap("Xem tất cả")
    assertSearch()
    scenario.recreate()
    assertSearch()
    waitFor("Chưa có giao dịch")
  }

  @Test fun databaseFailureThenRapidRetryProducesOnePosting() = withApp(failure=true) {
    lateinit var db: MyMoneyDatabase
    scenario.onActivity { db = it.qaDatabase }
    tap("Thêm")
    tap("Thu nhập")
    input("100")
    tap("Chọn tài khoản")
    tap("Techcombank")
    tap("Chọn danh mục")
    tap("Lương")
    tap("Lưu giao dịch",10)
    waitFor("Không thể truy cập cơ sở dữ liệu cục bộ.")
    assertEquals(0,runBlocking { db.transactions().countAll() })
    db.openHelper.writableDatabase.execSQL("DROP TRIGGER phase37_fail")
    tap("Lưu giao dịch",10)
    waitFor("Lịch sử giao dịch")
    assertEquals(1,runBlocking { db.transactions().countAll() })
    assertEquals(100L,runBlocking { db.transactions().listAllChronological().single().amount })
    tap("Trang chủ")
    waitFor("Xem tất cả")
      tap("Thêm")
    waitFor("new draft") { list ->
      list.firstOrNull { SemanticsActions.SetText in it.config }
        ?.config?.getOrNull(SemanticsProperties.EditableText)?.text == ""
    }
  }
}
