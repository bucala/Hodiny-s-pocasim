package sk.bucala.flipweather.ui.homewidget

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import sk.bucala.flipweather.data.model.WeatherCondition
import sk.bucala.flipweather.ui.flipclock.drawHinge
import sk.bucala.flipweather.ui.flipclock.drawSplitGap
import sk.bucala.flipweather.ui.theme.FlipCardColors
import sk.bucala.flipweather.ui.theme.GlassColors
import sk.bucala.flipweather.ui.weather.drawWeather

/*
 * Statická grafika pre widget na ploche. RemoteViews nevedia kresliť vlastný Canvas, preto
 * sa rovnaký kód ako v aplikácii vyrenderuje do bitmáp. Čas (číslice) kreslí systémový
 * TextClock, ktorý launcher sám presne preklápa každú minútu – bez budíkov a bez behu na pozadí.
 */

/** Vyrenderuje [block] do ARGB bitmapy mimo obrazovky (funguje aj bez okna / Activity). */
fun renderImage(widthPx: Int, heightPx: Int, density: Density, block: DrawScope.() -> Unit): ImageBitmap {
    val image = ImageBitmap(widthPx.coerceAtLeast(1), heightPx.coerceAtLeast(1))
    CanvasDrawScope().draw(
        density = density,
        layoutDirection = LayoutDirection.Ltr,
        canvas = Canvas(image),
        size = Size(image.width.toFloat(), image.height.toFloat()),
        block = block,
    )
    return image
}

/** Statický snímok animovanej ikony – fáza, v ktorej oblak aj lúče vyzerajú „pokojne". */
fun DrawScope.drawStaticWeather(condition: WeatherCondition, isDay: Boolean) =
    drawWeather(condition, isDay, t = STILL_FRAME_TIME)

private const val STILL_FRAME_TIME = 0.35f

private fun cardCorner(cardH: Float, density: Float) =
    (cardH * 0.12f).coerceIn(minOf(10f * density, cardH * 0.2f), 18f * density)

/**
 * Spodná vrstva karty (pod číslicami): tieň na sklo, dve polovice s gradientom a odlesk hrany.
 * Rozmer obrázka = karta vrátane pántov ([FLIP_HINGE_OVERHANG] na každej strane).
 */
fun DrawScope.drawFlipCardFace(colors: FlipCardColors) {
    val overhang = size.width * FLIP_HINGE_OVERHANG
    val cardW = size.width - 2 * overhang
    val cardH = size.height
    val corner = cardCorner(cardH, density)
    // Mäkký tieň karty na sklenenú základňu (tesne pod kartou, aby sa neorezal).
    drawRoundRect(
        Color.Black.copy(alpha = 0.24f),
        topLeft = Offset(overhang, cardH * 0.03f),
        size = Size(cardW, cardH * 0.97f),
        cornerRadius = CornerRadius(corner),
    )
    drawRoundRect(
        Brush.verticalGradient(
            0f to colors.upperFace[0],
            0.5f to colors.upperFace[1],
            0.5f to colors.lowerFace[0],
            1f to colors.lowerFace[1],
            startY = 0f,
            endY = cardH * 0.97f,
        ),
        topLeft = Offset(overhang, 0f),
        size = Size(cardW, cardH * 0.97f),
        cornerRadius = CornerRadius(corner),
    )
    drawLine(
        colors.edgeHighlight,
        start = Offset(overhang + corner, 1.2f),
        end = Offset(overhang + cardW - corner, 1.2f),
        strokeWidth = 1.2f,
    )
}

/**
 * Horná vrstva karty (nad číslicami): stredová štrbina cez číslice a bočné pánty.
 * Zvyšok obrázka je priehľadný.
 */
fun DrawScope.drawFlipCardOverlay(colors: FlipCardColors) {
    val overhang = size.width * FLIP_HINGE_OVERHANG
    val cardW = size.width - 2 * overhang
    val cardH = size.height * 0.97f
    val centerY = cardH / 2f
    drawSplitGap(colors, overhang, cardW, centerY)
    drawHinge(colors, centerX = overhang, centerY = centerY, cardW = cardW, cardH = cardH)
    drawHinge(colors, centerX = overhang + cardW, centerY = centerY, cardW = cardW, cardH = cardH)
}

/** Sklenená doska / dock (mliečna výplň, lesk hore, vnútorný tieň dole, svetlý okraj). */
fun DrawScope.drawGlassPanel(colors: GlassColors, corner: Float) {
    val radius = CornerRadius(corner)
    val inset = 1f * density
    val panel = Size(size.width - 2 * inset, size.height - 2 * inset)
    val topLeft = Offset(inset, inset)
    // Jemný vonkajší tieň (náhrada za elevation).
    drawRoundRect(
        Color.Black.copy(alpha = 0.18f),
        topLeft = topLeft + Offset(0f, inset),
        size = panel,
        cornerRadius = radius,
    )
    drawRoundRect(Brush.verticalGradient(colors.fill), topLeft, panel, radius)
    drawRoundRect(
        Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.18f), Color.Transparent),
            startY = 0f,
            endY = size.height * 0.4f,
        ),
        topLeft,
        panel,
        radius,
    )
    drawRoundRect(
        Brush.verticalGradient(
            listOf(Color.Transparent, colors.innerShadow),
            startY = size.height * 0.7f,
            endY = size.height,
        ),
        topLeft,
        panel,
        radius,
    )
    drawRoundRect(
        Brush.verticalGradient(listOf(colors.borderTop, colors.borderBottom)),
        topLeft,
        panel,
        radius,
        style = Stroke(width = 1f * density),
    )
}
