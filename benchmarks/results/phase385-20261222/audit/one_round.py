"""Run from repo root with -B. Isolated build and one read-only UI audit after seeding."""
from pathlib import Path
import sys
sys.path.insert(0, str(Path("scripts").resolve()))
import phase384 as qa

qa.LAB = Path("build/phase385").resolve()
test = """
  @Test fun coreBaseline() = runBlocking {
    check(ctx.deleteDatabase("phase385-audit.db") || !ctx.getDatabasePath("phase385-audit.db").exists())
    db = MyMoneyDatabase.getInstance(ctx)
    val result = File(ctx.filesDir, "phase385.txt")
    result.writeText("db=phase385-audit.db seed=381 date_to=2026-12-20\\\\n")
    fun passed(s: String) = result.appendText(s+"\\\\n")
    try {
      Phase38BaselineTest().generate(db,1000)
      val sql = db.openHelper.writableDatabase
      fun scalar(q: String) = sql.query(q).use { check(it.moveToFirst()); it.getInt(0) }
      check(sql.version==3 && scalar("PRAGMA foreign_keys")==1)
      val n = scalar("SELECT count(*) FROM transactions")
      val unique = scalar("SELECT count(distinct id) FROM transactions")
      val transfers = scalar("SELECT count(*) FROM transactions WHERE type='TRANSFER'")
      val legs = scalar("SELECT count(*) FROM ledger_entries")
      val triggers = scalar("SELECT count(*) FROM sqlite_master WHERE type='trigger' AND name LIKE 'v1_%'")
      check(n==1000 && unique==n && transfers==399 && legs==1399 && triggers==9)
      check(!db.transactions().hasInvalidLedger())
      passed("schema=${sql.version} foreign_keys=ON guards=$triggers headers=$n unique=$unique transfers=$transfers legs=$legs invalid_ledger=false")
      val current = audit(n)
      check(current.income>0 && current.expense>0)
      passed("PASS integrity_check foreign_key_check expected_UUIDs distinct_transfer_accounts leg_amounts directions nonnegative_prefixes")
      passed("PASS engine_matches_independent_replay accounts assets current_cycle_nonzero_income_expense recent_ids")
      scenario=ActivityScenario.launch(MainActivity::class.java)
      see("Xem tất cả",current.assets,current.income,current.expense)
      passed("PASS home")
      tab("Ví tiền","Tổng số dư")
      see("Techcombank",current.assets,current.bank)
      tap("Techcombank")
      see("Số dư khả dụng",current.bank,1000000000L,current.bankIncome,current.bankExpense)
      back()
      see("Tổng số dư")
      passed("PASS wallet account_detail")
      tab("Thống kê","Chênh lệch thu chi")
      stats(current)
      passed("PASS statistics_current_cycle_net_income_expense")
      tab("Trang chủ","Xem tất cả")
      tap("Xem tất cả")
      see("Lịch sử giao dịch")
      tap("Tất cả")
      see("QA seed381 999")
      tap("QA seed381 999")
      see("Chỉnh sửa")
      check(db.transactions().countAll()==n && scalar("SELECT count(*) FROM ledger_entries")==legs)
      passed("PASS history detail no_additional_writes_to_ledger")
    } finally {
      if (::scenario.isInitialized) scenario.close()
      db.close()
    }
  }
"""

def prepare(app, tests):
    qa.patch(app / "data/local/database/MyMoneyDatabase.kt", '"phase384-stress.db"', '"phase385-audit.db"')
    qa.patch(tests / "Phase38BaselineTest.kt", 'private val now=Instant.parse("2026-12-08T00:00:00Z")',
             'private val now=Instant.parse("2026-12-21T00:00:00Z")')
    anchor = "  @Test fun continuousUse()"
    qa.patch(tests / "Phase384StressTest.kt", anchor, test + anchor)

if sys.argv[1:] == ["build"]:
    qa.build(prepare)
elif len(sys.argv)==3 and sys.argv[1]=="run":
    qa.guard()
    out = Path(sys.argv[2])
    out.mkdir(parents=True, exist_ok=True)
    if (out/"runner.txt").exists():
        raise FileExistsError("Use an empty output directory")
    qa.install()
    try:
        qa.run_test(out/"runner.txt","Phase384StressTest#coreBaseline")
    finally:
        (out/"checks.txt").write_bytes(qa.adb("exec-out","run-as",qa.APP,"cat","files/phase385.txt"))
else:
    raise SystemExit("build | run <output folder>")
