package com.mymoney.app.domain.account

import com.mymoney.app.data.local.entity.AccountEntity
import com.mymoney.app.data.local.entity.AppStateEntity
import com.mymoney.app.data.local.seed.DatabaseSeed
import com.mymoney.app.data.repository.AccountRepository
import com.mymoney.app.domain.finance.FinancialEngine
import com.mymoney.app.domain.finance.FinancialResult
import com.mymoney.app.domain.model.FinanceZone
import com.mymoney.app.model.TransactionType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

internal class AccountManagementUseCase(
  private val repository: AccountRepository,
  private val engine: FinancialEngine,
  private val clock: Clock = Clock.systemUTC(),
) {
  fun observeSetupComplete(): Flow<Boolean?> = repository.observeAppState().map { it?.accountSetupComplete }

  fun observeWallet(): Flow<AccountResult<WalletSnapshot>> =
    engine.observeOverview(engine.cycles.current()).map { result ->
      when (result) {
        is FinancialResult.Failure -> AccountResult.Failure(result.error.toAccountError())
        is FinancialResult.Success -> AccountResult.Success(WalletSnapshot(
          result.value.accounts.map { account ->
            ManagedAccount(account.id, account.name, account.description, account.type,
              account.openingBalance, account.openingAt, account.icon, account.color,
              true, account.sortOrder, account.balance)
          },
          result.value.totalAssets,
        ))
      }
    }.catch { emit(AccountResult.Failure(AccountError.DATABASE_ERROR)) }

  fun observeArchived(): Flow<AccountResult<List<ManagedAccount>>> =
    combine(repository.observeArchived(), engine.observeBalances()) { accounts, balances ->
      when (balances) {
        is FinancialResult.Failure -> AccountResult.Failure(balances.error.toAccountError())
        is FinancialResult.Success -> AccountResult.Success(
          accounts.map { it.toManaged(balances.value.byAccount[it.id] ?: 0L) },
        )
      }
    }.catch { emit(AccountResult.Failure(AccountError.DATABASE_ERROR)) }

  fun observeDetail(accountId: String): Flow<AccountResult<AccountDetail>> =
    combine(repository.observeAccount(accountId), repository.observeHistory(accountId), engine.observeBalances()) {
        account, records, balances ->
      if (account == null) return@combine AccountResult.Failure(AccountError.ACCOUNT_NOT_FOUND)
      if (balances is FinancialResult.Failure) return@combine AccountResult.Failure(balances.error.toAccountError())
      balances as FinancialResult.Success
      try {
        val window = engine.cycles.current()
        var income = 0L
        var expense = 0L
        records.filter { it.occurredAt >= window.startInclusive && it.occurredAt < window.endExclusive }.forEach { item ->
          when (item.type) {
            TransactionType.INCOME -> income = Math.addExact(income, item.amount)
            TransactionType.EXPENSE -> expense = Math.addExact(expense, item.amount)
            TransactionType.TRANSFER, TransactionType.ADJUSTMENT -> Unit
          }
        }
        AccountResult.Success(
          AccountDetail(
            account.toManaged(balances.value.byAccount[account.id] ?: throw ArithmeticException()),
            income,
            expense,
            records.map { AccountHistoryItem(it.id, it.type, it.amount, it.occurredAt, it.note, it.direction, it.counterpartyName) },
            records.isEmpty(),
          ),
        )
      } catch (_: ArithmeticException) {
        AccountResult.Failure(AccountError.DATA_INTEGRITY_ERROR)
      }
    }.catch { emit(AccountResult.Failure(AccountError.DATABASE_ERROR)) }

  suspend fun setupDefaultAccounts(balances: Map<String, Long>, openingDate: LocalDate): AccountResult<Unit> =
    repository.transaction {
      val state = repository.appState() ?: throw AccountRuleViolation(AccountError.DATA_INTEGRITY_ERROR)
      requireAccount(!state.accountSetupComplete, AccountError.SETUP_ALREADY_COMPLETE)
      requireAccount(repository.transactionCount() == 0, AccountError.DATABASE_HAS_HISTORY)
      validateDate(openingDate)
      val required = listOf("salary", "savings", "spending", "cash").map(DatabaseSeed::accountId)
      requireAccount(balances.keys == required.toSet(), AccountError.DATA_INTEGRITY_ERROR)
      balances.values.fold(0L) { sum, value ->
        requireAccount(value >= 0L, AccountError.INVALID_OPENING_BALANCE)
        Math.addExact(sum, value)
      }
      val now = now()
      val openingAt = openingDate.atStartOfDay(FinanceZone).toInstant()
      required.forEach { id ->
        val account = repository.account(id) ?: throw AccountRuleViolation(AccountError.DATA_INTEGRITY_ERROR)
        requireAccount(repository.ledgerCount(id) == 0, AccountError.DATABASE_HAS_HISTORY)
        requireAccount(repository.update(account.copy(openingBalance = balances.getValue(id), openingAt = openingAt, updatedAt = now)) == 1, AccountError.DATABASE_ERROR)
      }
      requireAccount(repository.updateAppState(state.copy(accountSetupComplete = true, updatedAt = now)) == 1, AccountError.DATABASE_ERROR)
    }

  suspend fun addAccount(draft: AccountDraft): AccountResult<String> = repository.transaction {
    validateDraft(draft)
    val total = engine.getTotalAssets().valueOrThrow()
    Math.addExact(total, draft.openingBalance)
    val now = now()
    val id = UUID.randomUUID().toString()
    repository.insert(
      AccountEntity(
        id = id,
        name = draft.name.trim(),
        description = draft.description?.trim()?.takeIf(String::isNotEmpty),
        type = draft.type,
        openingBalance = draft.openingBalance,
        openingAt = draft.openingDate.atStartOfDay(FinanceZone).toInstant(),
        icon = draft.icon,
        color = draft.color,
        sortOrder = repository.nextSortOrder(),
        createdAt = now,
        updatedAt = now,
      ),
    )
    id
  }

  suspend fun updateAccount(accountId: String, draft: AccountDraft): AccountResult<Unit> = repository.transaction {
    validateDraft(draft)
    val account = repository.account(accountId) ?: throw AccountRuleViolation(AccountError.ACCOUNT_NOT_FOUND)
    val changedFinancial = account.type != draft.type || account.openingBalance != draft.openingBalance ||
      account.openingAt != draft.openingDate.atStartOfDay(FinanceZone).toInstant()
    if (changedFinancial) {
      requireAccount(repository.ledgerCount(accountId) == 0, AccountError.ACCOUNT_HAS_HISTORY)
      val total = engine.getTotalAssets().valueOrThrow()
      Math.addExact(Math.subtractExact(total, account.openingBalance), draft.openingBalance)
    }
    requireAccount(
      repository.update(
        account.copy(
          name = draft.name.trim(),
          description = draft.description?.trim()?.takeIf(String::isNotEmpty),
          type = draft.type,
          openingBalance = draft.openingBalance,
          openingAt = draft.openingDate.atStartOfDay(FinanceZone).toInstant(),
          icon = draft.icon,
          color = draft.color,
          updatedAt = now(),
        ),
      ) == 1,
      AccountError.DATABASE_ERROR,
    )
  }

  suspend fun archive(accountId: String): AccountResult<Unit> = repository.transaction {
    val account = repository.account(accountId) ?: throw AccountRuleViolation(AccountError.ACCOUNT_NOT_FOUND)
    requireAccount(account.isActive, AccountError.ACCOUNT_NOT_FOUND)
    requireAccount(engine.getBalance(accountId).valueOrThrow() == 0L, AccountError.NON_ZERO_BALANCE)
    requireAccount(repository.update(account.copy(isActive = false, updatedAt = now())) == 1, AccountError.DATABASE_ERROR)
  }

  suspend fun restore(accountId: String): AccountResult<Unit> = repository.transaction {
    val account = repository.account(accountId) ?: throw AccountRuleViolation(AccountError.ACCOUNT_NOT_FOUND)
    requireAccount(repository.update(account.copy(isActive = true, updatedAt = now())) == 1, AccountError.DATABASE_ERROR)
  }

  suspend fun move(accountId: String, offset: Int): AccountResult<Unit> = repository.transaction {
    requireAccount(offset == -1 || offset == 1, AccountError.DATA_INTEGRITY_ERROR)
    val accounts = repository.activeAccounts()
    val index = accounts.indexOfFirst { it.id == accountId }
    requireAccount(index >= 0, AccountError.ACCOUNT_NOT_FOUND)
    val otherIndex = index + offset
    if (otherIndex !in accounts.indices) return@transaction
    val current = accounts[index]
    val other = accounts[otherIndex]
    val updatedAt = now()
    requireAccount(repository.update(current.copy(sortOrder = other.sortOrder, updatedAt = updatedAt)) == 1, AccountError.DATABASE_ERROR)
    requireAccount(repository.update(other.copy(sortOrder = current.sortOrder, updatedAt = updatedAt)) == 1, AccountError.DATABASE_ERROR)
  }

  private fun validateDraft(draft: AccountDraft) {
    requireAccount(draft.name.isNotBlank(), AccountError.INVALID_NAME)
    requireAccount(draft.openingBalance >= 0L, AccountError.INVALID_OPENING_BALANCE)
    validateDate(draft.openingDate)
  }

  private fun validateDate(date: LocalDate) {
    requireAccount(!date.isAfter(LocalDate.now(clock.withZone(FinanceZone))), AccountError.INVALID_OPENING_DATE)
  }

  private fun now(): Instant = Instant.ofEpochMilli(clock.millis())

  private fun FinancialResult<Long>.valueOrThrow(): Long = when (this) {
    is FinancialResult.Success -> value
    is FinancialResult.Failure -> throw AccountRuleViolation(error.toAccountError())
  }

  private fun AccountEntity.toManaged(balance: Long) = ManagedAccount(
    id, name, description, type, openingBalance, openingAt, icon, color, isActive, sortOrder, balance,
  )
}

private fun com.mymoney.app.domain.finance.FinancialError.toAccountError(): AccountError = when (this) {
  com.mymoney.app.domain.finance.FinancialError.ACCOUNT_NOT_FOUND -> AccountError.ACCOUNT_NOT_FOUND
  com.mymoney.app.domain.finance.FinancialError.AMOUNT_OVERFLOW -> AccountError.AMOUNT_OVERFLOW
  com.mymoney.app.domain.finance.FinancialError.DATA_INTEGRITY_ERROR -> AccountError.DATA_INTEGRITY_ERROR
  else -> AccountError.DATABASE_ERROR
}
