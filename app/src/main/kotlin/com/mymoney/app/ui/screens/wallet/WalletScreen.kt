package com.mymoney.app.ui.screens.wallet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.mymoney.app.model.Wallet
import com.mymoney.app.model.WalletId
import com.mymoney.app.model.asVnd
import com.mymoney.app.ui.components.Glyph
import com.mymoney.app.ui.components.IconBadge
import com.mymoney.app.ui.components.MoneyCard
import com.mymoney.app.ui.components.ScreenColumn
import com.mymoney.app.ui.components.ScreenHeading

@Composable
fun WalletScreen(wallets: List<Wallet>, total: Long, modifier: Modifier = Modifier) {
  ScreenColumn(modifier) {
    ScreenHeading("Ví tiền")
    MoneyCard(Modifier.fillMaxWidth()) {
      Text("Tổng số dư", color = MaterialTheme.colorScheme.onSurfaceVariant)
      Text(total.asVnd(), style = MaterialTheme.typography.displaySmall)
      Text("${wallets.size} tài khoản mẫu", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
    Text("Tài khoản", style = MaterialTheme.typography.titleLarge)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
      wallets.forEach { wallet -> WalletCard(wallet) }
    }
  }
}

@Composable
fun WalletCard(wallet: Wallet, modifier: Modifier = Modifier) {
  val (glyph, tint) = when (wallet.id) {
    WalletId.SALARY -> Glyph.BANK to Color(0xFFC94656)
    WalletId.SAVINGS -> Glyph.SAVINGS to Color(0xFF9D6AD9)
    WalletId.SPENDING -> Glyph.WALLET to Color(0xFF259770)
    WalletId.CASH -> Glyph.CASH to Color(0xFFCC8A26)
  }
  MoneyCard(modifier.fillMaxWidth()) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      IconBadge(glyph, tint)
      Column(Modifier.weight(1f)) {
        Text(wallet.name, style = MaterialTheme.typography.titleMedium)
        Text(wallet.description, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
      }
    }
    Text(wallet.balance.asVnd(), style = MaterialTheme.typography.titleLarge)
  }
}
