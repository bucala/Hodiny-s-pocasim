@file:OptIn(ExperimentalTextApi::class)

package sk.bucala.flipweather.ui.flipclock

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.DeviceFontFamilyName
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import sk.bucala.flipweather.ui.theme.FlipCardColors
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/** Pomer šírka : výška celej karty vrátane pántov. */
const val FLIP_CARD_ASPECT = 1.12f

/** Časť šírky komponentu, o ktorú pánty vytŕčajú mimo kartu (na každej strane). */
private const val HINGE_OVERHANG = 0.03f

private const val FALL_DURATION_MS = 210

/** Tučný kondenzovaný systémový font (Roboto Condensed Bold na väčšine zariadení). */
val FlipDigitFontFamily = FontFamily(
    Font(DeviceFontFamilyName("sans-serif-condensed"), FontWeight.Bold),
)

/**
 * Jedna mechanická split-flap karta (napr. „09").
 *
 * Vrstvy (zdola nahor):
 *  1. statická horná polovica – NOVÁ hodnota (odkrýva sa pod padajúcou klapkou),
 *  2. statická spodná polovica – STARÁ hodnota (kým na ňu nedopadne nová klapka),
 *  3. horná klapka – STARÁ hodnota, rotationX 0° → -90° okolo stredovej osi,
 *  4. spodná klapka – NOVÁ hodnota (rub klapky), rotationX 90° → 0° s doklepnutím,
 *  5. overlay – stredová štrbina, bočné pánty, voliteľný AM/PM štítok.
 *
 * Progres 0 → 1 zodpovedá uhlu klapky 0° → -180°; v polovici (-90°) sa klapka
 * „otočí" a ďalej kreslíme jej rub (spodnú polovicu novej hodnoty).
 */
