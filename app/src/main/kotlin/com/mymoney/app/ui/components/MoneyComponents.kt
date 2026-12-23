package com.mymoney.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mymoney.app.R
import com.mymoney.app.ui.theme.MoneyShape
import com.mymoney.app.ui.theme.Space

@Composable
fun ScreenColumn(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
  Box(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
    Column(
      modifier = Modifier
        .widthIn(max = 640.dp)
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = Space.page, vertical = Space.md),
      verticalArrangement = Arrangement.spacedBy(Space.page),
      content = content,
    )
  }
}

@Composable
fun ScreenHeading(title: String, subtitle: String? = null) {
  Column(verticalArrangement = Arrangement.spacedBy(Space.xxs)) {
    Text(title, style = MaterialTheme.typography.headlineMedium)
    if (subtitle != null) {
      Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
    }
  }
}

@Composable
fun MoneyCard(
  modifier: Modifier = Modifier,
  color: Color = MaterialTheme.colorScheme.surface,
  padding: Dp = Space.md,
  content: @Composable ColumnScope.() -> Unit,
) {
  Surface(
    modifier = modifier,
    color = color,
    contentColor = MaterialTheme.colorScheme.onSurface,
    shape = MoneyShape.card,
  ) {
    Column(
      modifier = Modifier.padding(padding),
      verticalArrangement = Arrangement.spacedBy(Space.sm),
      content = content,
    )
  }
}

@Composable
fun MoneyAmount(
  text: String,
  style: TextStyle,
  modifier: Modifier = Modifier,
  color: Color = LocalContentColor.current,
  alignment: TextAlign = TextAlign.Start,
) {
  BasicText(
    text = text,
    modifier = modifier,
    style = style.copy(color = color, textAlign = alignment),
    autoSize = TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = style.fontSize, stepSize = 0.5.sp),
    maxLines = 1,
  )
}

@Composable
fun MoneyProgress(progress: () -> Float, color: Color, modifier: Modifier = Modifier) {
  val track = MaterialTheme.colorScheme.outlineVariant
  Box(
    modifier.fillMaxWidth().height(6.dp).semantics {
      progressBarRangeInfo = ProgressBarRangeInfo(progress().coerceIn(0f, 1f), 0f..1f)
    }.background(track, RoundedCornerShape(50)),
  ) {
    Box(
      Modifier.fillMaxWidth(progress().coerceIn(0f, 1f)).height(6.dp)
        .background(color, RoundedCornerShape(50)),
    )
  }
}

@Composable
fun CardMotif(modifier: Modifier = Modifier, tint: Color) {
  Canvas(modifier) {
    val center = Offset(size.width * 0.95f, size.height * 0.18f)
    repeat(4) { index ->
      drawCircle(
        color = tint,
        radius = (28 + 20 * index).dp.toPx(),
        center = center,
        style = Stroke(1.dp.toPx()),
      )
    }
  }
}

@Composable
fun MoneyIconButton(glyph: Glyph, label: String, onClick: () -> Unit) {
  val colors = MaterialTheme.colorScheme
  IconButton(
    onClick = onClick,
    modifier = Modifier.size(Space.touch).background(colors.surfaceVariant, MoneyShape.field),
  ) {
    MoneyIcon(glyph, tint = colors.onSurface, size = 20.dp, description = label)
  }
}

@Composable
internal fun AppAvatar() {
  Image(
    painter = painterResource(R.drawable.my_money_avatar),
    contentDescription = null,
    modifier = Modifier.size(44.dp),
  )
}

@Composable
fun IconBadge(glyph: Glyph, tint: Color, background: Color = tint.copy(alpha = 0.13f)) {
  Box(
    Modifier.size(40.dp).background(background, RoundedCornerShape(12.dp)),
    contentAlignment = Alignment.Center,
  ) {
    MoneyIcon(glyph, tint = tint, size = 22.dp)
  }
}

@Composable
fun EmptyContent(icon: Glyph, title: String, message: String) {
  Column(
    modifier = Modifier.fillMaxWidth().padding(12.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    IconBadge(icon, MaterialTheme.colorScheme.primary)
    Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    Text(
      message,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )
  }
}
