package com.mymoney.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

enum class ThemeMode(val label: String, val description: String) {
  DARK("Giao diện tối", "Tối và dịu mắt"),
  LIGHT("Giao diện sáng", "Sáng và rõ nét"),
  SYSTEM("Theo hệ thống", "Tự đổi theo cài đặt thiết bị"),
}

data class MoneyColors(val income: Color, val expense: Color)

private val LocalMoneyColors = staticCompositionLocalOf { MoneyColors(Color(0xFF34D399), Color(0xFFF87171)) }
val MaterialTheme.moneyColors: MoneyColors
  @Composable get() = LocalMoneyColors.current

private val LightColorScheme = lightColorScheme(
  background = Color(0xFFF2F6F7),
  surface = Color.White,
  surfaceVariant = Color(0xFFEAF0F3),
  surfaceContainerHigh = Color(0xFFEAF0F3),
  onBackground = Color(0xFF101C2B),
  onSurface = Color(0xFF101C2B),
  onSurfaceVariant = Color(0xFF46586D),
  outline = Color(0xFF738297),
  outlineVariant = Color(0xFFD9E2E9),
  primary = Color(0xFF00694F),
  onPrimary = Color.White,
  primaryContainer = Color(0xFFD5F5E8),
  onPrimaryContainer = Color(0xFF064D3C),
  secondaryContainer = Color(0xFFD5F5E8),
  onSecondaryContainer = Color(0xFF064D3C),
  error = Color(0xFFB42335),
)

private val DarkColorScheme = darkColorScheme(
  background = Color(0xFF0B1120),
  surface = Color(0xFF151E2E),
  surfaceVariant = Color(0xFF1C283B),
  surfaceContainerHigh = Color(0xFF1C283B),
  onBackground = Color(0xFFF8FAFC),
  onSurface = Color(0xFFF8FAFC),
  onSurfaceVariant = Color(0xFF94A3B8),
  outline = Color(0xFF65768A),
  outlineVariant = Color(0xFF1E293B),
  primary = Color(0xFF10B981),
  onPrimary = Color(0xFF04271E),
  primaryContainer = Color(0xFF14382F),
  onPrimaryContainer = Color(0xFFA7F3D0),
  secondaryContainer = Color(0xFF14382F),
  onSecondaryContainer = Color(0xFFA7F3D0),
  error = Color(0xFFF87171),
)

private val MoneyTypography = Typography(
  displaySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 36.sp, lineHeight = 44.sp),
  headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 36.sp),
  titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 28.sp),
  titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 24.sp),
)

@Composable
fun ThemeMode.isDark(): Boolean = when (this) {
  ThemeMode.DARK -> true
  ThemeMode.LIGHT -> false
  ThemeMode.SYSTEM -> isSystemInDarkTheme()
}

@Composable
fun MyMoneyTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
  val amounts = if (darkTheme) MoneyColors(Color(0xFF34D399), Color(0xFFF87171))
  else MoneyColors(Color(0xFF007656), Color(0xFFB42335))
  CompositionLocalProvider(LocalMoneyColors provides amounts) {
    MaterialTheme(
      colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
      typography = MoneyTypography,
      content = content,
    )
  }
}
