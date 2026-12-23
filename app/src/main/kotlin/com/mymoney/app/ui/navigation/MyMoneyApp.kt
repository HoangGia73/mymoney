package com.mymoney.app.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mymoney.app.domain.account.AccountResult
import com.mymoney.app.domain.finance.FinancialResult
import com.mymoney.app.domain.transaction.TransactionManagementUseCase
import com.mymoney.app.ui.account.AccountEditorViewModel
import com.mymoney.app.ui.account.AccountSetupViewModel
import com.mymoney.app.ui.account.WalletViewModel
import com.mymoney.app.ui.components.Glyph
import com.mymoney.app.ui.components.MoneyIcon
import com.mymoney.app.ui.screens.account.AccountDetailScreen
import com.mymoney.app.ui.screens.account.AccountEditorScreen
import com.mymoney.app.ui.screens.account.AccountOrderScreen
import com.mymoney.app.ui.screens.account.AccountSetupScreen
import com.mymoney.app.ui.screens.account.ArchivedAccountsScreen
import com.mymoney.app.ui.screens.analytics.AnalyticsScreen
import com.mymoney.app.ui.screens.home.HomeScreen
import com.mymoney.app.ui.screens.settings.SettingsScreen
import com.mymoney.app.ui.screens.transaction.BalanceAdjustmentScreen
import com.mymoney.app.ui.screens.transaction.DeleteTransactionDialog
import com.mymoney.app.ui.screens.transaction.TransactionDetailScreen
import com.mymoney.app.ui.screens.transaction.TransactionEditorScreen
import com.mymoney.app.ui.screens.transaction.TransactionHistoryScreen
import com.mymoney.app.ui.screens.wallet.WalletScreen
import com.mymoney.app.ui.transaction.TransactionDetailViewModel
import com.mymoney.app.ui.transaction.TransactionEditorViewModel
import com.mymoney.app.ui.transaction.TransactionHistoryViewModel
import com.mymoney.app.ui.overview.OverviewViewModel
import com.mymoney.app.ui.privacy.LocalBalancesVisible
import com.mymoney.app.ui.theme.MoneyShape
import com.mymoney.app.ui.theme.Space
import com.mymoney.app.ui.theme.ThemeMode
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.launch

private enum class Destination(val label: String, val glyph: Glyph) {
  HOME("Trang chủ", Glyph.HOME),
  WALLET("Ví tiền", Glyph.WALLET),
  TRANSACTION("Thêm", Glyph.PLUS),
  ANALYTICS("Thống kê", Glyph.CHART),
  SETTINGS("Cài đặt", Glyph.SETTINGS),
}

private enum class AccountRoute { LIST, ADD, DETAIL, EDIT, ORDER, ARCHIVED }
private enum class TransactionRoute { ADD, HISTORY, DETAIL, EDIT, ADJUST }

@Composable
internal fun MyMoneyApp(
  today: LocalDate,
  themeMode: ThemeMode,
  setupViewModel: AccountSetupViewModel,
  walletViewModel: WalletViewModel,
  editorViewModel: AccountEditorViewModel,
  transactionUseCase: TransactionManagementUseCase,
  transactionEditorViewModel: TransactionEditorViewModel,
  transactionHistoryViewModel: TransactionHistoryViewModel,
  overviewViewModel: OverviewViewModel,
  balancesVisible: Boolean,
  onBalanceVisibilityChange: (Boolean) -> Unit,
  onThemeChange: (ThemeMode) -> Unit,
  requestedDetail: String? = null,
  onDetailOpened: () -> Unit = {},
) {
  val setupComplete by setupViewModel.setupComplete.collectAsStateWithLifecycle()
  val scope = rememberCoroutineScope()
  var setupSaving by remember { mutableStateOf(false) }
  var setupError by rememberSaveable { mutableStateOf<String?>(null) }

  when (setupComplete) {
    null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
    false -> AccountSetupScreen(
      today = today,
      saving = setupSaving,
      error = setupError,
      onSave = { balances, date ->
        scope.launch {
          setupSaving = true
          setupError = when (val result = setupViewModel.complete(balances, date)) {
            is AccountResult.Success<*> -> null
            is AccountResult.Failure -> result.error.messageVi
          }
          setupSaving = false
        }
      },
      modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).imePadding(),
    )
    true -> CompositionLocalProvider(LocalBalancesVisible provides balancesVisible) {
      MainNavigation(
        today, themeMode, walletViewModel, editorViewModel,
        transactionUseCase, transactionEditorViewModel, transactionHistoryViewModel,
        overviewViewModel, onBalanceVisibilityChange, onThemeChange, requestedDetail, onDetailOpened,
      )
    }
  }
}

