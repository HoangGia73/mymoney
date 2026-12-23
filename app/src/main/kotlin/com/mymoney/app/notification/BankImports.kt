package com.mymoney.app.notification

import android.content.Context
import androidx.room.withTransaction
import com.mymoney.app.data.local.dao.TransactionRecord
import com.mymoney.app.data.local.dao.InboxStatus
import com.mymoney.app.data.local.database.MyMoneyDatabase
import com.mymoney.app.data.local.entity.*
import com.mymoney.app.data.repository.BankMappingStore
import com.mymoney.app.data.repository.FinancialRepository
import com.mymoney.app.data.repository.TransactionRepository
import com.mymoney.app.domain.account.BankWallet
import com.mymoney.app.domain.finance.*
import com.mymoney.app.domain.finance.FinancialError.*
import com.mymoney.app.domain.model.AccountType
import com.mymoney.app.domain.model.FinanceZone
import com.mymoney.app.domain.transaction.TransactionDraft
import com.mymoney.app.domain.transaction.TransactionManagementUseCase
import com.mymoney.app.model.TransactionType
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

internal class BankImports(
  private val db: MyMoneyDatabase,
  private val afterLedger: suspend () -> Unit = {},
  private val publish: suspend (PostingReceipt) -> Unit = {},
) {
  private val dao = db.imports()
  private val repository = FinancialRepository(db)
  private val engine = FinancialEngine(repository)
  val transactions = TransactionManagementUseCase(TransactionRepository(db), engine)

  companion object {
    fun local(context: Context): BankImports {
      val db = MyMoneyDatabase.getInstance(context)
      val engine = FinancialEngine(FinancialRepository(db))
      val useCase = TransactionManagementUseCase(TransactionRepository(db), engine)
      return BankImports(db, publish = PostingAlerts(context.applicationContext, useCase, engine)::publish)
    }
  }

  private fun midnight(date: LocalDate) = date.atStartOfDay(FinanceZone).toInstant().toEpochMilli()
  suspend fun setStart(date: LocalDate) {
    require(date <= LocalDate.now(FinanceZone))
    dao.save(ImportSettings(start = midnight(date)))
  }

  private suspend fun start() = dao.settings()?.start ?: midnight(LocalDate.now(FinanceZone))

  suspend fun adoptLegacy(items: List<InboxItem>) = db.withTransaction {
    if (dao.settings() == null) setStart(LocalDate.now(FinanceZone))
    items.filterNot { it.data.has("importVersion") }.forEach { stage(it) }
  }

  private suspend fun wallets(): List<BankWallet> {
    if (db.appState().get()?.accountSetupComplete != true) return emptyList()
    val links = BankMappingStore(db.bankMappings()).links()
    return repository.accounts().filter { it.type != AccountType.CASH }.map {
      BankWallet(it.id, it.name, it.isActive, links[it.id])
    }
  }

  // Called only after source, security, parsing and callback filters. Never creates a financial posting.
  suspend fun stage(item: InboxItem): String = db.withTransaction {
    if (dao.settings() == null) setStart(LocalDate.now(FinanceZone))
    val key = item.fingerprint()
    val existing = dao.exact(key)
    if (existing != null) {
      if (existing.id == item.id && existing.state == ImportState.PENDING) {
        update(existing.copy(evidence = AccountVault.encrypt(item.snapshot(), "import:${item.id}:$key")))
      }
      return@withTransaction existing.id
    }
    val route = if (item.source.isEmpty() || item.destination.isEmpty()) null else
      AccountVault.token("route", item.amount, item.data.getString("from"), item.data.getString("to"))
    val scope = AccountVault.token("scope", item.bank, item.data.getString("account"), item.direction)
    val row = BankImport(item.id, key, route, scope, item.received,
      AccountVault.encrypt(item.snapshot(), "import:${item.id}:$key"), !item.data.has("importVersion"))
    val other = route?.let { latePartner(item, it) }
    if (other == null) dao.insert(row)
    else {
      dao.insert(row.copy(state = ImportState.LATE, processed = System.currentTimeMillis(),
        transactionId = other.transactionId, partner = other.id, wallet = other.wallet, destination = other.destination))
      update(other.copy(partner = row.id))
    }
    row.id
  }

  private suspend fun latePartner(item: InboxItem, route: String): BankImport? {
    val relevant = dao.related(route).map { it.openEvidence() }.filter { item.opposes(it.item) }
    val other = relevant.singleOrNull() ?: return null
    val row = other.row
    if (row.state !in listOf(ImportState.POSTED, ImportState.LINKED) || row.destination == null ||
      row.partner != null || item.conflictingReference(other.item)) return null
    val directory = wallets()
    val debit = if (item.direction == Direction.OUT) item else other.item
    val match = matchInbox(debit, listOf(item, other.item), directory)
    if (match.source?.id != row.wallet || match.destination?.id != row.destination) return null
    // A late receipt only attaches evidence. Even an edited/deleted transfer stays closed.
    return row
  }

  fun statuses(items: List<InboxItem>): Flow<Map<String, InboxStatus>> = flow {
    val keys = items.associate { it.id to it.fingerprint() }
    dao.statuses(keys.values.toList()).collect { rows ->
      val byKey = rows.associateBy { it.fingerprint }
      emit(keys.mapNotNull { (id, key) ->
        val row = byKey[key] ?: return@mapNotNull null
        id to row
      }.toMap())
    }
  }.flowOn(Dispatchers.IO)

  fun observeQueue(): Flow<Queue> = db.invalidationTracker.createFlow(
    "bank_imports", "accounts", "bank_account_mappings", "app_state", "bank_import_settings",
    "transactions", "ledger_entries",
  ).map { db.withTransaction { queue() } }.flowOn(Dispatchers.IO)

  private suspend fun queue() = propose(dao.pending().map { it.openEvidence() }, wallets(), start())

  fun history(limit: Int) = dao.history(limit).map { rows ->
    rows.map { row -> row.openEvidence() to row.transactionId?.let { db.transactions().record(it) } }
  }.flowOn(Dispatchers.IO)

  private suspend fun update(row: BankImport) = requireFinancial(dao.update(row) == 1, STALE_TRANSACTION)

  suspend fun reject(id: String) = repository.transaction {
    val row = pending(id)
    update(row.copy(state = ImportState.REJECTED, processed = System.currentTimeMillis()))
  }

  private suspend fun pending(id: String) = dao.get(id)?.takeIf { it.state == ImportState.PENDING }
    ?: throw FinancialRuleViolation(STALE_TRANSACTION)

  suspend fun review(id: String, draft: TransactionDraft, pairId: String?) =
    repository.transaction { inspect(id, draft, pairId) }

  private suspend fun inspect(id: String, draft: TransactionDraft, pairId: String?): Review {
    val queue = queue()
    val proposal = queue.proposals.singleOrNull { it.id == id } ?: throw FinancialRuleViolation(STALE_TRANSACTION)
    val item = proposal.item
    val row = proposal.event.row
    val transfer = draft.type == TransactionType.TRANSFER
    val other = pairId?.let { selected ->
      requireFinancial(transfer, STALE_TRANSACTION)
      proposal.pairs.singleOrNull { it.row.id == selected } ?: throw FinancialRuleViolation(STALE_TRANSACTION)
    }
    requireFinancial(draft.amount == item.amount && draft.type != TransactionType.ADJUSTMENT, INVALID_AMOUNT)
    requireFinancial(transfer == (draft.destinationId != null), ACCOUNT_NOT_FOUND)
    val affected = if (transfer && item.direction == Direction.IN) draft.destinationId else draft.accountId
    requireFinancial(proposal.match.choices.any { it.id == affected }, ACCOUNT_INACTIVE)
    if (transfer) {
      requireFinancial(draft.accountId != draft.destinationId, SAME_ACCOUNT_TRANSFER)
      requireFinancial(queue.wallets.filter { it.eligible }.map { it.id }
        .containsAll(listOf(draft.accountId, draft.destinationId)), ACCOUNT_INACTIVE)
      val debit = if (item.direction == Direction.OUT) item else other?.item
      if (debit != null && debit.destinationToken != null) {
        val linked = queue.wallets.singleOrNull { it.link?.token == debit.destinationToken }
        requireFinancial(linked == null || linked.id == draft.destinationId, STALE_TRANSACTION)
      }
      if (other != null) {
        val opposite = queue.proposals.single { it.id == pairId }.match.wallet
        requireFinancial(opposite?.id == if (item.direction == Direction.IN) draft.accountId else draft.destinationId,
          STALE_TRANSACTION)
      }
    }

    // Check both sides, including a credit already booked as income before the debit arrived.
    val prior = listOfNotNull(proposal.event, other).flatMap { side ->
      val closed = dao.previous(side.row.scope)
      val opposite = side.row.route?.let { dao.related(it) }.orEmpty().filter { it.state != ImportState.PENDING }
      (closed + opposite).distinctBy { it.id }.map { it.openEvidence() }
        .filter { side.item.suspect(it.item) || side.item.opposes(it.item) }
    }.distinctBy { it.row.id }
    val times = listOfNotNull(item.bankOrPostTime(), other?.item?.bankOrPostTime(), draft.occurredAt.toEpochMilli())
    val candidates = times.distinct().flatMap { time ->
      db.transactions().similar(item.amount, time - 86_400_000L, time + 86_400_000L)
    }.filter {
      it.corresponds(item.direction, affected, draft) ||
        (transfer && it.type == TransactionType.INCOME && it.accountId == draft.destinationId) ||
        (transfer && it.type == TransactionType.EXPENSE && it.accountId == draft.accountId)
    }.plus(
      prior.mapNotNull { it.row.transactionId?.let { tx -> db.transactions().record(tx) } }
    ).distinctBy { it.id }
    val preview = if (times.any { it < queue.start }) FinancialResult.Failure(BEFORE_ACCOUNT_OPENING)
      else engine.previewBank(UUID.fromString(id), row.fingerprint, draft)
    val revision = AccountVault.token("review", queue.start, row.evidence, other?.row?.evidence,
      queue.wallets.map { listOf(it.id, it.name, it.active, it.link?.revision) },
      proposal.pairs.map { it.row.id }, proposal.similar.map { it.row.id },
      candidates.map { it.id to it.updatedAt }, prior.map { it.row.id }, preview)
    return Review(proposal, draft, pairId, candidates, prior, preview, revision)
  }

  private fun TransactionRecord.corresponds(direction: Direction, wallet: String?, draft: TransactionDraft) =
    when (type) {
      TransactionType.TRANSFER -> if (draft.type == type)
        accountId == draft.accountId && destinationId == draft.destinationId
      else (if (direction == Direction.IN) destinationId else accountId) == wallet
      TransactionType.INCOME -> accountId == wallet && (direction == Direction.IN || draft.type == type)
      TransactionType.EXPENSE -> accountId == wallet && (direction == Direction.OUT || draft.type == type)
      else -> false
    }

  // Only the winning transaction may publish. Same-input retries return the saved ID, never a new alert.
  suspend fun confirm(review: Review, linkId: String? = null, distinct: Boolean = false): FinancialResult<String> {
    var created: PostingReceipt? = null
    val result = repository.transaction {
      val id = review.proposal.id
      val row = dao.get(id) ?: throw FinancialRuleViolation(STALE_TRANSACTION)
      val draft = review.draft
      val decision = AccountVault.token("decision-v1", draft.type, draft.amount, draft.accountId, draft.destinationId,
        draft.categoryId, draft.note, draft.occurredAt, review.pairId, linkId)
      if (row.state != ImportState.PENDING) {
        requireFinancial(row.decision == decision, DUPLICATE_OPERATION_CONFLICT)
        return@transaction checkNotNull(row.transactionId)
      }
      val current = inspect(id, draft, review.pairId)
      requireFinancial(current.revision == review.revision, STALE_TRANSACTION)
      val target = linkId?.let { requested ->
        current.candidates.singleOrNull { it.id == requested } ?: throw FinancialRuleViolation(STALE_TRANSACTION)
      }
      val now = System.currentTimeMillis()
      if (target == null) {
        requireFinancial(distinct || (current.candidates.isEmpty() && current.prior.isEmpty() &&
          current.proposal.similar.isEmpty() && (current.proposal.pairs.isEmpty() || review.pairId != null)),
          DUPLICATE_OPERATION_CONFLICT)
        val preview = current.preview
        if (preview is FinancialResult.Failure) throw FinancialRuleViolation(preview.error)
        requireFinancial(repository.transaction(id) == null && repository.tombstone(id) == null, DUPLICATE_OPERATION_CONFLICT)
        created = engine.postBank(UUID.fromString(id), row.fingerprint, draft)
        afterLedger()
      } else if (review.pairId != null) {
        requireFinancial(target.type == TransactionType.TRANSFER && target.accountId == draft.accountId &&
          target.destinationId == draft.destinationId && target.amount == draft.amount, STALE_TRANSACTION)
      }
      val txId = target?.id ?: id
      val wallet = target?.accountId ?: draft.accountId
      val destination = if (target == null) draft.destinationId else target.destinationId
      review.pairId?.let { partner ->
        update(pending(partner).copy(state = ImportState.PAIRED, transactionId = txId, partner = id,
          wallet = wallet, destination = destination, processed = now))
      }
      update(row.copy(state = if (target == null) ImportState.POSTED else ImportState.LINKED,
        transactionId = txId, partner = review.pairId, wallet = wallet, destination = destination,
        processed = now, decision = decision))
      txId
    }
    if (result is FinancialResult.Success) created?.let {
      try { publish(it) } catch (cancelled: CancellationException) { throw cancelled }
      catch (_: Exception) { /* Posting is already durable. Delivery is best effort. */ }
    }
    return result
  }
}
