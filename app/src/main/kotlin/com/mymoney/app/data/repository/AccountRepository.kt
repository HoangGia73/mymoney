package com.mymoney.app.data.repository

import android.database.sqlite.SQLiteDatabaseCorruptException
import android.database.sqlite.SQLiteException
import androidx.room.withTransaction
import com.mymoney.app.data.local.database.MyMoneyDatabase
import com.mymoney.app.data.local.entity.AccountEntity
import com.mymoney.app.data.local.entity.AppStateEntity
import com.mymoney.app.domain.account.AccountError
import com.mymoney.app.domain.account.AccountResult
import com.mymoney.app.domain.account.AccountRuleViolation
import kotlinx.coroutines.CancellationException

/** Room access for account metadata. Financial values remain owned by FinancialEngine. */
internal class AccountRepository(private val database: MyMoneyDatabase) {
  val mappings = BankMappingStore(database.bankMappings())
  suspend fun allAccounts() = database.accounts().listAll()
  fun bankChanges() = database.invalidationTracker.createFlow("accounts", "bank_account_mappings", "app_state")
  fun observeActive() = database.accounts().observeActive()
  fun observeArchived() = database.accounts().observeArchived()
  fun observeAccount(id: String) = database.accounts().observeById(id)
  fun changes() = database.invalidationTracker.createFlow("accounts", "transactions", "ledger_entries", "categories", "bank_account_mappings")
  suspend fun page(id: String, cursor: com.mymoney.app.domain.account.HistoryCursor?, limit: Int) =
    database.transactions().accountPage(id, limit, cursor?.occurredAt?.toEpochMilli() ?: Long.MAX_VALUE,
      cursor?.createdAt?.toEpochMilli() ?: Long.MAX_VALUE, cursor?.id)
  suspend fun amounts(id: String, window: com.mymoney.app.domain.model.FinancialWindow) =
    database.transactions().accountAmounts(id, window.startInclusive, window.endExclusive)
  fun observeAppState() = database.appState().observe()

  suspend fun account(id: String) = database.accounts().findById(id)
  suspend fun activeAccounts() = database.accounts().listActive()
  suspend fun appState() = database.appState().get()
  suspend fun transactionCount() = database.transactions().countAll()
  suspend fun ledgerCount(accountId: String) = database.ledger().countForAccount(accountId)
  suspend fun nextSortOrder() = Math.incrementExact(database.accounts().maxSortOrder())
  suspend fun insert(account: AccountEntity) = database.accounts().insert(account)
  suspend fun update(account: AccountEntity) = database.accounts().update(account)
  suspend fun updateAppState(state: AppStateEntity) = database.appState().update(state)

  suspend fun <T> transaction(block: suspend () -> T): AccountResult<T> = try {
    AccountResult.Success(database.withTransaction { block() })
  } catch (cancelled: CancellationException) {
    throw cancelled
  } catch (failure: AccountRuleViolation) {
    AccountResult.Failure(failure.error)
  } catch (_: ArithmeticException) {
    AccountResult.Failure(AccountError.AMOUNT_OVERFLOW)
  } catch (_: SQLiteDatabaseCorruptException) {
    AccountResult.Failure(AccountError.DATA_INTEGRITY_ERROR)
  } catch (_: SQLiteException) {
    AccountResult.Failure(AccountError.DATABASE_ERROR)
  } catch (_: IllegalArgumentException) {
    AccountResult.Failure(AccountError.DATA_INTEGRITY_ERROR)
  } catch (_: IllegalStateException) {
    AccountResult.Failure(AccountError.DATABASE_ERROR)
  }
}
