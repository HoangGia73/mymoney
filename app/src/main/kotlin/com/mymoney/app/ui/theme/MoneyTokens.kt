package com.mymoney.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mymoney.app.R

internal object Space {
  val xxs = 4.dp
  val xs = 8.dp
  val sm = 12.dp
  val md = 16.dp
  val page = 20.dp
  val lg = 24.dp
  val xl = 32.dp
  val touch = 48.dp
}

internal object MoneyShape {
  val field = RoundedCornerShape(16.dp)
  val card = RoundedCornerShape(20.dp)
  val hero = RoundedCornerShape(24.dp)
}

private val BeVietnamPro = FontFamily(
  Font(R.font.be_vietnam_pro_regular, FontWeight.Normal),
  Font(R.font.be_vietnam_pro_medium, FontWeight.Medium),
  Font(R.font.be_vietnam_pro_semibold, FontWeight.SemiBold),
  Font(R.font.be_vietnam_pro_bold, FontWeight.Bold),
)

private fun style(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) =
  TextStyle(
    fontFamily = BeVietnamPro,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
  )

internal val MoneyTypography = Typography(
  displaySmall = style(36, 44, FontWeight.Bold),
  headlineMedium = style(27, 34, FontWeight.Bold),
  headlineSmall = style(24, 32, FontWeight.SemiBold),
  titleLarge = style(18, 25, FontWeight.SemiBold),
  titleMedium = style(16, 22, FontWeight.SemiBold),
  titleSmall = style(14, 20, FontWeight.SemiBold),
  bodyLarge = style(16, 23),
  bodyMedium = style(14, 21),
  bodySmall = style(12, 18),
  labelLarge = style(14, 20, FontWeight.SemiBold),
  labelMedium = style(12, 18, FontWeight.Medium),
  labelSmall = style(11, 15, FontWeight.Medium),
)
