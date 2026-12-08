package com.mymoney.app.ui.screens.wallet

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.mymoney.app.domain.account.AccountResult
import com.mymoney.app.domain.account.ManagedAccount
import com.mymoney.app.domain.account.WalletSnapshot
import com.mymoney.app.model.VietnameseLocale
import com.mymoney.app.model.asVnd
import com.mymoney.app.ui.components.CardMotif
import com.mymoney.app.ui.components.EmptyContent
import com.mymoney.app.ui.components.Glyph
import com.mymoney.app.ui.components.IconBadge
import com.mymoney.app.ui.components.MoneyAmount
import com.mymoney.app.ui.components.MoneyCard
import com.mymoney.app.ui.components.MoneyIconButton
import com.mymoney.app.ui.components.ScreenColumn
import com.mymoney.app.ui.components.ScreenHeading
import com.mymoney.app.ui.theme.MoneyShape
import com.mymoney.app.ui.theme.Space
import com.mymoney.app.ui.privacy.LocalBalancesVisible
import com.mymoney.app.ui.privacy.privateVnd
import java.math.MathContext
import java.text.NumberFormat

@Composable
internal fun WalletScreen(
  state: AccountResult<WalletSnapshot>?,
  onAdd: () -> Unit,
  onOpen: (String) -> Unit,
  onOrder: () -> Unit,
  onArchived: () -> Unit,
  onBalanceVisibilityChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  val balancesVisible = LocalBalancesVisible.current
  ScreenColumn(modifier) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
      ScreenHeading("Ví tiền", "Số dư thực tế từ dữ liệu cục bộ")
      Box(Modifier.weight(1f))
      MoneyIconButton(
        if (balancesVisible) Glyph.EYE else Glyph.EYE_OFF,
        if (balancesVisible) "Ẩn số dư" else "Hiện số dư",
      ) { onBalanceVisibilityChange(!balancesVisible) }
    }
    when (state) {
      null -> Box(Modifier.fillMaxWidth().padding(Space.xl), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
      }
      is AccountResult.Failure -> MoneyCard(Modifier.fillMaxWidth()) {
        EmptyContent(Glyph.WALLET, "Không thể tải ví tiền", state.error.messageVi)
      }
      is AccountResult.Success -> WalletContent(state.value, balancesVisible, onAdd, onOpen, onOrder, onArchived)
    }
  }
}

@Composable
private fun WalletContent(
  wallet: WalletSnapshot,
  balancesVisible: Boolean,
  onAdd: () -> Unit,
  onOpen: (String) -> Unit,
  onOrder: () -> Unit,
  onArchived: () -> Unit,
) {
  val shares = wallet.accounts.map { it.shareOf(wallet.totalAssets) }
  val percent = NumberFormat.getPercentInstance(VietnameseLocale).apply { maximumFractionDigits = 1 }
  MoneyCard(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceVariant, padding = Space.page) {
    Text("Tổng số dư", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
    MoneyAmount(wallet.totalAssets.privateVnd(balancesVisible), MaterialTheme.typography.displaySmall, Modifier.fillMaxWidth())
    Text("Phân bổ tài sản", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
    if (balancesVisible) AllocationBar(wallet.accounts, shares) else Text("Đã ẩn phân bổ tài sản")
  }
  Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
    Button(onClick = onAdd, modifier = Modifier.weight(1f)) { Text("Thêm tài khoản") }
    TextButton(onClick = onOrder) { Text("Sắp xếp") }
  }
  Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    Text("Tài khoản", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
    TextButton(onClick = onArchived) { Text("Đã lưu trữ") }
  }
  if (wallet.accounts.isEmpty()) {
    MoneyCard(Modifier.fillMaxWidth()) {
      EmptyContent(Glyph.WALLET, "Chưa có tài khoản", "Thêm tài khoản để bắt đầu quản lý số dư.")
    }
  } else {
    Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
      wallet.accounts.forEachIndexed { index, account ->
        WalletCard(account, if (balancesVisible) percent.format(shares[index]) else "•••", balancesVisible) { onOpen(account.id) }
      }
    }
  }
}

@Composable
private fun AllocationBar(accounts: List<ManagedAccount>, shares: List<Double>) {
  val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
  val track = MaterialTheme.colorScheme.outlineVariant
  val segmentColors = accounts.map { account ->
    val style = account.cardStyle()
    if (dark) style.accent else style.surface
  }
  Canvas(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape)) {
    drawRect(track)
    var left = 0f
    shares.forEachIndexed { index, share ->
      val width = size.width * share.toFloat()
      if (width > 0f) {
        drawRect(segmentColors[index], topLeft = Offset(left, 0f), size = Size(width, size.height))
        left += width
      }
    }
  }
}

@Composable
private fun WalletCard(account: ManagedAccount, allocation: String, balancesVisible: Boolean, onClick: () -> Unit) {
  val (glyph, surface, accent) = account.cardStyle()
  Surface(
    modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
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
            Text(account.name, style = MaterialTheme.typography.titleMedium)
            Text(account.description ?: account.type.labelVi(), color = accent, style = MaterialTheme.typography.bodySmall)
          }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Space.xs), verticalAlignment = Alignment.CenterVertically) {
          MoneyAmount(account.balance.privateVnd(balancesVisible), MaterialTheme.typography.headlineSmall, Modifier.weight(1f))
          Text(allocation, color = accent, style = MaterialTheme.typography.labelMedium)
        }
      }
    }
  }
}

private data class WalletCardStyle(val glyph: Glyph, val surface: Color, val accent: Color)

internal fun ManagedAccount.glyph(): Glyph = when (icon) {
  "savings" -> Glyph.SAVINGS
  "cash" -> Glyph.CASH
  "wallet" -> Glyph.WALLET
  else -> Glyph.BANK
}

private fun ManagedAccount.cardStyle(): WalletCardStyle {
  val base = Color(color.toLong() and 0xFFFFFFFF)
  val surface = if (base.luminance() > 0.55f) Color(0xFF243447) else base
  val accent = when (icon) {
    "savings" -> Color(0xFFE4C7F7)
    "cash" -> Color(0xFFFFD69C)
    "wallet" -> Color(0xFFB7EDD6)
    else -> Color(0xFFFFB9C1)
  }
  return WalletCardStyle(glyph(), surface, accent)
}

private fun ManagedAccount.shareOf(total: Long): Double =
  if (total == 0L) 0.0 else balance.toBigDecimal().divide(total.toBigDecimal(), MathContext.DECIMAL64).toDouble()

internal fun com.mymoney.app.domain.model.AccountType.labelVi(): String = when (this) {
  com.mymoney.app.domain.model.AccountType.BANK -> "Ngân hàng"
  com.mymoney.app.domain.model.AccountType.SAVINGS -> "Tiết kiệm"
  com.mymoney.app.domain.model.AccountType.CASH -> "Tiền mặt"
}
