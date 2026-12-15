package sk.bucala.flipweather.ui.homewidget

import sk.bucala.flipweather.settings.ClockAlignment
import sk.bucala.flipweather.ui.widget.WidgetLayout
import kotlin.math.max
import kotlin.math.min

/*
 * Geometria widgetu na domovskej obrazovke (RemoteViews).
 *
 * Na rozdiel od náhľadu v aplikácii, ktorý sa odvodzuje iba zo šírky, tu je výška pevne daná
 * počtom riadkov plochy – všetko sa preto napasuje do obdĺžnika [widthPx] × [heightPx].
 * Čistý Kotlin bez Androidu → testovateľné na JVM.
 */

/**
 * Metriky fontu v em (pri veľkosti písma 1), zmerané na zariadení cez Paint.
 * [ascent] a [descent] sú kladné vzdialenosti od účiarie (box riadku bez font paddingu).
 */
data class FontMetricsEm(
    /** Šírka „88" (číslice sú v týchto fontoch rovnako široké). */
    val pairWidth: Float,
    val separatorWidth: Float,
    /** Výška číslic nad účiarím. */
    val capHeight: Float,
    val ascent: Float,
    val descent: Float,
    /** Najširší názov dňa / dátum v stĺpci vedľa času (už verzálkami). */
    val dateColumnWidth: Float = pairWidth * 2.2f,
)

/** Výber rozloženia podľa výšky widgetu v dp (2 / 3 / 4 riadky plochy). */
fun widgetLayoutForHeight(heightDp: Float): WidgetLayout = when {
    heightDp < 165f -> WidgetLayout.COMPACT
    heightDp < 255f -> WidgetLayout.STANDARD
    else -> WidgetLayout.MAX_AREA
}

// ------------------------------------------------------------------------------- jednoduchý

/** Všetky rozmery jednoduchého dizajnu v px. */
data class SimpleHomeSpec(
    val layout: WidgetLayout,
    val fontPx: Float,
    val widthScale: Float,
    /** Výška riadku s časom (výška číslic, ak sa dá orezať, inak celý box písma). */
    val timeHeightPx: Float,
    /** Záporné okraje, ktoré orežú box písma na výšku číslic (API 31+), inak 0. */
    val cropTopPx: Float,
    val cropBottomPx: Float,
    val dateVisible: Boolean,
    val dateGapPx: Float,
    val dateLinePx: Float,
    val dateLineGapPx: Float,
    val gapAfterTimePx: Float,
    val iconPx: Float,
    val tempPx: Float,
    val labelPx: Float,
    val gapAfterWeatherPx: Float,
    val forecastIconPx: Float,
    val forecastTextPx: Float,
    val gapAfterForecastPx: Float,
    val detailsTextPx: Float,
    val totalHeightPx: Float,
)

object HomeWidgetSpecs {

    /** Jemné „vzdušné" okraje, aby sa tieň textu neorezal o hranu widgetu. */
    const val EDGE_FRACTION = 0.03f

