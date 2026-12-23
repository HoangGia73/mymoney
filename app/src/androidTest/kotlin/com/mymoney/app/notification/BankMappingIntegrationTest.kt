package com.mymoney.app.notification

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.mymoney.app.data.local.database.MyMoneyDatabase
import com.mymoney.app.data.local.seed.DatabaseSeed
import com.mymoney.app.data.repository.AccountRepository
import com.mymoney.app.data.repository.FinancialRepository
import com.mymoney.app.domain.account.*
import com.mymoney.app.domain.finance.FinancialEngine
import com.mymoney.app.domain.finance.FinancialResult
import com.mymoney.app.domain.model.AccountType
import com.mymoney.app.domain.model.CategoryType
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

// Synthetic Test Data. Dedicated encrypted file and an in-memory Room instance.
class BankMappingIntegrationTest {
  private val context = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
  private val db = MyMoneyDatabase.configure(Room.inMemoryDatabaseBuilder(context, MyMoneyDatabase::class.java)).build()
  private val engine = FinancialEngine(FinancialRepository(db))
  private val accounts = AccountManagementUseCase(AccountRepository(db), engine)
  private val file = "qa-bank-mapping-inbox"
  private val inbox = NotificationInbox(context, file)
  private val whenOpened = LocalDate.of(2020, 1, 1)
  private val a = DatabaseSeed.accountId("salary")
  private val b = DatabaseSeed.accountId("savings")
  private val c = DatabaseSeed.accountId("spending")
  private val cash = DatabaseSeed.accountId("cash")
  private val first = "0012345678"
  private val second = "0022345678"
  private val sender = "0033345678"
  private val now = System.currentTimeMillis()

  @Before fun setup() = runBlocking {
    inbox.clear()
    DatabaseSeed.apply(db)
    assertEquals(AccountResult.Success(Unit), accounts.setupDefaultAccounts(
      mapOf(a to 0L, b to 0L, c to 5000L, cash to 0L), whenOpened))
  }

  @After fun teardown() {
    inbox.clear()
    db.close()
  }

  private suspend fun directory() = (accounts.bankWallets().first() as AccountResult.Success).value
  private suspend fun revision(id: String) = db.bankMappings().find(id)?.revision
  private suspend fun link(id: String, number: String, bank: Bank = Bank.TECH, enabled: Boolean = true) {
    assertEquals(AccountResult.Success(Unit),
      accounts.changeLink(id, BankLinkChange(revision(id), bank, number, enabled)))
  }

  private fun deliver(bank: Bank, body: String): InboxItem {
    val title = if (bank == Bank.TECH) "+ VND 2,000" else "Thông báo VCB"
    val event = Delivery(bank, UUID.randomUUID().toString(), 1, null, now, now, false, title, body, null)
    val parsed = BankParser.parse(bank, title, body, null) as Recognition.Recognized
    return inbox.accept(event, parsed) { true }.first()
  }

  private fun tech(number: String) = deliver(Bank.TECH, "Tài khoản: $number Số dư: VND 4,000")
  private suspend fun match(item: InboxItem) = matchInbox(item, inbox.load(now), directory())

  @Test fun twoTechWalletsSameSuffixDuplicateRollbackAndCiphertext() = runBlocking {
    val pending = tech(first)
    assertNull(match(pending).wallet)
    link(a, " 0012 345678 ")
    link(b, second)
    link(c, first, Bank.VCB)
    assertEquals(a, match(pending).wallet?.id)
    assertEquals(b, match(tech(second)).wallet?.id)
    val original = checkNotNull(db.bankMappings().find(a))
    assertEquals(AccountResult.Success(first), accounts.reveal(a, original.revision))
    assertFalse(original.encryptedNumber.contains(first))
    assertFalse(original.token.contains(first))
    assertFalse(pending.data.toString().contains(first))
    assertFalse(File(context.noBackupFilesDir, file).readText().contains(first))
    val reopened = NotificationInbox(context, file).load(now).last()
    assertEquals(first, inbox.number(reopened))
    assertEquals(a, match(reopened).wallet?.id)
    val change = BankLinkChange(null, Bank.TECH, first, true)
    val draft = AccountDraft("QA", null, AccountType.BANK, 10, whenOpened, "bank", 1, change)
    assertEquals(AccountResult.Failure(AccountError.DUPLICATE_BANK_NUMBER), accounts.addAccount(draft))
    assertEquals(4, db.accounts().listAll().size)
    assertEquals(AccountResult.Failure(AccountError.LINK_UNAVAILABLE), accounts.changeLink(cash, change))
    assertFalse(directory().any { it.id == cash })
    assertEquals(0, db.transactions().countAll())
    assertTrue(db.ledger().listTimeline().isEmpty())
  }

