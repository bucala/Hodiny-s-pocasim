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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.isSpecified
import sk.bucala.flipweather.ui.flipclock.FlipDigitFontFamily
import kotlin.math.roundToInt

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
        style = style.copy(
            fontSize = style.fontSize * scale,
            lineHeight = if (style.lineHeight.isSpecified) style.lineHeight * scale else style.lineHeight,
        ),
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

/**
 * Horizontálne zúženie obsahu (napr. úzky font zamykacej obrazovky z Antonu).
 * Na rozdiel od TextGeometricTransform funguje rovnako na každej platforme a zúžená
 * šírka sa správne započíta do layoutu (zarovnanie na stred, medzery, dátum vedľa času).
 */
internal fun Modifier.horizontalScale(scale: Float): Modifier =
    if (scale == 1f) {
        this
    } else {
        layout { measurable, constraints ->
            val inner = if (constraints.hasBoundedWidth) {
                constraints.copy(
                    minWidth = (constraints.minWidth / scale).roundToInt(),
                    maxWidth = (constraints.maxWidth / scale).roundToInt(),
                )
            } else {
                constraints
            }
            val placeable = measurable.measure(inner)
            layout((placeable.width * scale).roundToInt(), placeable.height) {
                placeable.placeWithLayer(0, 0) {
                    scaleX = scale
                    transformOrigin = TransformOrigin(0f, 0.5f)
                }
            }
        }
    }

/**
 * Oreže výšku textu na výšku číslic/verzálok (od účiarie nahor). Display fonty ako Anton majú
 * veľké rezervy pre diakritiku a dotahy – bez tohto by bola pod časom zbytočná medzera.
 * Kreslí sa ďalej celý text (tieň ani diakritika sa neorežú), mení sa len rozmer v layoute.
 *
 * @param capHeightPx výška číslic v px (= fontSize × digitHeightEm daného fontu)
 */
internal fun Modifier.cropToCapHeight(capHeightPx: Float): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
    val baseline = placeable[FirstBaseline].takeIf { it != AlignmentLine.Unspecified } ?: placeable.height
    val height = capHeightPx.roundToInt().coerceIn(1, placeable.height)
    layout(placeable.width, height) {
        placeable.place(0, height - baseline)
    }
}