    fun simple(
        widthPx: Float,
        heightPx: Float,
        layout: WidgetLayout,
        alignment: ClockAlignment,
        showSeparator: Boolean,
        widthScale: Float,
        metrics: FontMetricsEm,
        canCrop: Boolean,
        /** Najmenšie čitateľné písmo drobných textov (napr. 11 dp v px). */
        minTextPx: Float = 0f,
    ): SimpleHomeSpec {
        val withDate = alignment == ClockAlignment.START_WITH_DATE
        val timeWidthEm = (metrics.pairWidth * 2 + if (showSeparator) metrics.separatorWidth else 0f) * widthScale
        val targetWidth = widthPx * when (alignment) {
            ClockAlignment.START_WITH_DATE -> 0.6f
            ClockAlignment.CENTER -> 0.8f
            ClockAlignment.START -> 0.72f
        }
        // Rovnaké pravidlá ako náhľad v aplikácii: cieľová šírka, max. výška podľa rozloženia.
        val maxCap = widthPx * when (layout) {
            WidgetLayout.COMPACT -> 0.4f
            WidgetLayout.STANDARD -> 0.5f
            WidgetLayout.MAX_AREA -> 0.62f
        }
        val baseFont = min(targetWidth / timeWidthEm, maxCap / metrics.capHeight)

        fun build(font: Float): SimpleHomeSpec {
            val cap = font * metrics.capHeight
            val timeH = if (canCrop) cap else font * (metrics.ascent + metrics.descent)
            val fullWidthScale = font / baseFont
            val dateLine = min(
                font * 0.42f,
                // Stĺpec s dňom a dátumom sa musí zmestiť vedľa času.
                (widthPx * (1f - 2 * EDGE_FRACTION) - font * timeWidthEm - widthPx * 0.04f) /
                    (metrics.dateColumnWidth * widthScale).coerceAtLeast(0.01f),
            ).coerceAtLeast(0f)
            val dateLineBox = if (canCrop) dateLine * metrics.capHeight else dateLine * (metrics.ascent + metrics.descent)
            val icon = cap * if (layout == WidgetLayout.COMPACT) 0.42f else 0.45f
            val label = max(max(icon * 0.24f, widthPx * 0.03f * fullWidthScale), minTextPx)
            val tempBox = if (canCrop) font * 0.3f * metrics.capHeight else font * 0.3f * (metrics.ascent + metrics.descent)
            // Riadok počasia: ikona vedľa stĺpca teplota + popis (4 dp ≈ 0.35 popisu).
            val weatherRow = max(icon, tempBox + label * 1.55f)
            val showForecast = layout != WidgetLayout.COMPACT
            val forecastText = max(widthPx * 0.036f * fullWidthScale, minTextPx * 0.95f)
            val forecastIcon = max(widthPx * (if (layout == WidgetLayout.MAX_AREA) 0.09f else 0.08f) * fullWidthScale, forecastText * 2.3f)
            val forecastH = max(forecastIcon, forecastText * 2.5f)
            val details = max(widthPx * 0.032f * fullWidthScale, minTextPx * 0.95f)
            val gapTime = cap * 0.16f
            val gapWeather = if (showForecast) cap * 0.18f else 0f
            val gapForecast = if (layout == WidgetLayout.MAX_AREA) cap * 0.12f else 0f
            val total = timeH + gapTime + weatherRow +
                (if (showForecast) gapWeather + forecastH else 0f) +
                (if (layout == WidgetLayout.MAX_AREA) gapForecast + details * 1.3f else 0f)
            return SimpleHomeSpec(
                layout = layout,
                fontPx = font,
                widthScale = widthScale,
                timeHeightPx = timeH,
                cropTopPx = if (canCrop) -(metrics.ascent - metrics.capHeight) * font else 0f,
                cropBottomPx = if (canCrop) -metrics.descent * font else 0f,
                dateVisible = withDate && dateLine > font * 0.12f,
                dateGapPx = widthPx * 0.04f,
                dateLinePx = dateLine,
                // Dva riadky + medzera = presne výška času (ako na zamykacej obrazovke).
                dateLineGapPx = (timeH - 2 * dateLineBox).coerceAtLeast(0f),
                gapAfterTimePx = gapTime,
                iconPx = icon,
                tempPx = font * 0.3f,
                labelPx = label,
                gapAfterWeatherPx = gapWeather,
                forecastIconPx = forecastIcon,
                forecastTextPx = forecastText,
                gapAfterForecastPx = gapForecast,
                detailsTextPx = details,
                totalHeightPx = total,
            )
        }

        val available = heightPx * (1f - 2 * EDGE_FRACTION)
        // Výška rastie s veľkosťou písma (okrem minimálnych veľkostí textu) → pár krokov stačí.
        var font = baseFont
        var spec = build(font)
        repeat(6) {
            if (spec.totalHeightPx <= available) return spec
            font *= (available / spec.totalHeightPx) * 0.995f
            spec = build(font)
        }
        return spec
    }

    // ------------------------------------------------------------------------------ preklápací

    fun flip(widthPx: Float, heightPx: Float, layout: WidgetLayout, digitMetrics: FontMetricsEm): FlipHomeSpec {
        val heightUnits = when (layout) {
            WidgetLayout.COMPACT -> FLIP_GLASS_UNITS
            WidgetLayout.STANDARD -> FLIP_GLASS_UNITS + FLIP_DOCK_GAP + FLIP_DOCK_STANDARD
            WidgetLayout.MAX_AREA -> FLIP_GLASS_UNITS + FLIP_DETAILS + FLIP_DOCK_GAP + FLIP_DOCK_MAX
        }
        val cardH = min(heightPx / heightUnits, widthPx / FLIP_WIDTH_UNITS)
        return FlipHomeSpec.of(widthPx, cardH, layout, digitMetrics)
    }

    // Výšky v jednotkách výšky karty.
    private const val FLIP_PAD = 0.12f
    internal const val FLIP_INFO = 0.67f
    internal const val FLIP_GLASS_UNITS = FLIP_PAD * 1.5f + 1f + 0.05f + FLIP_INFO
    internal const val FLIP_DETAILS = 0.24f
    internal const val FLIP_DOCK_GAP = 0.07f
    internal const val FLIP_DOCK_STANDARD = 0.52f
    internal const val FLIP_DOCK_MAX = 0.62f

    /** Dve karty s pántmi + medzera + okraje, v jednotkách výšky karty. */
    internal const val FLIP_WIDTH_UNITS = 2 * FLIP_CARD_TOTAL_ASPECT + 0.2f + 2 * FLIP_PAD
}