  @Test fun changeDisableArchiveAndUnlinkReevaluatePendingWithoutMovingHistory() = runBlocking {
    val item = tech(first)
    link(a, first)
    val stale = revision(a)
    assertEquals(AccountResult.Success(Unit), accounts.archive(a))
    assertNull(match(item).wallet)
    assertTrue(accounts.restore(a) is AccountResult.Success)
    assertEquals(a, match(item).wallet?.id)
    assertEquals(AccountResult.Success(Unit), accounts.changeLink(a, BankLinkChange(stale, Bank.TECH, enabled = false)))
    assertNull(match(item).wallet)
    assertEquals(AccountResult.Failure(AccountError.LINK_CHANGED), accounts.changeLink(a, BankLinkChange(stale, null)))
    assertEquals(AccountResult.Failure(AccountError.DUPLICATE_BANK_NUMBER),
      accounts.changeLink(b, BankLinkChange(null, Bank.TECH, first, true)))
    val at = Instant.parse("2021-01-01T00:00:00Z")
    assertTrue(engine.recordIncome(UUID.randomUUID(), a, DatabaseSeed.categoryId(CategoryType.INCOME, "salary"),
      100L, at) is FinancialResult.Success)
    val before = engine.getBalances()
    val history = db.ledger().listTimeline()
    link(a, second)
    assertNull(match(item).wallet)
    assertEquals(AccountResult.Success(Unit), accounts.changeLink(a, BankLinkChange(revision(a), null)))
    link(b, first)
    assertEquals(b, match(item).wallet?.id)
    assertEquals(before, engine.getBalances())
    assertEquals(history, db.ledger().listTimeline())
    assertEquals(1, db.transactions().countAll())
  }

  @Test fun bothEndpointsAndIncomingFirstNeedFullBankEvidence() = runBlocking {
    link(a, first)
    link(b, second)
    link(c, sender, Bank.VCB)
    val route = "TEST.00000000.ABCD1234. CT tu $sender AAA toi $second BBB tai TECHCOMBANK"
    val incoming = deliver(Bank.TECH, "Tài khoản: $second Số dư: VND 4,000 $route")
    assertEquals(b, match(incoming).wallet?.id)
    assertNull(match(incoming).source)
    val outgoing = deliver(Bank.VCB,
      "Số dư TK VCB $sender -2,000 VND lúc 22-12-2026 21:44:45. Số dư 3,000 VND. Ref $route")
    for (item in listOf(incoming, outgoing)) {
      assertEquals(c, match(item).source?.id)
      assertEquals(b, match(item).destination?.id)
    }
    val credit = deliver(Bank.VCB, "Số dư TK VCB $sender +2,000 VND lúc 22-12-2026 21:44:45. Số dư 5,000 VND.")
    assertEquals(c, match(credit).wallet?.id)
    link(b, second, enabled = false)
    assertNull(match(outgoing).destination)
    assertNull(match(incoming).wallet)
    assertEquals(0, db.transactions().countAll())
    assertEquals(FinancialResult.Success(5000L), engine.getTotalAssets())
  }

