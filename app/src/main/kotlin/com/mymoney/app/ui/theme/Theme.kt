package com.mymoney.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

enum class ThemeMode(val label: String) {
  DARK("Giao diện tối"),
  LIGHT("Giao diện sáng"),
  SYSTEM("Theo hệ thống"),
}

data class MoneyColors(val income: Color, val expense: Color, val muted: Color)

private val DarkMoneyColors = MoneyColors(Color(0xFF34D399), Color(0xFFFB7185), Color(0xFF64748B))
private val LightMoneyColors = MoneyColors(Color(0xFF087154), Color(0xFFAF2444), Color(0xFF617187))
private val LocalMoneyColors = staticCompositionLocalOf { DarkMoneyColors }
val MaterialTheme.moneyColors: MoneyColors
  @Composable get() = LocalMoneyColors.current

private val LightColorScheme = lightColorScheme(
  background = Color(0xFFF4F7F6),
  surface = Color(0xFFFFFFFF),
  surfaceVariant = Color(0xFFE8EFED),
  surfaceContainerHigh = Color(0xFFEFF4F2),
  onBackground = Color(0xFF13241F),
  onSurface = Color(0xFF13241F),
  onSurfaceVariant = Color(0xFF485E57),
  outline = Color(0xFF62746C),
  outlineVariant = Color(0xFFD8E4DE),
  primary = Color(0xFF006B51),
  onPrimary = Color.White,
  primaryContainer = Color(0xFFD8F2E7),
  onPrimaryContainer = Color(0xFF064D3C),
  secondaryContainer = Color(0xFFD8F2E7),
  onSecondaryContainer = Color(0xFF064D3C),
  error = LightMoneyColors.expense,
)

private val DarkColorScheme = darkColorScheme(
  background = Color(0xFF0B1120),
  surface = Color(0xFF151E2E),
  surfaceVariant = Color(0xFF1C293B),
  surfaceContainerHigh = Color(0xFF1C293B),
  onBackground = Color(0xFFF8FAFC),
  onSurface = Color(0xFFF8FAFC),
  onSurfaceVariant = Color(0xFF94A3B8),
  outline = DarkMoneyColors.muted,
  outlineVariant = Color(0xFF253247),
  primary = Color(0xFF10B981),
  onPrimary = Color(0xFF04271E),
  primaryContainer = Color(0xFF14382F),
  onPrimaryContainer = Color(0xFFA7F3D0),
  secondaryContainer = Color(0xFF14382F),
  onSecondaryContainer = Color(0xFFA7F3D0),
  error = DarkMoneyColors.expense,
)

@Composable
fun ThemeMode.isDark(): Boolean = when (this) {
  ThemeMode.DARK -> true
  ThemeMode.LIGHT -> false
  ThemeMode.SYSTEM -> isSystemInDarkTheme()
}

@Composable
fun MyMoneyTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
  val amounts = if (darkTheme) DarkMoneyColors else LightMoneyColors
  CompositionLocalProvider(LocalMoneyColors provides amounts) {
    MaterialTheme(
      colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
      typography = MoneyTypography,
      content = content,
    )
  }
}