@Composable
private fun MainNavigation(
  today: LocalDate,
  themeMode: ThemeMode,
  walletViewModel: WalletViewModel,
  editorViewModel: AccountEditorViewModel,
  transactionUseCase: TransactionManagementUseCase,
  transactionEditorViewModel: TransactionEditorViewModel,
  transactionHistoryViewModel: TransactionHistoryViewModel,
  overviewViewModel: OverviewViewModel,
  onBalanceVisibilityChange: (Boolean) -> Unit,
  onThemeChange: (ThemeMode) -> Unit,
  requestedDetail: String? = null,
  onDetailOpened: () -> Unit = {},
) {
  var selected by rememberSaveable { mutableStateOf(Destination.HOME) }
  var transactionRouteName by rememberSaveable { mutableStateOf<String?>(null) }
  var transactionId by rememberSaveable { mutableStateOf<String?>(null) }
  var createOperationId by rememberSaveable { mutableStateOf(UUID.randomUUID().toString()) }
  var adjustmentOperationId by rememberSaveable { mutableStateOf(UUID.randomUUID().toString()) }
  var accountRouteName by rememberSaveable { mutableStateOf(AccountRoute.LIST.name) }
  var accountId by rememberSaveable { mutableStateOf<String?>(null) }
  var saving by remember { mutableStateOf(false) }
  var actionError by rememberSaveable { mutableStateOf<String?>(null) }
  var transactionSaving by remember { mutableStateOf(false) }
  var transactionError by rememberSaveable { mutableStateOf<String?>(null) }
  var deleteCandidateId by rememberSaveable { mutableStateOf<String?>(null) }
  val accountRoute = AccountRoute.valueOf(accountRouteName)
  val transactionRoute = transactionRouteName?.let(TransactionRoute::valueOf)
  val destination = if (transactionRoute != null) Destination.TRANSACTION else selected
  val pages = rememberSaveableStateHolder()
  val scope = rememberCoroutineScope()
  // Writes belong to navigation, not to the lifetime of the current read collector.
  fun submitTransaction(block: suspend () -> Unit) {
    if (transactionSaving) return
    transactionSaving = true
    transactionError = null
    scope.launch {
      try { block() } finally { transactionSaving = false }
    }
  }
  val keyboardVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
  val inAccountFlow = destination == Destination.WALLET && accountRoute != AccountRoute.LIST
  fun showRoute(route: AccountRoute, id: String? = accountId) {
    if (accountRoute == AccountRoute.EDIT) pages.removeState("wallet-$accountRoute-$accountId")
    accountRouteName = route.name
    accountId = id
    actionError = null
  }
  fun showTransaction(route: TransactionRoute?, id: String? = transactionId) {
    if (transactionRoute == TransactionRoute.EDIT) pages.removeState("transaction-$transactionRoute-$transactionId")
    transactionRouteName = route?.name
    transactionId = id
    transactionError = null
  }
  androidx.compose.runtime.LaunchedEffect(requestedDetail, transactionSaving) {
    if (requestedDetail != null && !transactionSaving) {
      deleteCandidateId = null
      selected = Destination.HOME
      showTransaction(TransactionRoute.DETAIL, requestedDetail)
      onDetailOpened()
    }
  }
  val back = {
    when {
      inAccountFlow -> showRoute(if (accountRoute == AccountRoute.EDIT) AccountRoute.DETAIL else AccountRoute.LIST)
      transactionRoute == TransactionRoute.EDIT -> showTransaction(TransactionRoute.DETAIL)
      transactionRoute == TransactionRoute.DETAIL || transactionRoute == TransactionRoute.ADJUST ->
        showTransaction(TransactionRoute.HISTORY, null)
      transactionRoute != null -> showTransaction(null, null)
      else -> selected = Destination.HOME
    }
  }

  BackHandler(enabled = destination != Destination.HOME || inAccountFlow, onBack = back)

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets.safeDrawing,
    bottomBar = {
      if (!keyboardVisible && !inAccountFlow) {
        MoneyNavigationBar(destination) { next ->
          if (next == Destination.TRANSACTION) {
            showTransaction(TransactionRoute.ADD, null)
          } else {
            showTransaction(null, null)
            selected = next
            if (next == Destination.WALLET) showRoute(AccountRoute.LIST, null)
          }
        }
      }
    },
  ) { insets ->
    val screen = Modifier.fillMaxSize().padding(insets).consumeWindowInsets(insets).imePadding()
    val pageKey = when (destination) {
      Destination.WALLET -> "wallet-$accountRoute-${if (inAccountFlow) accountId else null}"
      Destination.TRANSACTION -> "transaction-$transactionRoute-$transactionId"
      else -> destination.name
    }
    pages.SaveableStateProvider(pageKey) {
      when (destination) {
        Destination.HOME -> HomeScreen(
          overviewViewModel.current.collectAsStateWithLifecycle().value,
          onHistory = { showTransaction(TransactionRoute.HISTORY, null) },
          onOpenTransaction = { showTransaction(TransactionRoute.DETAIL, it) },
          onOpenAccount = { selected = Destination.WALLET; showRoute(AccountRoute.DETAIL, it) },
          onBalanceVisibilityChange = onBalanceVisibilityChange,
          modifier = screen,
        )
        Destination.WALLET -> when (accountRoute) {
          AccountRoute.LIST -> WalletScreen(
            walletViewModel.wallet.collectAsStateWithLifecycle().value,
            onAdd = { showRoute(AccountRoute.ADD, null) },
            onOpen = { showRoute(AccountRoute.DETAIL, it) },
            onOrder = { showRoute(AccountRoute.ORDER, null) },
            onArchived = { showRoute(AccountRoute.ARCHIVED, null) },
            onBalanceVisibilityChange = onBalanceVisibilityChange,
            modifier = screen,
          )
          AccountRoute.ADD -> AccountEditorScreen(
            "Thêm tài khoản", today, null, true, saving, actionError, back,
            editor = editorViewModel,
            onSave = { draft ->
              scope.launch {
                saving = true
                when (val result = editorViewModel.add(draft)) {
                  is AccountResult.Success -> showRoute(AccountRoute.LIST, null)
                  is AccountResult.Failure -> actionError = result.error.messageVi
                }
                saving = false
              }
            },
            modifier = screen,
          )
          AccountRoute.DETAIL, AccountRoute.EDIT -> {
            val id = accountId
            if (id == null) showRoute(AccountRoute.LIST, null) else {
              val readScope = rememberCoroutineScope()
              val detailViewModel = remember(id, readScope) { walletViewModel.detail(id, readScope) }
              val detailState by detailViewModel.detail.collectAsStateWithLifecycle()
              if (accountRoute == AccountRoute.DETAIL) {
                AccountDetailScreen(
                  detailState, saving, actionError, back,
                  editor = editorViewModel,
                  changeLink = { change ->
                    scope.launch {
                      saving = true
                      val result = editorViewModel.changeLink(id, change)
                      actionError = (result as? AccountResult.Failure)?.error?.messageVi
                      saving = false
                    }
                  },
                  onNext = detailViewModel::next, onPrevious = detailViewModel::previous,
                  onEdit = { showRoute(AccountRoute.EDIT, id) },
                  onArchive = {
                    scope.launch {
                      saving = true
                      when (val result = walletViewModel.archive(id)) {
                        is AccountResult.Success -> showRoute(AccountRoute.LIST, null)
                        is AccountResult.Failure -> actionError = result.error.messageVi
                      }
                      saving = false
                    }
                  },
                  modifier = screen,
                )
              } else {
                val detail = (detailState as? AccountResult.Success)?.value
                if (detail == null) Box(screen, contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                else AccountEditorScreen(
                  "Chỉnh sửa tài khoản", today, detail.account, detail.canEditFinancialFields,
                  saving, actionError, back,
                  editor = editorViewModel, bankLink = detail.bankLink,
                  onSave = { draft ->
                    scope.launch {
                      saving = true
                      when (val result = editorViewModel.update(id, draft)) {
                        is AccountResult.Success -> showRoute(AccountRoute.DETAIL, id)
                        is AccountResult.Failure -> actionError = result.error.messageVi
                      }
                      saving = false
                    }
                  },
                  modifier = screen,
                )
              }
            }
          }
          AccountRoute.ORDER -> AccountOrderScreen(
            accounts = (walletViewModel.wallet.collectAsStateWithLifecycle().value as? AccountResult.Success)?.value?.accounts.orEmpty(),
            onBack = back,
            onMove = { id, offset -> scope.launch { walletViewModel.move(id, offset) } },
            modifier = screen,
          )
          AccountRoute.ARCHIVED -> ArchivedAccountsScreen(
            walletViewModel.archived.collectAsStateWithLifecycle().value,
            onBack = back,
            onRestore = { id -> scope.launch { walletViewModel.restore(id) } },
            modifier = screen,
          )
        }
        Destination.TRANSACTION -> {
          val editorData = if (transactionRoute == TransactionRoute.DETAIL) null
            else transactionEditorViewModel.data.collectAsStateWithLifecycle().value
          when (transactionRoute ?: TransactionRoute.ADD) {
            TransactionRoute.ADD -> TransactionEditorScreen(
              editorData, today, null, transactionSaving, transactionError, back,
              onSave = { draft ->
                submitTransaction {
                  when (val result = transactionEditorViewModel.create(createOperationId, draft)) {
                    is FinancialResult.Success -> {
                      pages.removeState("transaction-${TransactionRoute.ADD}-null")
                      createOperationId = UUID.randomUUID().toString()
                      showTransaction(TransactionRoute.HISTORY, null)
                    }
                    is FinancialResult.Failure -> transactionError = result.error.messageVi
                  }
                }
              },
              modifier = screen,
            )
            TransactionRoute.HISTORY -> TransactionHistoryScreen(
              transactionHistoryViewModel.history.collectAsStateWithLifecycle().value,
              transactionHistoryViewModel.filter.collectAsStateWithLifecycle().value,
              editorData, today, transactionHistoryViewModel::updateFilter,
              back, { showTransaction(TransactionRoute.DETAIL, it) },
              { showTransaction(TransactionRoute.ADJUST, null) }, screen,
            )
            TransactionRoute.DETAIL, TransactionRoute.EDIT -> {
              val id = transactionId
              if (id == null) showTransaction(TransactionRoute.HISTORY, null) else {
                val readScope = rememberCoroutineScope()
                val detailViewModel = remember(id, readScope) { TransactionDetailViewModel(id, transactionUseCase, readScope) }
                val detailState by detailViewModel.detail.collectAsStateWithLifecycle()
                val item = (detailState as? FinancialResult.Success)?.value
                if (transactionRoute == TransactionRoute.EDIT && item != null) {
                  TransactionEditorScreen(
                    editorData, today, item, transactionSaving, transactionError, back,
                    onSave = { draft ->
                      submitTransaction {
                        when (val result = transactionEditorViewModel.edit(id, item.updatedAt, draft)) {
                          is FinancialResult.Success -> showTransaction(TransactionRoute.DETAIL, id)
                          is FinancialResult.Failure -> transactionError = result.error.messageVi
                        }
                      }
                    },
                    modifier = screen,
                  )
                } else {
                  TransactionDetailScreen(
                    detailState, transactionSaving, transactionError, back,
                    { showTransaction(TransactionRoute.EDIT, id) }, { deleteCandidateId = it.id }, screen,
                  )
                  if (deleteCandidateId == id && item != null) DeleteTransactionDialog(
                    item,
                    onConfirm = {
                      deleteCandidateId = null
                      submitTransaction {
                        when (val result = detailViewModel.delete(item.updatedAt)) {
                          is FinancialResult.Success -> showTransaction(TransactionRoute.HISTORY, null)
                          is FinancialResult.Failure -> transactionError = result.error.messageVi
                        }
                      }
                    },
                    onDismiss = { deleteCandidateId = null },
                  )
                }
              }
            }
            TransactionRoute.ADJUST -> BalanceAdjustmentScreen(
              editorData, transactionSaving, transactionError, back,
              onSave = { targetAccountId, actual, reason ->
                submitTransaction {
                  when (val result = transactionEditorViewModel.adjust(adjustmentOperationId, targetAccountId, actual, reason)) {
                    is FinancialResult.Success -> {
                      pages.removeState("transaction-${TransactionRoute.ADJUST}-null")
                      adjustmentOperationId = UUID.randomUUID().toString()
                      showTransaction(TransactionRoute.HISTORY, null)
                    }
                    is FinancialResult.Failure -> transactionError = result.error.messageVi
                  }
                }
              },
              modifier = screen,
            )
          }
        }
        Destination.ANALYTICS -> AnalyticsScreen(
          overviewViewModel.selected.collectAsStateWithLifecycle().value,
          overviewViewModel.windows.collectAsStateWithLifecycle().value,
          overviewViewModel.selectedIndex.collectAsStateWithLifecycle().value, overviewViewModel::select, screen,
        )
        Destination.SETTINGS -> SettingsScreen(themeMode, onThemeChange, onBalanceVisibilityChange, editorViewModel, screen)
      }
    }
  }
}

