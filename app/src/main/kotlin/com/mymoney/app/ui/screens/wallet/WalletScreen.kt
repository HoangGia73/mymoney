package com.mymoney.app.ui.screens.wallet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.mymoney.app.model.Wallet
import com.mymoney.app.model.WalletId
import com.mymoney.app.model.asVnd
import com.mymoney.app.ui.components.Glyph
import com.mymoney.app.ui.components.CardMotif
import com.mymoney.app.ui.components.IconBadge
import com.mymoney.app.ui.components.MoneyAmount
import com.mymoney.app.ui.components.MoneyCard
import com.mymoney.app.ui.components.ScreenColumn
import com.mymoney.app.ui.components.ScreenHeading
import com.mymoney.app.ui.theme.MoneyShape
import com.mymoney.app.ui.theme.Space

@Composable
fun WalletScreen(wallets: List<Wallet>, total: Long, modifier: Modifier = Modifier) {
  ScreenColumn(modifier) {
    ScreenHeading("Ví tiền")
    MoneyCard(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceVariant, padding = Space.page) {
      Text("Tổng số dư", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
      MoneyAmount(total.asVnd(), MaterialTheme.typography.displaySmall, Modifier.fillMaxWidth())
    }
    Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
      Text("Tài khoản", style = MaterialTheme.typography.titleLarge)
      wallets.forEach { wallet -> WalletCard(wallet) }
    }
  }
}

@Composable
fun WalletCard(wallet: Wallet, modifier: Modifier = Modifier) {
  val (glyph, surface, accent) = when (wallet.id) {
    WalletId.SALARY -> WalletCardStyle(Glyph.BANK, Color(0xFF631E2B), Color(0xFFFFB9C1))
    WalletId.SAVINGS -> WalletCardStyle(Glyph.SAVINGS, Color(0xFF442B56), Color(0xFFE4C7F7))
    WalletId.SPENDING -> WalletCardStyle(Glyph.WALLET, Color(0xFF104437), Color(0xFFB7EDD6))
    WalletId.CASH -> WalletCardStyle(Glyph.CASH, Color(0xFF54391C), Color(0xFFFFD69C))
  }
  Surface(
    modifier = modifier.fillMaxWidth(),
    color = surface,
    contentColor = Color(0xFFF8FAFC),
    shape = MoneyShape.card,
  ) {
    Box {
      CardMotif(Modifier.matchParentSize(), accent.copy(alpha = 0.13f))
      Column(Modifier.padding(Space.md), verticalArrangement = Arrangement.spacedBy(Space.md)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
          IconBadge(glyph, accent)
          Column(Modifier.weight(1f)) {
            Text(wallet.name, style = MaterialTheme.typography.titleMedium)
            Text(wallet.description, color = accent, style = MaterialTheme.typography.bodySmall)
          }
        }
        MoneyAmount(wallet.balance.asVnd(), MaterialTheme.typography.headlineSmall, Modifier.fillMaxWidth())
      }
    }
  }
}

private data class WalletCardStyle(val glyph: Glyph, val surface: Color, val accent: Color)
