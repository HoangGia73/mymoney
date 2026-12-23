package com.mymoney.app.domain.finance

import com.mymoney.app.data.local.entity.AccountEntity
import com.mymoney.app.data.local.entity.LedgerEntryEntity
import com.mymoney.app.data.local.entity.TransactionEntity
import com.mymoney.app.data.repository.FinancialRepository
import com.mymoney.app.domain.finance.FinancialError.*
import com.mymoney.app.domain.model.CategoryType
import com.mymoney.app.domain.model.FinancialWindow
import com.mymoney.app.domain.model.LedgerDirection
import com.mymoney.app.domain.model.TransactionSource
import com.mymoney.app.model.TransactionType
import com.mymoney.app.domain.transaction.TransactionDraft
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transformLatest
import java.time.Clock
import java.time.Instant
import java.util.UUID

internal class FinancialEngine(
  private val repository: FinancialRepository,
  private val clock: Clock = Clock.systemUTC(),
) {
  val cycles = FinancialCycleCalculator(clock)

  suspend fun recordIncome(
    operationId: UUID, accountId: String, categoryId: String, amount: Long, occurredAt: Instant, note: String? = null,
  ): FinancialResult<PostingReceipt> = post(
    Posting(operationId, TransactionType.INCOME, amount, occurredAt, note, categoryId, mapOf(accountId to LedgerDirection.IN)),
  )

  suspend fun recordExpense(
    operationId: UUID, accountId: String, categoryId: String, amount: Long, occurredAt: Instant, note: String? = null,
  ): FinancialResult<PostingReceipt> = post(
    Posting(operationId, TransactionType.EXPENSE, amount, occurredAt, note, categoryId, mapOf(accountId to LedgerDirection.OUT)),
  )

  suspend fun transfer(
    operationId: UUID, sourceId: String, destinationId: String, amount: Long, occurredAt: Instant, note: String? = null,
  ): FinancialResult<PostingReceipt> = post(
    Posting(
      operationId, TransactionType.TRANSFER, amount, occurredAt, note, null,
      mapOf(sourceId to LedgerDirection.OUT, destinationId to LedgerDirection.IN),
    ),
  )

  suspend fun adjustBalance(
    operationId: UUID,
    accountId: String,
    actualBalance: Long,
    reason: String,
  ): FinancialResult<AdjustmentReceipt> = repository.transaction {
    requireFinancial(actualBalance >= 0L, INVALID_AMOUNT)
    requireFinancial(reason.isNotBlank(), ADJUSTMENT_REASON_REQUIRED)
    val account = repository.account(accountId) ?: throw FinancialRuleViolation(ACCOUNT_NOT_FOUND)
    requireFinancial(account.isActive, ACCOUNT_INACTIVE)
    repository.validateStorage()
    val current = BalanceCalculator.balance(account.openingBalance, account.openingAt, repository.timeline(accountId))
    val difference = Math.subtractExact(actualBalance, current)
    if (difference == 0L) return@transaction AdjustmentReceipt(null, 0L, current)
    val direction = if (difference > 0L) LedgerDirection.IN else LedgerDirection.OUT
    val amount = if (difference > 0L) difference else Math.negateExact(difference)
    val result = postWithinTransaction(
      Posting(operationId, TransactionType.ADJUSTMENT, amount, now(), reason.trim(), null, mapOf(accountId to direction)),
    )
    AdjustmentReceipt(result.operationId.toString(), difference, actualBalance)
  }

  private fun TransactionEntity.requireEditable() {
    requireFinancial(source == TransactionSource.MANUAL || externalReference?.startsWith("bank-v1:") == true,
      UNSUPPORTED_TRANSACTION)
  }

  suspend fun editTransaction(
    transactionId: String,
    expectedUpdatedAt: Instant,
    accountId: String,
    categoryId: String,
    amount: Long,
    occurredAt: Instant,
    note: String? = null,
  ): FinancialResult<EditReceipt> = repository.transaction {
    val original = repository.transaction(transactionId) ?: throw FinancialRuleViolation(UNSUPPORTED_TRANSACTION)
    original.requireEditable()
    requireFinancial(original.updatedAt == expectedUpdatedAt, STALE_TRANSACTION)
    requireFinancial(original.type == TransactionType.INCOME || original.type == TransactionType.EXPENSE, UNSUPPORTED_TRANSACTION)
    requireFinancial(amount > 0L, INVALID_AMOUNT)
    validateTime(occurredAt)
    repository.validateStorage()
    val originalEntries = repository.entries(transactionId)
    requireFinancial(originalEntries.size == 1, DATA_INTEGRITY_ERROR)
    val oldEntry = originalEntries.single()
    val oldAccount = repository.account(oldEntry.accountId) ?: throw FinancialRuleViolation(DATA_INTEGRITY_ERROR)
    val target = repository.account(accountId) ?: throw FinancialRuleViolation(ACCOUNT_NOT_FOUND)
    val financialChange = amount != original.amount || accountId != oldEntry.accountId || occurredAt != original.occurredAt
    requireFinancial(!financialChange || oldAccount.isActive, ACCOUNT_INACTIVE)
    requireFinancial(target.isActive, ACCOUNT_INACTIVE)
    requireFinancial(occurredAt >= target.openingAt, BEFORE_ACCOUNT_OPENING)
    val candidate = original.copy(
      amount = amount,
      categoryId = categoryId,
      occurredAt = occurredAt,
      note = note?.trim()?.takeIf(String::isNotEmpty),
      updatedAt = nextUpdatedAt(original.updatedAt),
    )
    validateCategory(Posting(UUID.fromString(transactionId), original.type, amount, occurredAt, candidate.note, categoryId, emptyMap()))
    val direction = if (original.type == TransactionType.INCOME) LedgerDirection.IN else LedgerDirection.OUT
    val candidateEntry = oldEntry.copy(accountId = accountId, direction = direction, amount = amount)
    validateReplacement(transactionId, candidate, candidateEntry)
    repository.replacePosting(candidate, listOf(candidateEntry))
    EditReceipt(transactionId, candidate.updatedAt)
  }

  suspend fun deleteTransaction(
    transactionId: String,
    expectedUpdatedAt: Instant,
  ): FinancialResult<DeleteReceipt> = repository.transaction {
    val header = repository.transaction(transactionId) ?: throw FinancialRuleViolation(UNSUPPORTED_TRANSACTION)
    header.requireEditable()
    requireFinancial(header.updatedAt == expectedUpdatedAt, STALE_TRANSACTION)
    requireFinancial(header.type == TransactionType.INCOME || header.type == TransactionType.EXPENSE, UNSUPPORTED_TRANSACTION)
    repository.validateStorage()
    val entries = repository.entries(transactionId)
    requireFinancial(entries.size == 1, DATA_INTEGRITY_ERROR)
    validateRemoval(transactionId, entries.single().accountId)
    repository.deletePosting(header, entries, now())
    DeleteReceipt(transactionId)
  }

  suspend fun editTransfer(
    transactionId: String,
    expectedUpdatedAt: Instant,
    sourceId: String,
    destinationId: String,
    amount: Long,
    occurredAt: Instant,
    note: String? = null,
  ): FinancialResult<EditReceipt> = repository.transaction {
    val original = repository.transaction(transactionId) ?: throw FinancialRuleViolation(UNSUPPORTED_TRANSACTION)
    original.requireEditable()
    requireFinancial(original.updatedAt == expectedUpdatedAt, STALE_TRANSACTION)
    requireFinancial(original.type == TransactionType.TRANSFER, UNSUPPORTED_TRANSACTION)
    requireFinancial(sourceId != destinationId, SAME_ACCOUNT_TRANSFER)
    requireFinancial(amount > 0L, INVALID_AMOUNT)
    validateTime(occurredAt)
    repository.validateStorage()
    val oldEntries = repository.entries(transactionId)
    requireFinancial(oldEntries.size == 2 && oldEntries.map { it.direction }.toSet() == LedgerDirection.entries.toSet(), DATA_INTEGRITY_ERROR)
    val oldAccounts = oldEntries.map { it.accountId }
    val accounts = repository.accounts().associateBy(AccountEntity::id)
    val source = accounts[sourceId] ?: throw FinancialRuleViolation(ACCOUNT_NOT_FOUND)
    val destination = accounts[destinationId] ?: throw FinancialRuleViolation(ACCOUNT_NOT_FOUND)
    requireFinancial(source.isActive && destination.isActive, ACCOUNT_INACTIVE)
    requireFinancial(oldAccounts.all { accounts[it]?.isActive == true }, ACCOUNT_INACTIVE)
    requireFinancial(occurredAt >= source.openingAt && occurredAt >= destination.openingAt, BEFORE_ACCOUNT_OPENING)
    val candidate = original.copy(
      amount = amount,
      occurredAt = occurredAt,
      note = note?.trim()?.takeIf(String::isNotEmpty),
      updatedAt = nextUpdatedAt(original.updatedAt),
    )
    val entries = listOf(
      oldEntries.first { it.direction == LedgerDirection.OUT }.copy(accountId = sourceId, amount = amount),
      oldEntries.first { it.direction == LedgerDirection.IN }.copy(accountId = destinationId, amount = amount),
    )
    val proposed = repository.timeline().filterNot { it.transactionId == transactionId } + entries.map {
      LedgerMovement(it.accountId, transactionId, occurredAt, candidate.createdAt, it.direction, amount)
    }
    validateProposedBalances(accounts.values.toList(), proposed)
    validateProposedTotals(transactionId, candidate)
    repository.replacePosting(candidate, entries)
    EditReceipt(transactionId, candidate.updatedAt)
  }

  suspend fun deleteTransfer(transactionId: String, expectedUpdatedAt: Instant): FinancialResult<DeleteReceipt> = repository.transaction {
    val header = repository.transaction(transactionId) ?: throw FinancialRuleViolation(UNSUPPORTED_TRANSACTION)
    header.requireEditable()
    requireFinancial(header.updatedAt == expectedUpdatedAt, STALE_TRANSACTION)
    requireFinancial(header.type == TransactionType.TRANSFER, UNSUPPORTED_TRANSACTION)
    repository.validateStorage()
    val entries = repository.entries(transactionId)
    requireFinancial(entries.size == 2 && entries.map { it.direction }.toSet() == LedgerDirection.entries.toSet(), DATA_INTEGRITY_ERROR)
    val accounts = repository.accounts()
    val proposed = repository.timeline().filterNot { it.transactionId == transactionId }
    val balances = validateProposedBalances(accounts, proposed)
    entries.forEach { entry ->
      val account = accounts.find { it.id == entry.accountId } ?: throw FinancialRuleViolation(DATA_INTEGRITY_ERROR)
      requireFinancial(account.isActive || balances.getValue(account.id) == 0L, ACCOUNT_INACTIVE)
    }
    validateProposedTotals(transactionId)
    repository.deletePosting(header, entries, now())
    DeleteReceipt(transactionId)
  }

  suspend fun getBalance(accountId: String): FinancialResult<Long> = readBalance(accountId, asOf = null)

  suspend fun getBalanceAt(accountId: String, asOf: Instant): FinancialResult<Long> = readBalance(accountId, asOf)

  suspend fun getTotalAssets(): FinancialResult<Long> = repository.transaction { snapshot().totalAssets }

  fun observeBalances(): Flow<FinancialResult<BalanceSnapshot>> = repository.balanceChanges()
    .map { repository.transaction { snapshot() } }
    .catch { failure -> emit(repository.withFinancialResult { throw failure }) }
    .distinctUntilChanged()

  fun observeOverview(window: FinancialWindow): Flow<FinancialResult<FinancialOverview>> = repository.balanceChanges()
    .map { repository.transaction { overview(window) } }
    .catch { failure -> emit(repository.withFinancialResult { throw failure }) }
    .distinctUntilChanged()

  // UI collectors must not present the previous balance as current while replay is pending.
  // Only reads use latest-wins cancellation. Financial commands retain their transaction lifetime.
  @OptIn(ExperimentalCoroutinesApi::class)
  fun overviewState(window: FinancialWindow): Flow<FinancialResult<FinancialOverview>?> =
    repository.balanceChanges().transformLatest {
      emit(null)
      emit(getOverview(window))
    }.catch { failure -> emit(repository.withFinancialResult { throw failure }) }

  suspend fun getOverview(window: FinancialWindow = cycles.current()): FinancialResult<FinancialOverview> =
    repository.transaction { overview(window) }

  private suspend fun overview(window: FinancialWindow): FinancialOverview {
    requireFinancial(window.startInclusive < window.endExclusive, INVALID_TRANSACTION_DATE)
    val accounts = repository.accounts()
    val balances = snapshot(accounts)
    requireFinancial(accounts.filterNot { it.isActive }.all { balances.byAccount[it.id] == 0L }, DATA_INTEGRITY_ERROR)
    val byId = accounts.associateBy(AccountEntity::id)
    val active = accounts.filter(AccountEntity::isActive).map { account ->
      OverviewAccount(account.id, account.name, account.description, account.type,
        balances.byAccount.getValue(account.id), account.openingBalance, account.openingAt,
        account.icon, account.color, account.sortOrder)
    }
    val categories = repository.categoryIds().associateWith { id ->
      repository.category(id) ?: throw FinancialRuleViolation(DATA_INTEGRITY_ERROR)
    }
    val inWindow = repository.reporting(window)
    var income = 0L
    var expense = 0L
    val expenseGroups = linkedMapOf<String, Long>()
    inWindow.forEach { header ->
      when (header.type) {
        TransactionType.INCOME -> income = Math.addExact(income, header.amount)
        TransactionType.EXPENSE -> {
          expense = Math.addExact(expense, header.amount)
          val categoryId = header.categoryId ?: throw FinancialRuleViolation(DATA_INTEGRITY_ERROR)
          expenseGroups[categoryId] = Math.addExact(expenseGroups[categoryId] ?: 0L, header.amount)
        }
        TransactionType.TRANSFER, TransactionType.ADJUSTMENT -> Unit
      }
    }
    val recent = repository.recent().map { header ->
      val entries = repository.entries(header.id)
      val source = entries.firstOrNull { it.direction == LedgerDirection.OUT } ?: entries.firstOrNull()
      val destination = entries.firstOrNull { it.direction == LedgerDirection.IN }
      val sourceName = source?.accountId?.let { byId[it]?.name } ?: throw FinancialRuleViolation(DATA_INTEGRITY_ERROR)
      val label = if (header.type == TransactionType.TRANSFER) {
        val destinationName = destination?.accountId?.let { byId[it]?.name }
          ?: throw FinancialRuleViolation(DATA_INTEGRITY_ERROR)
        "$sourceName → $destinationName"
      } else sourceName
      OverviewTransaction(
        header.id, header.type, header.amount, header.occurredAt,
        header.note ?: header.categoryId?.let { categories[it]?.name } ?: header.type.label,
        label,
      )
    }
    val groups = expenseGroups.map { (id, amount) ->
      val category = categories[id] ?: throw FinancialRuleViolation(DATA_INTEGRITY_ERROR)
      OverviewCategory(id, category.name, amount, category.color)
    }.sortedWith(compareByDescending<OverviewCategory> { it.amount }.thenBy { it.id })
    return FinancialOverview(window, balances.totalAssets, active, income, expense, recent, groups)
  }

  suspend fun getCycleTotals(window: FinancialWindow = cycles.current()): FinancialResult<CycleTotals> =
    repository.transaction {
      repository.validateStorage()
      cycleTotals(window)
    }

  private suspend fun readBalance(accountId: String, asOf: Instant?): FinancialResult<Long> = repository.transaction {
    val account = repository.account(accountId) ?: throw FinancialRuleViolation(ACCOUNT_NOT_FOUND)
    repository.validateStorage()
    BalanceCalculator.balance(account.openingBalance, account.openingAt, repository.timeline(accountId), asOf)
  }

  suspend fun getBalances() = repository.transaction { snapshot() }

  private suspend fun snapshot(existing: List<AccountEntity>? = null): BalanceSnapshot {
    repository.validateStorage()
    val accounts = existing ?: repository.accounts()
    val timelines = repository.timeline().groupBy(LedgerMovement::accountId)
    return balances(accounts, timelines)
  }

  private fun balances(
    accounts: List<AccountEntity>, timelines: Map<String, List<LedgerMovement>>,
  ): BalanceSnapshot {
    val byAccount = accounts.associate { account ->
      account.id to BalanceCalculator.balance(account.openingBalance, account.openingAt, timelines[account.id].orEmpty())
    }
    requireFinancial(byAccount.keys.containsAll(timelines.keys), DATA_INTEGRITY_ERROR)
    return BalanceSnapshot(byAccount, BalanceCalculator.total(byAccount.values))
  }

  private suspend fun post(posting: Posting): FinancialResult<PostingReceipt> = repository.transaction {
    postWithinTransaction(posting)
  }

  private suspend fun postWithinTransaction(posting: Posting): PostingReceipt {
    val id = posting.id.toString()
    val previous = repository.transaction(id)
    if (previous != null) return replay(posting, previous)
    val deleted = repository.tombstone(id)
    if (deleted != null) {
      requireFinancial(repository.bankOperation(id) == (posting.source == TransactionSource.BANK_NOTIFICATION),
        DUPLICATE_OPERATION_CONFLICT)
      requireFinancial(
        deleted.type == posting.type && deleted.amount == posting.amount && deleted.categoryId == posting.categoryId &&
          deleted.occurredAt == posting.occurredAt && deleted.note == posting.note &&
          deleted.accountDirections == encodeDirections(posting.directions),
        DUPLICATE_OPERATION_CONFLICT,
      )
      return posting.receipt()
    }

    val plan = prepare(posting)
    repository.insertPosting(plan.header, plan.entries)
    return posting.receipt()
  }

  private data class Plan(
    val header: TransactionEntity, val entries: List<LedgerEntryEntity>, val balances: BalanceSnapshot,
  )

  private fun bankPosting(id: UUID, reference: String, draft: TransactionDraft): Posting {
    requireFinancial(reference.isNotBlank(), DUPLICATE_OPERATION_CONFLICT)
    val legs = when (draft.type) {
      TransactionType.INCOME -> mapOf(draft.accountId to LedgerDirection.IN)
      TransactionType.EXPENSE -> mapOf(draft.accountId to LedgerDirection.OUT)
      TransactionType.TRANSFER -> mapOf(draft.accountId to LedgerDirection.OUT,
        (draft.destinationId ?: throw FinancialRuleViolation(ACCOUNT_NOT_FOUND)) to LedgerDirection.IN)
      TransactionType.ADJUSTMENT -> throw FinancialRuleViolation(UNSUPPORTED_TRANSACTION)
    }
    return Posting(id, draft.type, draft.amount, draft.occurredAt, draft.note?.trim()?.ifEmpty { null },
      draft.categoryId, legs, reference)
  }

  suspend fun previewBank(id: UUID, reference: String, draft: TransactionDraft) = repository.transaction {
    prepare(bankPosting(id, reference, draft)).balances
  }

  // Called inside the import repository's Room transaction. Propagate any failure to its outer rollback.
  suspend fun postBank(id: UUID, reference: String, draft: TransactionDraft): PostingReceipt {
    repository.requireTransaction()
    return postWithinTransaction(bankPosting(id, reference, draft))
  }

  private suspend fun prepare(posting: Posting): Plan {
    val id = posting.id.toString()
    requireFinancial(posting.amount > 0L, INVALID_AMOUNT)
    requireFinancial(posting.type != TransactionType.TRANSFER || posting.directions.size == 2, SAME_ACCOUNT_TRANSFER)
    val now = now()
    requireFinancial(posting.occurredAt <= now, INVALID_TRANSACTION_DATE)
    validateStoredTime(posting.occurredAt)
    repository.validateStorage()
    val accounts = repository.accounts()
    val byId = accounts.associateBy(AccountEntity::id)
    val affected = posting.directions.keys.map { accountId ->
      val account = byId[accountId] ?: throw FinancialRuleViolation(ACCOUNT_NOT_FOUND)
      requireFinancial(account.isActive, ACCOUNT_INACTIVE)
      requireFinancial(posting.occurredAt >= account.openingAt, BEFORE_ACCOUNT_OPENING)
      account
    }
    validateCategory(posting)

    val timelines = repository.timeline().groupBy(LedgerMovement::accountId)
    val before = balances(accounts, timelines)
    val createdAt = nextCreatedAt(now, repository.latestPostingAt(posting.occurredAt))
    val updated = before.byAccount.toMutableMap()
    for (account in affected) {
      val direction = posting.directions.getValue(account.id)
      requireFinancial(direction != LedgerDirection.OUT || posting.amount <= updated.getValue(account.id), INSUFFICIENT_BALANCE)
      val movement = LedgerMovement(account.id, id, posting.occurredAt, createdAt, direction, posting.amount)
      updated[account.id] = checkProposedAmount {
        val history = timelines[account.id].orEmpty()
        // nextCreatedAt places this movement after every tie. All earlier prefixes were checked above.
        if (history.none { it.occurredAt > posting.occurredAt }) {
          val current = updated.getValue(account.id)
          if (direction == LedgerDirection.IN) Math.addExact(current, posting.amount)
          else Math.subtractExact(current, posting.amount)
        } else {
          BalanceCalculator.projectedBalance(account.openingBalance, account.openingAt, history + movement)
        }
      }
    }
    val totalAfter = checkProposedAmount { BalanceCalculator.total(updated.values) }
    validateTotals(posting, before.totalAssets, totalAfter)

    val header = TransactionEntity(
      id = id, type = posting.type, amount = posting.amount, categoryId = posting.categoryId,
      source = posting.source, externalReference = posting.reference,
      occurredAt = posting.occurredAt, note = posting.note, createdAt = createdAt, updatedAt = createdAt,
    )
    val entries = posting.directions.map { (accountId, direction) ->
      LedgerEntryEntity(transactionId = id, accountId = accountId, direction = direction, amount = posting.amount, createdAt = createdAt)
    }
    return Plan(header, entries, BalanceSnapshot(updated, totalAfter))
  }

  private suspend fun replay(posting: Posting, previous: TransactionEntity): PostingReceipt {
    val entries = repository.entries(previous.id)
    val expectedCount = if (previous.type == TransactionType.TRANSFER) 2 else 1
    requireFinancial(entries.size == expectedCount && entries.all { it.amount == previous.amount }, DATA_INTEGRITY_ERROR)
    requireFinancial(
      previous.type == posting.type && previous.amount == posting.amount && previous.occurredAt == posting.occurredAt &&
        previous.categoryId == posting.categoryId && previous.note == posting.note &&
        previous.source == posting.source && previous.externalReference == posting.reference &&
        entries.associate { it.accountId to it.direction } == posting.directions,
      DUPLICATE_OPERATION_CONFLICT,
    )
    return posting.receipt()
  }

  private fun validateStoredTime(instant: Instant) {
    requireFinancial(instant.nano % 1_000_000 == 0, INVALID_TRANSACTION_DATE)
    try {
      instant.toEpochMilli()
    } catch (_: ArithmeticException) {
      throw FinancialRuleViolation(INVALID_TRANSACTION_DATE)
    }
  }

  private suspend fun validateCategory(posting: Posting) {
    if (posting.type == TransactionType.TRANSFER || posting.type == TransactionType.ADJUSTMENT) {
      requireFinancial(posting.categoryId == null, INVALID_CATEGORY)
      return
    }
    val categoryId = posting.categoryId ?: throw FinancialRuleViolation(INVALID_CATEGORY)
    val category = repository.category(categoryId) ?: throw FinancialRuleViolation(INVALID_CATEGORY)
    requireFinancial(category.isActive, INVALID_CATEGORY)
    val expected = if (posting.type == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
    requireFinancial(category.type == expected, CATEGORY_TYPE_MISMATCH)
  }

  // created_at is the booking time. Advance it within an occurrence bucket so an accepted
  // posting always follows older ones at that same occurred_at, even within one clock tick.
  private fun nextCreatedAt(now: Instant, latest: Instant?): Instant {
    val time = Instant.ofEpochMilli(now.toEpochMilli())
    if (latest == null || latest < time) return time
    return Instant.ofEpochMilli(Math.incrementExact(latest.toEpochMilli()))
  }

  private suspend fun validateTotals(posting: Posting, totalBefore: Long, totalAfter: Long) {
    if (posting.type == TransactionType.TRANSFER) {
      requireFinancial(totalBefore == totalAfter, DATA_INTEGRITY_ERROR)
      return
    }
    if (posting.type == TransactionType.ADJUSTMENT) return
    val totals = cycleTotals(cycles.containing(posting.occurredAt))
    checkProposedAmount {
      when (posting.type) {
        TransactionType.INCOME -> Math.addExact(totals.income, posting.amount)
        TransactionType.EXPENSE -> Math.addExact(totals.expense, posting.amount)
        TransactionType.TRANSFER, TransactionType.ADJUSTMENT -> error("Non-reporting posting")
      }
    }
  }

  private suspend fun cycleTotals(window: FinancialWindow): CycleTotals {
    requireFinancial(window.startInclusive < window.endExclusive, INVALID_TRANSACTION_DATE)
    validateStoredTime(window.startInclusive)
    validateStoredTime(window.endExclusive)
    var income = 0L
    var expense = 0L
    for (transaction in repository.reporting(window)) {
      requireFinancial(transaction.amount > 0L, DATA_INTEGRITY_ERROR)
      when (transaction.type) {
        TransactionType.INCOME -> income = Math.addExact(income, transaction.amount)
        TransactionType.EXPENSE -> expense = Math.addExact(expense, transaction.amount)
        TransactionType.TRANSFER, TransactionType.ADJUSTMENT -> Unit
      }
    }
    return CycleTotals(income, expense)
  }

  private inline fun <T> checkProposedAmount(block: () -> T): T = try {
    block()
  } catch (_: ArithmeticException) {
    throw FinancialRuleViolation(AMOUNT_OVERFLOW)
  }

  private fun now(): Instant = Instant.ofEpochMilli(clock.millis())

  private fun nextUpdatedAt(previous: Instant): Instant {
    val current = now()
    return if (current > previous) current else Instant.ofEpochMilli(Math.incrementExact(previous.toEpochMilli()))
  }

  private fun validateTime(occurredAt: Instant) {
    requireFinancial(occurredAt <= now(), INVALID_TRANSACTION_DATE)
    validateStoredTime(occurredAt)
  }

  private suspend fun validateReplacement(
    transactionId: String,
    candidate: TransactionEntity,
    candidateEntry: LedgerEntryEntity,
  ) {
    val accounts = repository.accounts()
    val byId = accounts.associateBy(AccountEntity::id)
    val proposed = repository.timeline().filterNot { it.transactionId == transactionId } + LedgerMovement(
      candidateEntry.accountId, transactionId, candidate.occurredAt, candidate.createdAt,
      candidateEntry.direction, candidateEntry.amount,
    )
    validateProposedBalances(accounts, proposed)
    validateProposedTotals(transactionId, candidate)
    requireFinancial(byId.containsKey(candidateEntry.accountId), ACCOUNT_NOT_FOUND)
  }

  private suspend fun validateRemoval(transactionId: String, accountId: String) {
    val accounts = repository.accounts()
    val proposed = repository.timeline().filterNot { it.transactionId == transactionId }
    val balances = validateProposedBalances(accounts, proposed)
    val account = accounts.find { it.id == accountId } ?: throw FinancialRuleViolation(DATA_INTEGRITY_ERROR)
    requireFinancial(account.isActive || balances.getValue(accountId) == 0L, ACCOUNT_INACTIVE)
    validateProposedTotals(transactionId)
  }

  private fun validateProposedBalances(
    accounts: List<AccountEntity>,
    movements: List<LedgerMovement>,
  ): Map<String, Long> {
    val grouped = movements.groupBy(LedgerMovement::accountId)
    requireFinancial(accounts.map(AccountEntity::id).containsAll(grouped.keys), DATA_INTEGRITY_ERROR)
    val balances = accounts.associate { account ->
      account.id to checkProposedAmount {
        BalanceCalculator.projectedBalance(account.openingBalance, account.openingAt, grouped[account.id].orEmpty())
      }
    }
    checkProposedAmount { BalanceCalculator.total(balances.values) }
    return balances
  }

  private suspend fun validateProposedTotals(excluded: String, candidate: TransactionEntity? = null) {
    // Every amount is positive. Adding the candidate first in its cycle preserves overflow detection.
    var window: FinancialWindow? = null
    var income = 0L
    var expense = 0L
    for (row in repository.proposed(excluded)) {
      if (window == null || row.occurredAt >= window.endExclusive) {
        window = cycles.containing(row.occurredAt)
        val extra = candidate?.takeIf { it.occurredAt in window }
        income = if (extra?.type == TransactionType.INCOME) extra.amount else 0L
        expense = if (extra?.type == TransactionType.EXPENSE) extra.amount else 0L
      }
      checkProposedAmount {
        if (row.type == TransactionType.INCOME) income = Math.addExact(income, row.amount)
        else expense = Math.addExact(expense, row.amount)
      }
    }
  }

  private fun encodeDirections(directions: Map<String, LedgerDirection>): String =
    directions.toSortedMap().entries.joinToString("|") { (account, direction) -> "$account:${direction.name}" }

  private data class Posting(
    val id: UUID,
    val type: TransactionType,
    val amount: Long,
    val occurredAt: Instant,
    val note: String?,
    val categoryId: String?,
    val directions: Map<String, LedgerDirection>,
    val reference: String? = null,
  ) {
    val source get() = if (reference == null) TransactionSource.MANUAL else TransactionSource.BANK_NOTIFICATION
    fun receipt() = PostingReceipt(id, type, amount, occurredAt)
  }
}
