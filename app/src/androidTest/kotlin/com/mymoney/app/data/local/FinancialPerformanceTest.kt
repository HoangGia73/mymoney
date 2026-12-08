package com.mymoney.app.data.local

import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.platform.app.InstrumentationRegistry
import com.mymoney.app.data.local.database.MyMoneyDatabase
import com.mymoney.app.data.local.entity.*
import com.mymoney.app.data.local.seed.DatabaseSeed
import com.mymoney.app.data.repository.FinancialRepository
import com.mymoney.app.domain.finance.*
import com.mymoney.app.domain.model.*
import com.mymoney.app.model.TransactionType
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.time.*
import java.util.UUID
import kotlin.system.measureNanoTime

class FinancialPerformanceTest {
  @Test fun isolatedDatasets() = runBlocking {
    val context=InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
    val at=Instant.parse("2026-11-15T00:00:00Z")
    val salary=DatabaseSeed.accountId("salary")
    val cash=DatabaseSeed.accountId("cash")
    val pay=DatabaseSeed.categoryId(CategoryType.INCOME,"salary")
    for(size in listOf(1000,10000,50000)) {
      val file="phase37-performance-$size.db"
      context.deleteDatabase(file)
      val db=MyMoneyDatabase.configure(Room.databaseBuilder(context,MyMoneyDatabase::class.java,file)).build()
      try {
        DatabaseSeed.apply(db,at.minusSeconds(8640000))
        db.withTransaction {
          repeat(size) { i ->
            val t=at.minusSeconds((i % 60).toLong()*86400)
            // All account opening dates precede every generated transaction.
            val id=UUID.nameUUIDFromBytes("performance/$i".toByteArray()).toString()
            db.transactions().insert(TransactionEntity(id,TransactionType.INCOME,1,pay,t,createdAt=t,updatedAt=t))
            db.ledger().insertAll(listOf(LedgerEntryEntity(transactionId=id,accountId=salary,direction=LedgerDirection.IN,amount=1,createdAt=t)))
          }
        }
        val e=FinancialEngine(FinancialRepository(db),Clock.fixed(at.plusSeconds(86400),ZoneOffset.UTC))
        suspend fun bench(name:String, block:suspend ()->Unit) {
          val samples=(0 until 7).map { measureNanoTime { block() }/1_000_000.0 }.sorted()
          println("PERF size=$size operation=$name median=${samples[3]} p95=${samples[6]} max=${samples.last()} ms")
        }
        bench("overview") { assertTrue(e.getOverview() is FinancialResult.Success) }
        bench("balances") { assertTrue(e.getTotalAssets() is FinancialResult.Success) }
        bench("cycle") { assertTrue(e.getCycleTotals() is FinancialResult.Success) }
        bench("search") { db.transactions().listInRange(at.minusSeconds(86400),at.plusSeconds(1)) }
        bench("createDelete") {
          val id=UUID.randomUUID(); assertTrue(e.recordIncome(id,salary,pay,1,at) is FinancialResult.Success)
          val h=checkNotNull(db.transactions().findById(id.toString()))
          assertTrue(e.deleteTransaction(h.id,h.updatedAt) is FinancialResult.Success)
        }
        bench("transferDelete") {
          val id=UUID.randomUUID(); assertTrue(e.transfer(id,salary,cash,1,at) is FinancialResult.Success)
          val h=checkNotNull(db.transactions().findById(id.toString()))
          assertTrue(e.deleteTransfer(h.id,h.updatedAt) is FinancialResult.Success)
        }
        println("PERF size=$size databaseBytes=${context.getDatabasePath(file).length()} heapBytes=${Runtime.getRuntime().totalMemory()-Runtime.getRuntime().freeMemory()}")
      } finally { db.close(); context.deleteDatabase(file) }
    }
  }
}