/** Pomer šírka : výška karty vrátane pántov (ako [sk.bucala.flipweather.ui.flipclock.FLIP_CARD_ASPECT]). */
const val FLIP_CARD_TOTAL_ASPECT = 1.12f

/** Časť šírky obrázka karty, o ktorú pánty vytŕčajú mimo kartu (na každej strane). */
const val FLIP_HINGE_OVERHANG = 0.03f

/** Všetky rozmery preklápacieho dizajnu v px. Súradnice sú relatívne k ľavému hornému rohu widgetu. */
data class FlipHomeSpec(
    val layout: WidgetLayout,
    val widthPx: Float,
    val cardH: Float,
    /** Šírka obrázka karty vrátane pántov. */
    val cardW: Float,
    val pad: Float,
    val cardGap: Float,
    val cardsLeft: Float,
    val glassH: Float,
    val glassCorner: Float,
    val digitFontPx: Float,
    /** Horný padding TextClocku v karte – stred číslic padne na štrbinu. */
    val digitPaddingTop: Float,
    val heroSize: Float,
    val heroTop: Float,
    val infoTop: Float,
    val sideColumnW: Float,
    val cityPx: Float,
    val conditionPx: Float,
    val datePx: Float,
    val tempPx: Float,
    val detailsTop: Float,
    val detailsPx: Float,
    val dockTop: Float,
    val dockH: Float,
    val dockIconPx: Float,
    val dockTextPx: Float,
    val totalHeightPx: Float,
) {
    companion object {
        fun of(widthPx: Float, cardH: Float, layout: WidgetLayout, m: FontMetricsEm): FlipHomeSpec {
            val pad = cardH * 0.12f
            val cardW = cardH * FLIP_CARD_TOTAL_ASPECT
            val gap = cardH * 0.2f
            val cardsLeft = (widthPx - (2 * cardW + gap)) / 2f
            // Číslice: výška ≈ 60 % karty, šírka „88" ≤ 80 % plochy karty bez pántov.
            val faceW = cardW * (1f - 2 * FLIP_HINGE_OVERHANG)
            var font = min(cardH * 0.6f / m.capHeight, faceW * 0.8f / m.pairWidth)
            // Účiaria tak, aby stred číslic sedel na štrbine; padding nesmie byť záporný.
            var padTop = cardH / 2f + m.capHeight * font / 2f - m.ascent * font
            if (padTop < 0f) {
                font = cardH / 2f / (m.ascent - m.capHeight / 2f)
                padTop = 0f
            }
            val isMax = layout == WidgetLayout.MAX_AREA
            val infoTop = pad + cardH * 1.05f
            val details = if (isMax) cardH * HomeWidgetSpecs.FLIP_DETAILS else 0f
            val glassH = pad * 1.5f + cardH * (1.05f + HomeWidgetSpecs.FLIP_INFO) + details
            val dockH = when (layout) {
                WidgetLayout.COMPACT -> 0f
                WidgetLayout.STANDARD -> cardH * HomeWidgetSpecs.FLIP_DOCK_STANDARD
                WidgetLayout.MAX_AREA -> cardH * HomeWidgetSpecs.FLIP_DOCK_MAX
            }
            val dockTop = if (dockH > 0f) glassH + cardH * HomeWidgetSpecs.FLIP_DOCK_GAP else glassH
            return FlipHomeSpec(
                layout = layout,
                widthPx = widthPx,
                cardH = cardH,
                cardW = cardW,
                pad = pad,
                cardGap = gap,
                cardsLeft = cardsLeft,
                glassH = glassH,
                glassCorner = min(widthPx * 0.06f, cardH * 0.3f),
                digitFontPx = font,
                digitPaddingTop = padTop,
                // Najväčšia ikona, ktorá sa ešte zmestí na sklenenú dosku (inak by posunula dock).
                heroSize = cardH * if (isMax) 1.42f else 1.22f,
                // Hero ikona začína v ~polovici kariet → prekrýva ich spodnú tretinu.
                heroTop = pad + cardH * 0.52f,
                infoTop = infoTop,
                sideColumnW = (widthPx - 2 * pad) * 0.36f,
                cityPx = cardH * 0.14f,
                conditionPx = cardH * 0.19f,
                datePx = cardH * 0.12f,
                tempPx = cardH * 0.3f,
                detailsTop = glassH - pad * 0.5f - details,
                detailsPx = cardH * 0.11f,
                dockTop = dockTop,
                dockH = dockH,
                // Stĺpce docku sú vodorovné (ikona | deň + teplota) → väčšie, čitateľné písmo.
                dockIconPx = dockH * 0.7f,
                dockTextPx = dockH * 0.23f,
                totalHeightPx = dockTop + dockH,
            )
        }
    }
}