@Composable
fun FlipCard(
    value: String,
    colors: FlipCardColors,
    modifier: Modifier = Modifier,
    cornerLabel: String? = null,
) {
    var current by remember { mutableStateOf(value) }
    var previous by remember { mutableStateOf(value) }
    val progress = remember { Animatable(1f) }

    LaunchedEffect(value) {
        if (value == current) return@LaunchedEffect
        previous = current
        current = value
        progress.snapTo(0f)
        // Klapka padá zrýchlene (gravitácia)…
        progress.animateTo(0.5f, tween(FALL_DURATION_MS, easing = FastOutLinearInEasing))
        // …a po dopade mechanicky doklepne (pružina s prekmitom).
        progress.animateTo(1f, spring(dampingRatio = 0.38f, stiffness = 900f))
        previous = current
    }

    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current

    BoxWithConstraints(modifier) {
        val widthPx = constraints.maxWidth.toFloat()
        val heightPx = constraints.maxHeight.toFloat()
        val overhang = widthPx * HINGE_OVERHANG
        val cardW = widthPx - 2 * overhang
        val cardH = heightPx
        val halfH = cardH / 2f
        val dp = density.density
        // Zaoblenie 14–18 dp pri bežnej veľkosti, pri malých kartách úmerne menšie.
        val corner = (cardH * 0.12f).coerceIn(minOf(10f * dp, cardH * 0.2f), 18f * dp)

        // Veľkosť písma: ~80 % výšky karty, no dve číslice sa musia zmestiť do ~88 % šírky.
        val fontSizePx = remember(cardW, cardH) {
            val reference = cardH * 0.80f
            val probe = textMeasurer.measure(
                "88",
                TextStyle(
                    fontFamily = FlipDigitFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = with(density) { reference.toSp() },
                    letterSpacing = with(density) { (-reference * 0.02f).toSp() },
                ),
            )
            reference * minOf(1f, cardW * 0.88f / probe.size.width.coerceAtLeast(1))
        }
        val digitStyle = remember(colors, fontSizePx) {
            TextStyle(
                fontFamily = FlipDigitFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = with(density) { fontSizePx.toSp() },
                color = colors.digit,
                letterSpacing = with(density) { (-fontSizePx * 0.02f).toSp() },
                shadow = Shadow(colors.digitShadow, Offset(0f, fontSizePx * 0.012f), fontSizePx * 0.02f),
            )
        }
        val currentLayout = remember(current, digitStyle) { textMeasurer.measure(current, digitStyle) }
        val previousLayout = remember(previous, digitStyle) { textMeasurer.measure(previous, digitStyle) }
        val labelLayout = remember(cornerLabel, colors, cardH) {
            cornerLabel?.let {
                textMeasurer.measure(
                    it,
                    TextStyle(
                        fontFamily = FlipDigitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = with(density) { (cardH * 0.11f).toSp() },
                        color = colors.digit.copy(alpha = 0.7f),
                    ),
                )
            }
        }
        val geometry = CardGeometry(cardW, cardH, corner, fontSizePx)

        val cardWDp = with(density) { cardW.toDp() }
        val halfHDp = with(density) { halfH.toDp() }
        val camera = 14f * density.density

        Box(Modifier.fillMaxSize()) {
            // 1 + 2: statické polovice + vrhnutý tieň padajúcej klapky.
            Canvas(Modifier.fillMaxSize()) {
                val p = progress.value.coerceIn(0f, 1f)
                // Mäkký tieň karty na sklenenú základňu.
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.28f),
                    topLeft = Offset(overhang, cardH * 0.035f),
                    size = Size(cardW, cardH),
                    cornerRadius = CornerRadius(corner),
                )
                val revealShade = if (p < 0.5f) (1f - p / 0.5f) * 0.45f else 0f
                translate(left = overhang) {
                    drawCardHalf(currentLayout, upper = true, colors, geometry, revealShade, revealShade * 0.4f)
                }
                val cast = sin(PI.toFloat() * p) * 0.42f
                translate(left = overhang, top = halfH) {
                    drawCardHalf(previousLayout, upper = false, colors, geometry, cast, cast * 0.25f)
                }
            }

            // 3: horná klapka (stará hodnota) padá k stredovej osi.
            Canvas(
                Modifier
                    .offset { IntOffset(overhang.roundToInt(), 0) }
                    .size(cardWDp, halfHDp)
                    .graphicsLayer {
                        val p = progress.value
                        alpha = if (p < 0.5f) 1f else 0f
                        rotationX = -180f * p.coerceIn(0f, 0.5f)
                        transformOrigin = TransformOrigin(0.5f, 1f)
                        cameraDistance = camera
                    },
            ) {
                val p = progress.value.coerceIn(0f, 0.5f)
                val shade = p / 0.5f * 0.30f
                drawCardHalf(previousLayout, upper = true, colors, geometry, shade * 0.6f, shade)
            }

            // 4: spodná klapka (rub = nová hodnota) dopadá a doklepne.
            Canvas(
                Modifier
                    .offset { IntOffset(overhang.roundToInt(), halfH.roundToInt()) }
                    .size(cardWDp, halfHDp)
                    .graphicsLayer {
                        val p = progress.value
                        alpha = if (p >= 0.5f) 1f else 0f
                        // Prekmit progresu > 1 → malý záporný uhol = mechanické doklepnutie.
                        rotationX = 180f * (1f - p.coerceAtLeast(0.5f))
                        transformOrigin = TransformOrigin(0.5f, 0f)
                        cameraDistance = camera
                    },
            ) {
                val p = progress.value.coerceAtLeast(0.5f)
                val shade = ((1f - p) / 0.5f * 0.38f).coerceIn(0f, 0.38f)
                drawCardHalf(currentLayout, upper = false, colors, geometry, shade, shade * 0.5f)
            }

            // 5: štrbina, pánty, AM/PM.
            Canvas(Modifier.fillMaxSize()) {
                drawSplitGap(colors, overhang, cardW, halfH)
                drawHinge(colors, centerX = overhang, centerY = halfH, cardW = cardW, cardH = cardH)
                drawHinge(colors, centerX = overhang + cardW, centerY = halfH, cardW = cardW, cardH = cardH)
                labelLayout?.let {
                    drawText(
                        it,
                        topLeft = Offset(overhang + cardW * 0.07f, cardH - cardH * 0.07f - it.size.height),
                    )
                }
            }
        }
    }
}

private class CardGeometry(
    val cardW: Float,
    val cardH: Float,
    val corner: Float,
    val fontSizePx: Float,
)

/**
 * Nakreslí jednu polovicu karty do oblasti (0, 0, cardW, cardH / 2).
 * Kreslí sa celá karta posunutá hore/dole a orezaná na polovicu, takže číslice
 * aj gradient sú medzi polovicami presne zarovnané.
 */
