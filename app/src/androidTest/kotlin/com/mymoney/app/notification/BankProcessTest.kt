package com.mymoney.app.notification

import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.platform.app.InstrumentationRegistry
import com.mymoney.app.data.local.database.MyMoneyDatabase
import com.mymoney.app.data.local.entity.ImportState
import com.mymoney.app.model.TransactionType
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

class BankProcessTest {
  @Test fun realKill() = runBlocking {
    val args = InstrumentationRegistry.getArguments()
    assumeTrue(args.containsKey("stopAt"))
    val point = args.getString("stopAt")
    val ctx = InstrumentationRegistry.getInstrumentation().targetContext
    val file = "qa-phase43-kill.db"
    val prepare = args.getString("step") == "prepare"
    if (prepare) ctx.deleteDatabase(file)
    val db = MyMoneyDatabase.configure(Room.databaseBuilder(ctx, MyMoneyDatabase::class.java, file)).build()
    val f = ImportFixture(db, ctx)
    suspend fun waitForKill(): Nothing {
      ctx.openFileOutput("qa43-ready", 0).use { it.write(checkNotNull(point).toByteArray()); it.fd.sync() }
      awaitCancellation()
    }
    try {
      val cmd = f.draft(TransactionType.TRANSFER)
      if (prepare) {
        f.setup()
        val service = BankImports(db, afterLedger = { if (point == "ledger") waitForKill() },
          publish = { if (point == "after") waitForKill() })
        val id = service.stage(f.event(false, f.route))
        val review = f.ok(service.review(id, cmd, null))
        if (point == "before") waitForKill()
        if (point == "decision") db.withTransaction { f.ok(service.confirm(review)); waitForKill() }
        f.ok(service.confirm(review))
        error("Host marker was not reached")
      }
      val row = db.openHelper.readableDatabase.query("SELECT id FROM bank_imports").use {
        check(it.count == 1 && it.moveToFirst()); it.getString(0)
      }
      val original = f.inbox.load(f.time.toEpochMilli() + 1000).single()
      assertEquals(row, original.id)
      val queue = f.imports.observeQueue().first()
      assertEquals(3, queue.wallets.count { it.eligible && it.link != null })
      if (point == "after") {
        f.verify(1, 2, 10000, 10000, 0, 0)
        assertTrue(queue.cards.isEmpty())
      } else {
        f.verify(0, 0, 0, 20000, 0, 0)
        assertEquals(row, queue.cards.single().id)
        assertEquals(f.c, queue.cards.single().match.source?.id)
        f.ok(f.imports.confirm(f.ok(f.imports.review(row, cmd, null))))
      }
      assertEquals(row, f.imports.stage(original))
      assertEquals(ImportState.POSTED, db.imports().get(row)?.state)
      assertTrue(f.imports.observeQueue().first().cards.isEmpty())
      f.verify(1, 2, 10000, 10000, 0, 0)
    } finally { db.close() }
  }
}
