package com.mymoney.app.ui.account

import com.mymoney.app.domain.account.AccountDetail
import com.mymoney.app.domain.account.AccountDraft
import com.mymoney.app.domain.account.BankLinkChange
import com.mymoney.app.domain.account.AccountManagementUseCase
import com.mymoney.app.domain.account.AccountResult
import com.mymoney.app.domain.account.ManagedAccount
import com.mymoney.app.domain.account.WalletSnapshot
import kotlinx.coroutines.CoroutineScope
import com.mymoney.app.domain.account.HistoryCursor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.catch
import com.mymoney.app.domain.account.AccountError
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

internal class AccountSetupViewModel(private val useCase: AccountManagementUseCase, scope: CoroutineScope) {
  val setupComplete: StateFlow<Boolean?> =
    useCase.observeSetupComplete().stateIn(scope, SharingStarted.Eagerly, null)

  suspend fun complete(balances: Map<String, Long>, date: java.time.LocalDate) =
    useCase.setupDefaultAccounts(balances, date)
}

internal class WalletViewModel(
  private val useCase: AccountManagementUseCase,
  scope: CoroutineScope,
) {
  val wallet: StateFlow<AccountResult<WalletSnapshot>?> =
    useCase.walletState().stateIn(scope, SharingStarted.Eagerly, null)
  val archived: StateFlow<AccountResult<List<ManagedAccount>>?> =
    useCase.observeArchived().stateIn(scope, SharingStarted.WhileSubscribed(replayExpirationMillis = 0), null)

  fun detail(accountId: String, scope: CoroutineScope): AccountDetailViewModel =
    AccountDetailViewModel(accountId, useCase, scope)

  suspend fun archive(accountId: String) = useCase.archive(accountId)
  suspend fun restore(accountId: String) = useCase.restore(accountId)
  suspend fun move(accountId: String, offset: Int) = useCase.move(accountId, offset)
}

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
internal class AccountDetailViewModel(
  accountId: String,
  useCase: AccountManagementUseCase,
  scope: CoroutineScope,
) {
  private val pages = MutableStateFlow(emptyList<HistoryCursor>())
  val detail: StateFlow<AccountResult<AccountDetail>?> = useCase.changes().flatMapLatest {
    // A write can move rows across boundaries. Invalidate the page and its controls together.
    pages.value = emptyList()
    pages.mapLatest<List<HistoryCursor>, AccountResult<AccountDetail>?> {
      useCase.detail(accountId, it.lastOrNull())
    }.onStart { emit(null) }
  }.catch { emit(AccountResult.Failure(AccountError.DATABASE_ERROR)) }
    .stateIn(scope, SharingStarted.WhileSubscribed(replayExpirationMillis = 0), null)

  // A second tap from the previous page must not enqueue another read or skip a page.
  fun next(cursor: HistoryCursor) {
    val visible = (detail.value as? AccountResult.Success)?.value ?: return
    val stack = pages.value
    if (visible.next == cursor && visible.pageStart == stack.lastOrNull()) {
      pages.compareAndSet(stack, stack + cursor)
    }
  }

  fun previous() {
    val visible = (detail.value as? AccountResult.Success)?.value ?: return
    val stack = pages.value
    if (stack.isNotEmpty() && visible.pageStart == stack.last()) pages.compareAndSet(stack, stack.dropLast(1))
  }
}

internal class AccountEditorViewModel(private val useCase: AccountManagementUseCase) {
  val bankWallets = useCase.bankWallets()
  suspend fun changeLink(id: String, change: BankLinkChange) = useCase.changeLink(id, change)
  suspend fun reveal(id: String, revision: String) = useCase.reveal(id, revision)
  suspend fun add(draft: AccountDraft) = useCase.addAccount(draft)
  suspend fun update(accountId: String, draft: AccountDraft) = useCase.updateAccount(accountId, draft)
}
