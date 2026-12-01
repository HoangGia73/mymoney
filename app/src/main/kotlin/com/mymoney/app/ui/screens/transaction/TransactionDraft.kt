package com.mymoney.app.ui.screens.transaction

import androidx.compose.runtime.saveable.listSaver
import com.mymoney.app.model.Category
import com.mymoney.app.model.TransactionType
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

  fun validate(amount: CharSequence, today: LocalDate): DraftErrors = DraftErrors(
    amount = amount.toString().toLongOrNull()?.let { it <= 0 } ?: true,
    account = account == null,
    destination = type == TransactionType.TRANSFER && (destination == null || destination == account),
    category = type != TransactionType.TRANSFER && category?.type != type,
    date = date > today,
  )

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

data class DraftErrors(
  val amount: Boolean = false,
  val account: Boolean = false,
  val destination: Boolean = false,
  val category: Boolean = false,
  val date: Boolean = false,
) {
  val any: Boolean get() = amount || account || destination || category || date
}
