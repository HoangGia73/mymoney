package com.mymoney.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mymoney.app.model.Category

enum class Glyph(val outline: String) {
  BRAND("M5 18V13 M12 18V9 M19 18V5 M4 21H20"),
  HOME("M3 10L12 3L21 10V20H15V14H9V20H3Z"),
  WALLET("M20 8V6H5C2 6 2 3 5 3H18V6 M3 5V18Q3 21 6 21H20V8Z M20 11H15Q11 14 15 17H20 M15.5 14H16"),
  PLUS("M12 5V19 M5 12H19"),
  CHART("M4 4V20H21 M8 16V12 M13 16V7 M18 16V10"),
  SETTINGS("M9 3H15L16 6L19 7L22 10L20 12L22 14L19 17L16 18L15 21H9L8 18L5 17L2 14L4 12L2 10L5 7L8 6Z M15 12A3 3 0 1 0 9 12A3 3 0 1 0 15 12Z"),
  BELL("M5 17H19L17 14V9A5 5 0 0 0 7 9V14Z M10 20H14"),
  EYE("M2 12Q12 0 22 12Q12 24 2 12Z M15 12A3 3 0 1 0 9 12A3 3 0 1 0 15 12Z"),
  EYE_OFF("M3 3L21 21 M10 5Q16 4 22 12L19 15 M5 8L2 12Q8 20 15 18"),
  DOWN_LEFT("M18 6L6 18 M6 9V18H15"),
  UP_RIGHT("M6 18L18 6 M9 6H18V15"),
  CALENDAR("M4 6H20V21H4Z M8 3V9 M16 3V9 M4 11H20 M8 15H9 M12 15H13 M16 15H17"),
  BANK("M3 9L12 4L21 9Z M6 12V17 M12 12V17 M18 12V17 M3 20H21"),
  SAVINGS("M5 10Q6 6 12 6L16 4V7L20 8V11H22V15H19L17 20H14V17H9V20H6L5 15Q2 15 2 11 M16 10H17 M9 9H13"),
  CASH("M2 6H22V18H2Z M6 12H7 M17 12H18 M15 12A3 3 0 1 0 9 12A3 3 0 1 0 15 12Z"),
  FOOD("M4 3V9Q6 13 8 9V3 M6 3V21 M18 3Q14 5 14 12H18 M18 3V21"),
  BAG("M5 8H19L21 21H3Z M9 9V6A3 3 0 0 1 15 6V9"),
  CAR("M5 10L7 5H17L19 10 M3 16V11L5 10H19L21 11V16Z M5 16V19 M19 16V19 M6 13H8 M16 13H18"),
  RECEIPT("M5 3H19V21L15 19L12 21L9 19L5 21Z M8 8H16 M8 12H16 M8 16H13"),
  ARROW_LEFT("M14 5L7 12L14 19 M7 12H21"),
  CHEVRON_LEFT("M15 5L8 12L15 19"),
  CHEVRON_RIGHT("M9 5L16 12L9 19"),
  CHEVRON_DOWN("M5 9L12 16L19 9"),
  MOON("M20 15A8 8 0 0 1 9 4A8 8 0 1 0 20 15Z"),
  SUN("M12 2V4 M12 20V22 M2 12H4 M20 12H22 M5 5L6 6 M18 18L19 19 M5 19L6 18 M18 6L19 5 M17 12A5 5 0 1 0 7 12A5 5 0 1 0 17 12Z"),
  SYSTEM("M3 4H21V17H3Z M12 17V21 M8 21H16"),
  LOCK("M6 10H18V21H6Z M8 10V7A4 4 0 0 1 16 7V10 M12 14V17"),
  CLOUD("M6 18Q2 18 2 14Q2 10 7 10Q8 4 13 4Q18 4 19 10Q22 10 22 14Q22 18 18 18Z"),
  CHECK("M5 12L10 17L20 7"),
}

fun Category.glyph(): Glyph = when (this) {
  Category.FOOD -> Glyph.FOOD
  Category.SHOPPING -> Glyph.BAG
  Category.TRANSPORT -> Glyph.CAR
  Category.BILLS, Category.OTHER_EXPENSE -> Glyph.RECEIPT
  Category.SALARY, Category.BONUS, Category.OTHER_INCOME -> Glyph.DOWN_LEFT
}

@Composable
fun MoneyIcon(
  glyph: Glyph,
  tint: Color = LocalContentColor.current,
  size: Dp = 24.dp,
  description: String? = null,
) {
  val path = remember(glyph) { PathParser().parsePathString(glyph.outline).toPath() }
  val modifier = if (description == null) Modifier else Modifier.semantics { contentDescription = description }
  Canvas(modifier.size(size)) {
    scale(this.size.width / 24f, this.size.height / 24f, pivot = Offset.Zero) {
      drawPath(path, tint, style = Stroke(width = 1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
  }
}
