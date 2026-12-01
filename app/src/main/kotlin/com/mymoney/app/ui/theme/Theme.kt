package com.mymoney.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val LightColorScheme = lightColorScheme(
  primary = MoneyGreenLight,
  primaryContainer = MoneyGreenContainerLight,
  secondary = MoneyTealLight,
)

private val DarkColorScheme = darkColorScheme(
  primary = MoneyGreenDark,
  primaryContainer = MoneyGreenContainerDark,
  secondary = MoneyTealDark,
)

@Composable
fun MyMoneyTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  MaterialTheme(
    colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
    content = content,
  )
}
