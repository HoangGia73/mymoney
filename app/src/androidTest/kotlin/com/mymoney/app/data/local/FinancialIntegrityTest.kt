package com.mymoney.app.data.local

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.mymoney.app.data.local.database.MyMoneyDatabase
import com.mymoney.app.data.local.seed.DatabaseSeed
import com.mymoney.app.data.repository.FinancialRepository
import com.mymoney.app.domain.finance.*
import com.mymoney.app.domain.model.CategoryType
import com.mymoney.app.model.TransactionType
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import java.math.BigInteger
import java.time.*
import java.util.UUID
import kotlin.random.Random

/** Test-only oracle: BigInteger replay, no production calculator used for expected values. */
class FinancialIntegrityTest {
  private val context = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
  private val now = Instant.parse("2026-11-25T00:00:00Z")
  private val at = Instant.parse("2026-11-15T00:00:00Z")
  private val ids = listOf("salary", "savings", "spending", "cash").map(DatabaseSeed::accountId)
  private val pay = DatabaseSeed.categoryId(CategoryType.INCOME, "salary")
  private val food = DatabaseSeed.categoryId(CategoryType.EXPENSE, "food")
  private fun database() = MyMoneyDatabase.configure(Room.inMemoryDatabaseBuilder(context, MyMoneyDatabase::class.java)).build()
  private suspend fun initialize(db: MyMoneyDatabase, opening: Long) {
    DatabaseSeed.apply(db, at.minusSeconds(86400))
    ids.forEach { id -> val a = checkNotNull(db.accounts().findById(id)); db.accounts().update(a.copy(openingBalance = opening)) }
  }
  private fun engine(db: MyMoneyDatabase) = FinancialEngine(FinancialRepository(db), Clock.fixed(now, ZoneOffset.UTC))
  private fun <T> value(r: FinancialResult<T>): T = (r as FinancialResult.Success).value
  private data class Entry(val id: UUID, val type: Int, val from: Int, val to: Int, val amount: Long, val time: Instant)
  private fun replay(rows: Collection<Entry>, cutoff: Instant = Instant.MAX): List<BigInteger>? {
    val balances = MutableList(4) { BigInteger.valueOf(1000) }
    for (r in rows.sortedBy { it.time }.filter { it.time <= cutoff }) {
      if (r.amount <= 0 || (r.type == 2 && r.from == r.to)) return null
      val n = BigInteger.valueOf(r.amount)
      if (r.type == 0) balances[r.from] += n else balances[r.from] -= n
      if (r.type == 2) balances[r.to] += n
      if (balances.any { it.signum() < 0 || it > BigInteger.valueOf(Long.MAX_VALUE) }) return null
    }
    return balances
  }
  private suspend fun create(e: FinancialEngine, r: Entry): FinancialResult<*> = when(r.type) {
    0 -> e.recordIncome(r.id, ids[r.from], pay, r.amount, r.time)
    1 -> e.recordExpense(r.id, ids[r.from], food, r.amount, r.time)
    else -> e.transfer(r.id, ids[r.from], ids[r.to], r.amount, r.time)
  }
  @Test fun randomizedTenSeedsThousandOperationsEach() = runBlocking {
    var accepted = 0; var rejected = 0
    for (seed in 3700..3709) {
      val db = database()
      try {
        initialize(db, 1000); val e = engine(db); val random = Random(seed)
        var model = linkedMapOf<UUID, Entry>()
        repeat(1000) { index ->
          val beforeHeaders = db.transactions().listAllChronological()
          val beforeLegs = db.ledger().listTimeline()
          val candidate = LinkedHashMap(model)
          val old = model.values.toList().let { if(it.isEmpty()) null else it[random.nextInt(it.size)] }
          val action = if(old == null) 0 else random.nextInt(5)
          val row = Entry(UUID.nameUUIDFromBytes("$seed/$index".toByteArray()), random.nextInt(3), random.nextInt(4), random.nextInt(4), random.nextLong(-1, 2500), at.plusSeconds(index.toLong() * if(index % 3 == 0) -1 else 1))
          val result: FinancialResult<*>
          if (action <= 1) { candidate[row.id] = row; result = create(e, row) }
          else {
            val o = checkNotNull(old); val h = checkNotNull(db.transactions().findById(o.id.toString()))
            if(action == 2) {
              candidate.remove(o.id)
              result = if(o.type == 2) e.deleteTransfer(h.id, h.updatedAt) else e.deleteTransaction(h.id, h.updatedAt)
            } else {
              val changed = o.copy(amount = row.amount, from = row.from, to = row.to)
              candidate[o.id] = changed
              result = if(o.type == 2) e.editTransfer(h.id, h.updatedAt, ids[changed.from], ids[changed.to], changed.amount, changed.time)
              else e.editTransaction(h.id, h.updatedAt, ids[changed.from], if(o.type == 0) pay else food, changed.amount, changed.time)
            }
          }
          val expected = replay(candidate.values)
          val label = "seed=$seed index=$index action=$action row=$row old=$old"
          assertEquals(label, expected != null, result is FinancialResult.Success)
          if(expected != null) { model = candidate; accepted++ } else {
            rejected++; assertEquals(label, beforeHeaders, db.transactions().listAllChronological()); assertEquals(label, beforeLegs, db.ledger().listTimeline())
          }
          val balances = checkNotNull(replay(model.values))
          ids.forEachIndexed { i, id -> assertEquals(label, balances[i].longValueExact(), value(e.getBalance(id))) }
          assertEquals(label, balances.reduce(BigInteger::add).longValueExact(), value(e.getTotalAssets()))
          val totals = value(e.getCycleTotals())
          assertEquals(label, model.values.filter { it.type == 0 }.sumOf { it.amount }, totals.income)
          assertEquals(label, model.values.filter { it.type == 1 }.sumOf { it.amount }, totals.expense)
          assertEquals(label, model.size, db.transactions().countAll())
          assertEquals(label, model.values.sumOf { if(it.type == 2) 2 else 1 }, db.ledger().listTimeline().size)
          assertFalse(label, db.transactions().hasInvalidLedger())
          val cutoff = at.plusSeconds(random.nextLong(-1000,1000))
          val historical = checkNotNull(replay(model.values, cutoff))
          ids.forEachIndexed { i,id -> assertEquals(label, historical[i].longValueExact(), value(e.getBalanceAt(id, cutoff))) }
        }
        db.openHelper.writableDatabase.query("PRAGMA integrity_check").use { assertTrue(it.moveToFirst()); assertEquals("ok", it.getString(0)) }
        db.openHelper.writableDatabase.query("PRAGMA foreign_key_check").use { assertEquals(0,it.count) }
      } finally { db.close() }
    }
    println("RANDOM seeds=3700..3709 operations=10000 accepted=$accepted rejected=$rejected mismatches=0")
  }
  @Test fun hundredConcurrentExpensesTransfersAndRetries() = runBlocking {
    repeat(3) { round ->
      for(mode in 0..2) {
        val db = database()
        try {
          initialize(db, 0); val a=checkNotNull(db.accounts().findById(ids[0])); db.accounts().update(a.copy(openingBalance=1_000_000))
          val e=engine(db); val gate=CompletableDeferred<Unit>(); val same=UUID.randomUUID()
          val tasks=(0 until 100).map { async(Dispatchers.IO) { gate.await(); when(mode) {
            0 -> e.recordExpense(UUID.randomUUID(),ids[0],food,20_000,at)
            1 -> e.transfer(UUID.randomUUID(),ids[0],ids[1],20_000,at)
            else -> e.recordExpense(same,ids[0],food,20_000,at)
          } } }; gate.complete(Unit); val results=tasks.map { it.await() }
          assertEquals(if(mode==2) 100 else 50,results.count { it is FinancialResult.Success })
          results.filterIsInstance<FinancialResult.Failure>().forEach { assertEquals(FinancialError.INSUFFICIENT_BALANCE,it.error) }
          assertEquals(if(mode==2) 980_000L else 0L,value(e.getBalance(ids[0])))
          assertEquals(if(mode==1) 1_000_000L else 0L,value(e.getBalance(ids[1])))
          assertEquals(if(mode==2) 1 else 50,db.transactions().countAll()); assertFalse(db.transactions().hasInvalidLedger())
          println("CONCURRENCY round=$round mode=$mode passed")
        } finally { db.close() }
      }
    }
  }
}

