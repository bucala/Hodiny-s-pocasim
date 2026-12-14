package sk.bucala.flipweather.ui.widget

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import sk.bucala.flipweather.ui.flipclock.FlipDigitFontFamily

/** Text s jemným drop shadow – čitateľný cez tapetu aj cez prekrývajúci oblak. */
internal fun shadowed(
    size: TextUnit,
    color: Color,
    shadow: Color,
    weight: FontWeight = FontWeight.Normal,
    condensed: Boolean = false,
) = TextStyle(
    fontSize = size,
    lineHeight = size * 1.12f,
    color = color,
    fontWeight = weight,
    fontFamily = if (condensed) FlipDigitFontFamily else null,
    shadow = Shadow(shadow, Offset(0f, 2f), 6f),
)

/** Jednoriadkový text, ktorý sa pri pretečení zmenší (dlhé názvy miest/stavov). */
@Composable
internal fun AutoShrinkText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    minScale: Float = 0.6f,
) {
    var scale by remember(text, style) { mutableFloatStateOf(1f) }
    var settled by remember(text, style) { mutableStateOf(false) }
    Text(
        text,
        style = style.copy(fontSize = style.fontSize * scale, lineHeight = style.lineHeight * scale),
        maxLines = 1,
        softWrap = false,
        // Počas merania orezávame (Ellipsis by pretečenie zamaskoval); „…" až na minimálnej veľkosti.
        overflow = if (scale > minScale) TextOverflow.Clip else TextOverflow.Ellipsis,
        modifier = modifier.drawWithContent { if (settled) drawContent() },
        onTextLayout = { result ->
            if (result.didOverflowWidth && scale > minScale) {
                scale = (scale * 0.92f).coerceAtLeast(minScale)
            } else {
                settled = true
            }
        },
    )
}