private fun DrawScope.drawCardHalf(
    layout: TextLayoutResult,
    upper: Boolean,
    colors: FlipCardColors,
    g: CardGeometry,
    shadeTop: Float,
    shadeBottom: Float,
) {
    val halfH = g.cardH / 2f
    clipRect(0f, 0f, g.cardW, halfH) {
        translate(top = if (upper) 0f else -halfH) {
            val face = Brush.verticalGradient(
                0f to colors.upperFace[0],
                0.5f to colors.upperFace[1],
                0.5f to colors.lowerFace[0],
                1f to colors.lowerFace[1],
                startY = 0f,
                endY = g.cardH,
            )
            drawRoundRect(brush = face, size = Size(g.cardW, g.cardH), cornerRadius = CornerRadius(g.corner))

            // Opticky centrované číslice: stred verzálok (≈ 0.71 em) na strede karty.
            val capHeight = g.fontSizePx * 0.71f
            val top = halfH - (layout.firstBaseline - capHeight / 2f)
            drawText(layout, topLeft = Offset((g.cardW - layout.size.width) / 2f, top))

            if (upper) {
                // Odlesk horného okraja karty.
                drawLine(
                    colors.edgeHighlight,
                    start = Offset(g.corner, 1.2f),
                    end = Offset(g.cardW - g.corner, 1.2f),
                    strokeWidth = 1.2f,
                )
            }
            // Tieňovanie (pád klapky / vrhnutý tieň) – v tvare karty, aby rohy ostali zaoblené.
            if (shadeTop > 0.001f || shadeBottom > 0.001f) {
                val start = if (upper) 0f else halfH
                drawRoundRect(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = shadeTop), Color.Black.copy(alpha = shadeBottom)),
                        startY = start,
                        endY = start + halfH,
                    ),
                    size = Size(g.cardW, g.cardH),
                    cornerRadius = CornerRadius(g.corner),
                )
            }
        }
    }
}

internal fun DrawScope.drawSplitGap(colors: FlipCardColors, left: Float, cardW: Float, centerY: Float) {
    val gap = (size.height * 0.014f).coerceIn(1.5f, 4f)
    drawRect(colors.splitGap, topLeft = Offset(left, centerY - gap / 2f), size = Size(cardW, gap))
    drawLine(
        colors.splitHighlight,
        start = Offset(left, centerY + gap / 2f + 0.6f),
        end = Offset(left + cardW, centerY + gap / 2f + 0.6f),
        strokeWidth = 1f,
    )
}

/** Malý kovový valček pántu centrovaný na okraji karty v úrovni štrbiny. */
internal fun DrawScope.drawHinge(colors: FlipCardColors, centerX: Float, centerY: Float, cardW: Float, cardH: Float) {
    val w = cardW * 0.055f
    val h = cardH * 0.17f
    val topLeft = Offset(centerX - w / 2f, centerY - h / 2f)
    val radius = CornerRadius(w / 2f)
    // Tieň pod pántom.
    drawRoundRect(
        Color.Black.copy(alpha = 0.35f),
        topLeft = topLeft + Offset(0f, h * 0.06f),
        size = Size(w, h),
        cornerRadius = radius,
    )
    // Valec s osou rovnobežnou so štrbinou → svetlo sa láme vertikálne.
    drawRoundRect(
        Brush.verticalGradient(colors.hinge, startY = topLeft.y, endY = topLeft.y + h),
        topLeft = topLeft,
        size = Size(w, h),
        cornerRadius = radius,
    )
    // Horizontálna vrstva – zaoblenie do strán.
    drawRoundRect(
        Brush.horizontalGradient(
            listOf(Color.Black.copy(alpha = 0.35f), Color.Transparent, Color.Black.copy(alpha = 0.35f)),
            startX = topLeft.x,
            endX = topLeft.x + w,
        ),
        topLeft = topLeft,
        size = Size(w, h),
        cornerRadius = radius,
    )
    drawRoundRect(colors.hingeOutline, topLeft, Size(w, h), radius, style = Stroke(width = 1f))
    // Os pántu prechádzajúca štrbinou.
    drawLine(colors.hingeOutline, Offset(topLeft.x, centerY), Offset(topLeft.x + w, centerY), strokeWidth = 1.2f)
    // Drobný lesklý bod.
    drawCircle(Color.White.copy(alpha = 0.55f), radius = w * 0.12f, center = Offset(centerX - w * 0.12f, centerY - h * 0.22f))
}