@Composable
private fun MoneyNavigationBar(selected: Destination, onSelect: (Destination) -> Unit) {
  val colors = MaterialTheme.colorScheme
  Column(Modifier.fillMaxWidth().background(colors.surface)) {
    HorizontalDivider(color = colors.outlineVariant)
    Box(
      Modifier.fillMaxWidth().windowInsetsPadding(
        WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
      ),
      contentAlignment = Alignment.Center,
    ) {
      Row(
        Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(horizontal = Space.xs).selectableGroup(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Destination.entries.forEach { item ->
          val addAction = item == Destination.TRANSACTION
          val active = selected == item
          val tint = if (active) colors.primary else colors.onSurfaceVariant
          val actionLabel = if (addAction) Modifier.semantics { contentDescription = "Thêm giao dịch" } else Modifier
          Column(
            Modifier.weight(1f).heightIn(min = 68.dp).selectable(active, role = Role.Tab, onClick = { onSelect(item) })
              .then(actionLabel).padding(vertical = Space.xxs),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Space.xxs, Alignment.CenterVertically),
          ) {
            Box(
              modifier = Modifier.size(width = if (addAction) 48.dp else 40.dp, height = if (addAction) 40.dp else 32.dp)
                .background(
                  color = when {
                    addAction -> colors.primary
                    active -> colors.primaryContainer
                    else -> colors.surface
                  },
                  shape = if (addAction) MoneyShape.field else RoundedCornerShape(50),
                ),
              contentAlignment = Alignment.Center,
            ) { MoneyIcon(item.glyph, tint = if (addAction) colors.onPrimary else tint, size = 22.dp) }
            Text(
              item.label, color = tint, style = MaterialTheme.typography.labelSmall,
              textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
  }
}
