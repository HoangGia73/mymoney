package com.mymoney.app.data.repository

import com.mymoney.app.data.local.dao.BankMappingDao
import com.mymoney.app.data.local.entity.AccountEntity
import com.mymoney.app.data.local.entity.BankAccountMapping
import com.mymoney.app.domain.account.AccountError
import com.mymoney.app.domain.account.AccountRuleViolation
import com.mymoney.app.domain.account.BankLink
import com.mymoney.app.domain.account.BankLinkChange
import com.mymoney.app.domain.account.requireAccount
import com.mymoney.app.domain.model.AccountType
import com.mymoney.app.notification.AccountVault
import com.mymoney.app.notification.normalizedAccount
import java.util.UUID

// Called only inside the owning AccountRepository Room transaction.
internal class BankMappingStore(private val dao: BankMappingDao) {
  private fun BankAccountMapping.number() = AccountVault.open(
    encryptedNumber, "wallet:$walletId:$bank:$revision:$enabled", bank, token,
  )

  private fun BankAccountMapping.summary(): BankLink {
    val suffix = try { number().takeLast(4) } catch (_: Exception) { null }
    return BankLink(bank, token, suffix, enabled, revision)
  }

  suspend fun find(id: String) = dao.find(id)?.summary()

  suspend fun links() = dao.all().associate { it.walletId to it.summary() }

  suspend fun reveal(id: String, revision: String): String {
    val row = dao.find(id)?.takeIf { it.revision == revision }
      ?: throw AccountRuleViolation(AccountError.LINK_CHANGED)
    return protectedValue { row.number() }
  }

  suspend fun apply(account: AccountEntity, change: BankLinkChange?, now: Long) {
    val id = account.id
    if (change == null) {
      if (account.type == AccountType.CASH) requireAccount(dao.find(id) == null, AccountError.LINK_CHANGED)
      return
    }
    val old = dao.find(id)
    requireAccount(old?.revision == change.expectedRevision, AccountError.LINK_CHANGED)
    val bank = change.bank
    if (bank == null) {
      if (old != null) requireAccount(dao.remove(id) == 1, AccountError.LINK_CHANGED)
      return
    }
    requireAccount(account.isActive && account.type != AccountType.CASH, AccountError.LINK_UNAVAILABLE)
    val digits = if (change.number != null) {
      normalizedAccount(change.number) ?: throw AccountRuleViolation(AccountError.INVALID_BANK_NUMBER)
    } else {
      requireAccount(old?.bank == bank, AccountError.INVALID_BANK_NUMBER)
      protectedValue { checkNotNull(old).number() }
    }

    // Do not start a parallel token namespace after key loss.
    val links = links()
    requireAccount(links.values.all { it.lastFour != null }, AccountError.LINK_KEY_ERROR)
    val token = protectedValue { AccountVault.identity(bank, digits) }
    requireAccount(links.none { (wallet, link) -> wallet != id && link.bank == bank && link.token == token },
      AccountError.DUPLICATE_BANK_NUMBER)
    val revision = UUID.randomUUID().toString()
    val encrypted = protectedValue {
      AccountVault.seal(digits, "wallet:$id:$bank:$revision:${change.enabled}")
    }
    val row = BankAccountMapping(id, bank, token, encrypted, change.enabled, revision, now)
    if (old == null) dao.insert(row)
    else requireAccount(dao.update(row) == 1, AccountError.LINK_CHANGED)
  }

  private inline fun <T> protectedValue(block: () -> T): T = try {
    block()
  } catch (_: Exception) {
    throw AccountRuleViolation(AccountError.LINK_KEY_ERROR)
  }
}
