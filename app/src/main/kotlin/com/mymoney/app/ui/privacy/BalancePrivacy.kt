package com.mymoney.app.ui.privacy

import androidx.compose.runtime.compositionLocalOf
import com.mymoney.app.model.asVnd

internal val LocalBalancesVisible = compositionLocalOf { true }

internal fun Long.privateVnd(visible: Boolean): String = if (visible) asVnd() else "••••••••"
