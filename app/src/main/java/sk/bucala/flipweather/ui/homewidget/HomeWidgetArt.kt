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
import sk.bucala.flipweather.settings.IconSet
import sk.bucala.flipweather.ui.weather.drawWeather
import sk.bucala.flipweather.ui.weather.drawWeatherIcon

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

/**
 * Statická ikona zvolenej sady; pri pôvodnej sade snímok animácie, v ktorom oblak aj lúče
 * vyzerajú „pokojne".
 */
fun DrawScope.drawStaticWeather(condition: WeatherCondition, isDay: Boolean, set: IconSet = IconSet.CURRENT) =
    drawWeatherIcon(set, condition, isDay, t = STILL_FRAME_TIME)

private const val STILL_FRAME_TIME = 0.35f

/**
 * Animácia ikony na ploche: sada snímok, ktorú prehráva ViewFlipper v launcheri.
 * Launcher snímky strieda iba kým je jeho okno viditeľné – pri zhasnutom displeji,
 * zamknutí alebo otvorenej aplikácii sa ViewFlipper sám zastaví (žiadne budíky ani služba).
 */
object HomeAnimation {
    /** Dĺžka slučky – frekvencie v [drawWeather] sa na ňu zaokrúhlia, takže je bez švu. */
    const val LOOP_S = 6f
    const val FRAMES = 36

    /** Menej snímok už nevyzerá ako pohyb – vtedy radšej statická ikona. */
    const val MIN_FRAMES = 8

    /** Podiel pamäťového limitu bitmáp, ktorý smie zabrať animácia (zvyšok sklo, karty…). */
    const val BUDGET_SHARE = 0.5f

    /** Interval prepínania pri [frames] snímkach (slučka má vždy [LOOP_S]). */
    fun frameMs(frames: Int): Int = (LOOP_S * 1000 / frames).toInt()

    /** Koľko snímok sa zmestí do [budgetBytes] pri ikone [sizePx] (0 = bez animácie). */
    fun framesFor(sizePx: Float, budgetBytes: Long): Int {
        val side = sizePx * frameScale(sizePx)
        val perFrame = side * side * 4f
        if (perFrame <= 0f) return 0
        val fit = (budgetBytes * BUDGET_SHARE / perFrame).toInt()
        return if (fit < MIN_FRAMES) 0 else minOf(FRAMES, fit)
    }

    /** Strop rozmeru jednej snímky (launcher ju zväčší). 36 snímok ≈ 2,4 MB. */
    const val MAX_FRAME_PX = 128

    /** Interval blikania dvojbodky v hodinách. */
    const val BLINK_MS = 1000

    /**
     * Nečinný interval ViewFlipperov animácií (ikona počasia, GIF). ViewFlipper si zmenený
     * interval prečíta až pri ďalšom preklopení – s „nikdy" by sa pri prekreslení existujúceho
     * widgetu (launcher pohľady prepoužije) animácia nerozbehla. Takto začne najneskôr o 1 s;
     * bez detí je preklopenie prázdna operácia a beží iba pri viditeľnej ploche.
     */
    const val IDLE_MS = 1000

    /** „Nikdy" pre statický režim (ViewFlipper beží stále, prepnutie sa však nikdy nestane). */
    const val NEVER_MS = Int.MAX_VALUE

    /** Mierka snímky, aby jej väčší rozmer nepresiahol [MAX_FRAME_PX]. */
    fun frameScale(sizePx: Float): Float = if (sizePx <= MAX_FRAME_PX) 1f else MAX_FRAME_PX / sizePx
}

/** Snímok [frame] z [frames] slučky animovanej ikony. */
fun DrawScope.drawWeatherLoopFrame(condition: WeatherCondition, isDay: Boolean, frame: Int, frames: Int = HomeAnimation.FRAMES) =
    drawWeather(
        condition,
        isDay,
        t = STILL_FRAME_TIME + frame * HomeAnimation.LOOP_S / frames,
        loopPeriod = HomeAnimation.LOOP_S,
    )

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
