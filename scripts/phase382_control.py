"""Đối chứng ghi sổ luân phiên AB/BA. Chỉ sinh bản Engine cũ trong androidTest lúc build."""
import subprocess
import sys
from pathlib import Path
from phase382_benchmark import OUT, run, protocol

source = "app/src/main/kotlin/com/mymoney/app/domain/finance/FinancialEngine.kt"
folder = Path("app/src/androidTest/kotlin/com/mymoney/app/data/local")
legacy = subprocess.check_output(["git", "show", "3e5d08e:" + source]).decode("utf8")
legacy = legacy.replace("internal class FinancialEngine(", "internal class Phase382LegacyEngine(")
test = """package com.mymoney.app.data.local

import android.os.Process
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.platform.app.InstrumentationRegistry
import com.mymoney.app.data.local.database.MyMoneyDatabase
import com.mymoney.app.data.local.seed.DatabaseSeed
import com.mymoney.app.data.repository.FinancialRepository
import com.mymoney.app.domain.finance.*
import com.mymoney.app.domain.model.CategoryType
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Test
import java.time.*
import java.util.UUID
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicInteger

class Phase382ControlTest {
  @Test fun paired() = runBlocking {
    val ctx = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
    val now = Instant.parse("2026-12-08T00:00:00Z")
    val clock = Clock.fixed(now, ZoneOffset.UTC)
    val source = DatabaseSeed.accountId("salary")
    val target = DatabaseSeed.accountId("savings")
    val pay = DatabaseSeed.categoryId(CategoryType.INCOME, "salary")
    val food = DatabaseSeed.categoryId(CategoryType.EXPENSE, "food")
    val output = JSONArray()
    for (n in listOf(0,1000,10000,50000,100000)) {
      val file = "phase38-baseline-$n.db"
      assertTrue(ctx.getDatabasePath(file).exists())
      val queries = AtomicInteger()
      val histogram = linkedMapOf<String,Int>()
      val d = MyMoneyDatabase.configure(Room.databaseBuilder(ctx,MyMoneyDatabase::class.java,file))
        .setQueryCallback({ sql,_ -> queries.incrementAndGet(); synchronized(histogram) {
          histogram[sql] = 1 + (histogram[sql] ?: 0)
        } }, Executor { it.run() }).build()
      try {
        val repo = FinancialRepository(d)
        val old = Phase382LegacyEngine(repo,clock)
        val current = FinancialEngine(repo,clock)
        assertEquals(n,d.transactions().countAll())
        val mutation = UUID.nameUUIDFromBytes("phase38/seed381/mutation/$n".toByteArray())
        val key = mutation.toString()
        assertNull(d.transactions().findById(key))
        val original = old.getOverview()
        assertTrue(original is FinancialResult.Success)
        assertEquals(original,current.getOverview())
        for (op in listOf("dashboard_snapshot","create_income","create_expense","transfer")) {
          repeat(33) { i ->
            val order = if (i % 2 == 0) listOf(false,true) else listOf(true,false)
            for (baseline in order) {
              queries.set(0)
              synchronized(histogram) { histogram.clear() }
              val cpu = Process.getElapsedCpuTime()
              val begin = System.nanoTime()
              val receipt = if (baseline) when(op) {
                "dashboard_snapshot" -> old.getOverview()
                "create_income" -> old.recordIncome(mutation,source,pay,1,now)
                "create_expense" -> old.recordExpense(mutation,source,food,1,now)
                else -> old.transfer(mutation,source,target,1,now)
              } else when(op) {
                "dashboard_snapshot" -> current.getOverview()
                "create_income" -> current.recordIncome(mutation,source,pay,1,now)
                "create_expense" -> current.recordExpense(mutation,source,food,1,now)
                else -> current.transfer(mutation,source,target,1,now)
              }
              val elapsed = (System.nanoTime() - begin) / 1e6
              val cpuMs = Process.getElapsedCpuTime() - cpu
              assertTrue(receipt is FinancialResult.Success)
              output.put(org.json.JSONObject().put("size",n).put("operation",op).put("legacy",baseline)
                .put("iteration",i).put("ms",elapsed).put("cpu_ms",cpuMs).put("queries",queries.get()))
              if (op == "dashboard_snapshot") assertEquals(original, receipt) else d.withTransaction {
                assertEquals(1,d.transactions().deleteById(key))
                d.openHelper.writableDatabase.execSQL("DELETE FROM operation_tombstones WHERE operation_id=?",arrayOf(key))
              }
            }
          }
          ctx.openFileOutput("phase382-control.json",0).use { it.write(output.toString().toByteArray()) }
        }
        assertEquals(n,d.transactions().countAll())
        assertEquals(original,current.getOverview())
        assertFalse(d.transactions().hasInvalidLedger())
      } finally { d.close() }
    }
  }
}
"""
deletion = "--delete" in sys.argv
prefix = "delete-" if deletion else ""
if deletion:
    test = test.replace("Phase382ControlTest", "Phase382DeleteControlTest").replace("phase382-control.json", "phase382-delete.json")
    test = test.replace("listOf(0,1000,10000,50000,100000)", "listOf(10000,100000)")
    test = test.replace('listOf("dashboard_snapshot","create_income","create_expense","transfer")', 'listOf("delete_transaction")')
    test = test.replace("              queries.set(0)", """              val prepared = if (baseline) old.recordIncome(mutation,source,pay,1,now)
                else current.recordIncome(mutation,source,pay,1,now)
              assertTrue(prepared is FinancialResult.Success)
              val header = checkNotNull(d.transactions().findById(key))
              queries.set(0)""")
    start = test.index("              val receipt =")
    end = test.index("              val elapsed", start)
    test = test[:start] + """              val receipt = if (baseline) old.deleteTransaction(key,header.updatedAt)
                else current.deleteTransaction(key,header.updatedAt)
""" + test[end:]
    test = test.replace('if (op == "dashboard_snapshot") assertEquals(original, receipt) else d.withTransaction', 'd.withTransaction')
    test = test.replace('assertEquals(1,d.transactions().deleteById(key))', 'assertNull(d.transactions().findById(key))')
temporary = {folder / "Phase382LegacyEngine.kt": legacy, folder / "Phase382ControlTest.kt": test}
assert not any(path.exists() for path in temporary)
try:
    for path, content in temporary.items():
        with path.open("x", encoding="utf8", newline="\n") as stream:
            stream.write(content)
    with (OUT / (prefix + "paired-compile.txt")).open("xb") as log:
        subprocess.run([str(Path.cwd() / "gradlew.bat"), "assembleDebugAndroidTest", "--no-daemon", "--max-workers=1"],
                       check=True, stdout=log, stderr=subprocess.STDOUT)
finally:
    for path, content in temporary.items():
        if path.exists() and path.read_text(encoding="utf8") == content:
            path.unlink()
assert "Success" in run(prefix + "paired-install", "install", "-r", "app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk")
if deletion:
    protocol("Phase382DeleteControlTest", ["phase382-delete.json"])
else:
    protocol("Phase382ControlTest", ["phase382-control.json"])
