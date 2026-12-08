package com.mymoney.app.ui.screens.transaction

import androidx.compose.runtime.saveable.listSaver
import com.mymoney.app.model.Category
import com.mymoney.app.model.TransactionType
import com.mymoney.app.model.Wallet
import com.mymoney.app.model.WalletId
import java.time.LocalDate

data class TransactionDraft(
  val date: LocalDate,
  val type: TransactionType = TransactionType.EXPENSE,
  val account: WalletId? = null,
  val destination: WalletId? = null,
  val category: Category? = null,
) {
  fun changeType(newType: TransactionType) =
    if (newType == type) this else copy(type = newType, category = null, destination = null)

  fun changeAccount(newAccount: WalletId) =
    copy(account = newAccount, destination = destination.takeUnless { it == newAccount })

  fun validate(amount: CharSequence, today: LocalDate, wallets: List<Wallet>): DraftValidation {
    val source = wallets.find { it.id == account }
    val transfer = type == TransactionType.TRANSFER
    val income = type == TransactionType.INCOME
    val target = if (transfer && destination != account) wallets.find { it.id == destination } else null
    val value = amount.toString().toLongOrNull()
    val amountIssue = when {
      value == null || value <= 0L -> AmountIssue.NON_POSITIVE
      source != null && !income && value > source.balance -> AmountIssue.INSUFFICIENT_FUNDS
      // Keep previews representable as Long even when input and the current balance are individually valid.
      income && source != null && value > Long.MAX_VALUE - source.balance -> AmountIssue.BALANCE_OVERFLOW
      target != null && value > Long.MAX_VALUE - target.balance -> AmountIssue.BALANCE_OVERFLOW
      else -> null
    }
    val validAmount = value.takeIf { amountIssue == null }
    return DraftValidation(
      errors = DraftErrors(
        amount = amountIssue,
        account = source == null,
        destination = transfer && target == null,
        category = !transfer && category?.type != type,
        date = date > today,
      ),
      sourceAfter = if (source != null && validAmount != null) {
        if (income) source.balance + validAmount else source.balance - validAmount
      } else null,
      destinationAfter = if (source != null && target != null && validAmount != null) {
        target.balance + validAmount
      } else null,
    )
  }

  companion object {
    val Saver = listSaver<TransactionDraft, String>(
      save = {
        listOf(it.date.toString(), it.type.name, it.account?.name.orEmpty(),
          it.destination?.name.orEmpty(), it.category?.name.orEmpty())
      },
      restore = {
        TransactionDraft(
          date = LocalDate.parse(it[0]),
          type = TransactionType.valueOf(it[1]),
          account = it[2].takeIf(String::isNotEmpty)?.let(WalletId::valueOf),
          destination = it[3].takeIf(String::isNotEmpty)?.let(WalletId::valueOf),
          category = it[4].takeIf(String::isNotEmpty)?.let(Category::valueOf),
        )
      },
    )
  }
}

enum class AmountIssue { NON_POSITIVE, INSUFFICIENT_FUNDS, BALANCE_OVERFLOW }

data class DraftErrors(
  val amount: AmountIssue?,
  val account: Boolean,
  val destination: Boolean,
  val category: Boolean,
  val date: Boolean,
) {
  val any: Boolean get() = amount != null || account || destination || category || date
}

data class DraftValidation(val errors: DraftErrors, val sourceAfter: Long?, val destinationAfter: Long?)
