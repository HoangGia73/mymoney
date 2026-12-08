package com.mymoney.app.ui.account

import com.mymoney.app.domain.account.AccountDetail
import com.mymoney.app.domain.account.AccountDraft
import com.mymoney.app.domain.account.AccountManagementUseCase
import com.mymoney.app.domain.account.AccountResult
import com.mymoney.app.domain.account.ManagedAccount
import com.mymoney.app.domain.account.WalletSnapshot
import kotlinx.coroutines.CoroutineScope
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
    useCase.observeWallet().stateIn(scope, SharingStarted.Eagerly, null)
  val archived: StateFlow<AccountResult<List<ManagedAccount>>?> =
    useCase.observeArchived().stateIn(scope, SharingStarted.Eagerly, null)

  fun detail(accountId: String, scope: CoroutineScope): AccountDetailViewModel =
    AccountDetailViewModel(accountId, useCase, scope)

  suspend fun archive(accountId: String) = useCase.archive(accountId)
  suspend fun restore(accountId: String) = useCase.restore(accountId)
  suspend fun move(accountId: String, offset: Int) = useCase.move(accountId, offset)
}

internal class AccountDetailViewModel(
  accountId: String,
  useCase: AccountManagementUseCase,
  scope: CoroutineScope,
) {
  val detail: StateFlow<AccountResult<AccountDetail>?> =
    useCase.observeDetail(accountId).stateIn(scope, SharingStarted.Eagerly, null)
}

internal class AccountEditorViewModel(private val useCase: AccountManagementUseCase) {
  suspend fun add(draft: AccountDraft) = useCase.addAccount(draft)
  suspend fun update(accountId: String, draft: AccountDraft) = useCase.updateAccount(accountId, draft)
}