  @Test fun legacyProofOneTimeChoiceAndAmbiguousMatches() = runBlocking {
    val item = tech(first)
    item.data.remove("walletToken")
    item.data.remove("sealed")
    EncryptedRows(context, file).save(listOf(item.data))
    val legacy = inbox.load(now).single()
    assertNull(inbox.number(legacy, second))
    assertEquals(first, inbox.number(legacy, first))
    val chosen = inbox.select(item.id, b, null, now).single()
    assertEquals(b, match(chosen).wallet?.id)
    assertTrue(db.bankMappings().all().isEmpty())
    val upgraded = inbox.select(item.id, null, null, now, first).single()
    link(a, checkNotNull(inbox.number(upgraded)))
    assertEquals(a, match(upgraded).wallet?.id)
    val wallets = directory()
    val ambiguous = wallets + BankWallet("another", "QA", true, wallets.single { it.id == a }.link)
    assertNull(matchInbox(upgraded, listOf(upgraded), ambiguous).wallet)
    assertTrue(inbox.load(now + NotificationInbox.RETENTION).isEmpty())
    assertEquals(1, db.bankMappings().all().size)
  }

  @Test fun tamperedMappingDoesNotMatchOrAllowASecondIdentity() = runBlocking {
    link(a, first)
    val row = checkNotNull(db.bankMappings().find(a))
    db.openHelper.writableDatabase.execSQL("UPDATE bank_account_mappings SET encrypted_number = 'v1.broken'")
    assertNull(match(tech(first)).wallet)
    assertEquals(AccountResult.Failure(AccountError.LINK_KEY_ERROR), accounts.reveal(a, row.revision))
    assertEquals(AccountResult.Failure(AccountError.LINK_KEY_ERROR),
      accounts.changeLink(b, BankLinkChange(null, Bank.TECH, first, true)))
    assertEquals(AccountResult.Success(Unit), accounts.changeLink(a, BankLinkChange(row.revision, null)))
    assertEquals(0, db.transactions().countAll())
  }

  @Test fun identicalNumbersAtDifferentBanksCanBeOppositeTransferEndpoints() = runBlocking {
    link(a, first)
    link(c, first, Bank.VCB)
    val outgoing = deliver(Bank.VCB,
      "Số dư TK VCB $first -2,000 VND lúc 22-12-2026 21:44:45. Số dư 3,000 VND. Ref " +
        "CT tu $first AAA toi $first BBB tai TECHCOMBANK")
    assertEquals(c, match(outgoing).source?.id)
    assertEquals(a, match(outgoing).destination?.id)
    assertEquals(0, db.transactions().countAll())
  }

  @Test fun concurrentDuplicatesAndAtomicWalletEdit() = runBlocking {
    val change = BankLinkChange(null, Bank.TECH, first, true)
    val jobs = listOf(a, b).map { async { accounts.changeLink(it, change) } }
    val results = jobs.map { it.await() }
    assertEquals(1, results.count { it is AccountResult.Success })
    assertTrue(results.contains(AccountResult.Failure(AccountError.DUPLICATE_BANK_NUMBER)))
    val draft = AccountDraft("QA", null, AccountType.SAVINGS, 0, whenOpened, "bank", 1,
      BankLinkChange(null, Bank.TECH, second, true))
    val id = (accounts.addAccount(draft) as AccountResult.Success).value
    assertEquals(id, match(tech(second)).wallet?.id)
    val edit = draft.copy(name = "conflict", linkChange = BankLinkChange(revision(id), Bank.TECH, first, true))
    assertEquals(AccountResult.Failure(AccountError.DUPLICATE_BANK_NUMBER), accounts.updateAccount(id, edit))
    assertEquals("QA", db.accounts().findById(id)?.name)
    assertEquals(id, match(tech(second)).wallet?.id)
    val remove = draft.copy(type = AccountType.CASH, linkChange = BankLinkChange(revision(id), null))
    assertEquals(AccountResult.Success(Unit), accounts.updateAccount(id, remove))
    assertNull(revision(id))
  }
}
