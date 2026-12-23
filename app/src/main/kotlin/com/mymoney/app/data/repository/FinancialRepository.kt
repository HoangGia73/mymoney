package com.mymoney.app.data.repository

import android.database.sqlite.SQLiteDatabaseCorruptException
import android.database.sqlite.SQLiteException
import androidx.room.withTransaction
import com.mymoney.app.data.local.database.MyMoneyDatabase
import com.mymoney.app.data.local.database.insertTransactionWithEntries
import com.mymoney.app.data.local.entity.LedgerEntryEntity
import com.mymoney.app.data.local.entity.OperationTombstoneEntity
import com.mymoney.app.data.local.entity.TransactionEntity
import com.mymoney.app.domain.finance.FinancialError
import com.mymoney.app.domain.finance.FinancialResult
import com.mymoney.app.domain.finance.FinancialRuleViolation
import com.mymoney.app.domain.finance.requireFinancial
import com.mymoney.app.domain.model.CategoryType
import com.mymoney.app.domain.model.FinancialWindow
import kotlinx.coroutines.CancellationException
import java.time.Instant

/** Room adapter for the engine. Only the engine calls the financial write in production. */
internal class FinancialRepository(private val database: MyMoneyDatabase) {
  fun requireTransaction() = check(database.inTransaction())
  fun observeAccounts() = database.accounts().observeAll()
  fun observeCategories(type: CategoryType) = database.categories().observeByType(type)
  fun observeAccountHistory(accountId: String) = database.transactions().observeForAccount(accountId)
  fun observeTransactions(window: FinancialWindow) =
    database.transactions().observeInRange(window.startInclusive, window.endExclusive)

  fun balanceChanges() = database.invalidationTracker.createFlow("accounts", "transactions", "ledger_entries", "categories")

  suspend fun accounts() = database.accounts().listAll()
  suspend fun account(id: String) = database.accounts().findById(id)
  suspend fun category(id: String) = database.categories().findById(id)
  suspend fun transaction(id: String) = database.transactions().findById(id)
  suspend fun bankOperation(id: String) = database.imports().get(id)?.transactionId == id
  suspend fun tombstone(id: String) = database.tombstones().findById(id)
  suspend fun entries(transactionId: String) = database.ledger().listForTransaction(transactionId)
  suspend fun timeline() = database.ledger().listTimeline()
  suspend fun timeline(accountId: String) = database.ledger().listTimelineForAccount(accountId)
  suspend fun latestPostingAt(occurredAt: Instant) = database.transactions().latestPostingAt(occurredAt)
  suspend fun transactions(window: FinancialWindow) =
    database.transactions().listInRange(window.startInclusive, window.endExclusive)
  suspend fun transactions() = database.transactions().listAllChronological()
  suspend fun recent() = database.transactions().recent()
  suspend fun categoryIds() = database.transactions().categoryIds()
  suspend fun proposed(excluded: String) = database.transactions().proposed(excluded)

  // SQL narrows the candidates. Keep the exact half-open Instant comparison even for sub-ms bounds.
  suspend fun reporting(window: FinancialWindow) = database.transactions().reporting(
    window.startInclusive.storageBound(), window.endExclusive.storageBound(),
  ).asSequence().filter { it.occurredAt in window }

  private fun Instant.storageBound() = coerceIn(Instant.ofEpochMilli(Long.MIN_VALUE), Instant.ofEpochMilli(Long.MAX_VALUE)).toEpochMilli()

  suspend fun validateStorage() {
    requireFinancial(!database.accounts().hasInvalidOpeningBalance(), FinancialError.DATA_INTEGRITY_ERROR)
    requireFinancial(!database.transactions().hasInvalidLedger(), FinancialError.DATA_INTEGRITY_ERROR)
  }

  suspend fun insertPosting(header: TransactionEntity, entries: List<LedgerEntryEntity>) =
    database.insertTransactionWithEntries(header, entries)

  suspend fun replacePosting(header: TransactionEntity, entries: List<LedgerEntryEntity>) {
    database.ledger().deleteForTransaction(header.id)
    requireFinancial(database.transactions().update(header) == 1, FinancialError.DATABASE_ERROR)
    database.ledger().insertAll(entries)
  }

  suspend fun deletePosting(header: TransactionEntity, entries: List<LedgerEntryEntity>, deletedAt: Instant) {
    database.tombstones().insert(
      OperationTombstoneEntity(
        operationId = header.id,
        type = header.type,
        amount = header.amount,
        categoryId = header.categoryId,
        occurredAt = header.occurredAt,
        note = header.note,
        accountDirections = encodeDirections(entries.associate { it.accountId to it.direction.name }),
        deletedAt = deletedAt,
      ),
    )
    requireFinancial(database.transactions().deleteById(header.id) == 1, FinancialError.DATABASE_ERROR)
  }

  private fun encodeDirections(directions: Map<String, String>): String =
    directions.toSortedMap().entries.joinToString("|") { (account, direction) -> "$account:$direction" }

  suspend fun <T> transaction(block: suspend () -> T): FinancialResult<T> = withFinancialResult {
    database.withTransaction { block() }
  }

  suspend fun <T> withFinancialResult(block: suspend () -> T): FinancialResult<T> = try {
    FinancialResult.Success(block())
  } catch (cancelled: CancellationException) {
    throw cancelled
  } catch (failure: FinancialRuleViolation) {
    FinancialResult.Failure(failure.error)
  } catch (_: ArithmeticException) {
    FinancialResult.Failure(FinancialError.DATA_INTEGRITY_ERROR)
  } catch (_: IllegalArgumentException) {
    FinancialResult.Failure(FinancialError.DATA_INTEGRITY_ERROR)
  } catch (_: SQLiteDatabaseCorruptException) {
    FinancialResult.Failure(FinancialError.DATA_INTEGRITY_ERROR)
  } catch (_: SQLiteException) {
    FinancialResult.Failure(FinancialError.DATABASE_ERROR)
  } catch (_: IllegalStateException) {
    FinancialResult.Failure(FinancialError.DATABASE_ERROR)
  }
}
