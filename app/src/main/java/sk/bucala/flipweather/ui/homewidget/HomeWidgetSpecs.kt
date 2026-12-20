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

/**
 * Výber rozloženia podľa výšky widgetu v dp (2 / 3 / 4 riadky plochy).
 * Tablet má väčšie bunky, preto vyššie prahy.
 */
fun widgetLayoutForHeight(heightDp: Float, tablet: Boolean = false): WidgetLayout {
    val (standard, max) = if (tablet) 280f to 400f else 165f to 255f
    return when {
        heightDp < standard -> WidgetLayout.COMPACT
        heightDp < max -> WidgetLayout.STANDARD
        else -> WidgetLayout.MAX_AREA
    }
}

// ------------------------------------------------------------------------------- jednoduchý

/** Všetky rozmery jednoduchého dizajnu v px. */
data class SimpleHomeSpec(
    val layout: WidgetLayout,
    val arrangement: WidgetArrangement,
    val content: WidgetContent,
    val fontPx: Float,
    val widthScale: Float,
    /** Výška jedného riadku číslic (výška číslic, ak sa dá orezať, inak celý box písma). */
    val timeHeightPx: Float,
    /** Hodiny nad minútami. */
    val stacked: Boolean,
    /** Medzera medzi hodinami a minútami pod sebou. */
    val stackGapPx: Float,
    /** Výška celého bloku hodín (pri [stacked] dva riadky + medzera). */
    val clockHeightPx: Float,
    /** Záporné okraje, ktoré orežú box písma na výšku číslic (API 31+), inak 0. */
    val cropTopPx: Float,
    val cropBottomPx: Float,
    val dateVisible: Boolean,
    val dateGapPx: Float,
    val dateLinePx: Float,
    val dateLineGapPx: Float,
    /** [WidgetArrangement.ROW]: šírka stĺpca s hodinami, medzera a šírka stĺpca s doplnkami. */
    val clockColumnPx: Float,
    val columnGapPx: Float,
    val extrasColumnPx: Float,
    /** Medzera nad riadkom aktuálneho počasia. */
    val weatherTopPx: Float,
    val iconPx: Float,
    val tempPx: Float,
    val labelPx: Float,
    /** Popis počasia: 1 riadok „Stav · Miesto", 2 riadky stav / miesto (úzky stĺpec vedľa hodín). */
    val labelLines: Int,
    /** Medzera nad predpoveďou. */
    val forecastTopPx: Float,
    val forecastIconPx: Float,
    val forecastTextPx: Float,
    /** Ikona predpovede nad textom (úzky stĺpec vedľa hodín), inak vedľa neho. */
    val forecastStacked: Boolean,
    /** Medzera nad detailmi. */
    val detailsTopPx: Float,
    val detailsTextPx: Float,
    /** Výška doplnkov vrátane medzier. */
    val extrasHeightPx: Float,
    val totalHeightPx: Float,
) {
    val weatherVisible get() = content.weather
    val forecastVisible get() = content.forecast
    val detailsVisible get() = content.details
}

object HomeWidgetSpecs {

    /** Jemné „vzdušné" okraje, aby sa tieň textu neorezal o hranu widgetu. */
    const val EDGE_FRACTION = 0.03f

    /** Medzera medzi hodinami a minútami pod sebou (× výška číslic). */
    const val STACK_GAP = 0.14f

    /** Tablet, doplnky pod hodinami: počasie väčšie (číta sa z diaľky); hodiny sa podľa potreby zmenšia. */
    const val TABLET_EXTRAS_BOOST = 1.3f

    /** Doplnky vedľa hodín: najviac toľkokrát väčšie, než by vychádzali z hodín. */
    const val ROW_EXTRAS_MAX_BOOST = 2.4f

    /** Doplnky pod hodinami vo vysokom widgete (5–6 riadkov): najviac toľkokrát väčšie. */
    const val COLUMN_EXTRAS_MAX_BOOST = 1.6f

    /** Odhad dĺžky popisu „Polojasno · Bratislava" v znakoch (dlhší sa skráti trojbodkou). */
    const val LABEL_CHARS = 20f

    /** To isté v dvoch riadkoch (dlhší z „Polojasno" / „Bratislava"). */
    const val LABEL_CHARS_TWO_LINES = 12f

    /** „Vlhkosť 78 %" / „Vietor 14 km/h" – najdlhší z troch detailov (znaky). */
    private const val DETAILS_CHARS = 14f

    /** Priemerná šírka znaku sans-serif-medium × veľkosť písma. */
    private const val CHAR_EM = 0.56f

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
        content: WidgetContent = WidgetContent.auto(layout),
        arrangement: WidgetArrangement = WidgetArrangement.COLUMN,
        /** Veľkosť hodín voči najväčšej možnej (0.4–1). Doplnky ostávajú rovnako veľké. */
        clockSize: Float = 1f,
        /** Tablet: väčšie počasie a predpoveď. */
        tablet: Boolean = false,
    ): SimpleHomeSpec {
        val stacked = alignment == ClockAlignment.STACKED
        val withDate = alignment == ClockAlignment.START_WITH_DATE
        val row = arrangement == WidgetArrangement.ROW && !content.clockOnly
        val inner = widthPx * (1f - 2 * EDGE_FRACTION)
        val available = heightPx * (1f - 2 * EDGE_FRACTION)
        val columnGap = if (row) inner * 0.05f else 0f
        val clockArea = if (row) inner * 0.55f else inner
        val extrasW = if (row) inner - clockArea - columnGap else inner
        // V stĺpci vedľa hodín sa doplnky správajú ako v telefóne so šírkou o tretinu väčšou.
        val widthRef = if (row) extrasW / 0.75f else widthPx

        val separator = showSeparator && !stacked
        val timeWidthEm = (metrics.pairWidth * (if (stacked) 1 else 2) + if (separator) metrics.separatorWidth else 0f) * widthScale
        val rowBoxEm = if (canCrop) metrics.capHeight else metrics.ascent + metrics.descent
        val clockHeightEm = if (stacked) 2 * rowBoxEm + STACK_GAP * metrics.capHeight else rowBoxEm

        // Najväčšie hodiny: cieľová šírka a výška. S doplnkami pod hodinami ostáva výška ako v náhľade
        // (podľa veľkosti), inak (iba hodiny / tablet) môžu hodiny vyplniť celú výšku.
        val extrasBelow = !row && !content.clockOnly
        val targetWidth = if (extrasBelow) {
            widthPx * when (alignment) {
                ClockAlignment.START_WITH_DATE -> 0.6f
                ClockAlignment.CENTER -> 0.8f
                ClockAlignment.START -> 0.72f
                ClockAlignment.STACKED -> 0.42f
            }
        } else {
            clockArea * if (withDate) 0.66f else 1f
        }
        val maxFontByHeight = if (extrasBelow) {
            val maxCap = widthPx * when (layout) {
                WidgetLayout.COMPACT -> 0.4f
                WidgetLayout.STANDARD -> 0.5f
                WidgetLayout.MAX_AREA -> 0.62f
            }
            if (stacked) maxCap * 1.5f / clockHeightEm else maxCap / metrics.capHeight
        } else {
            available / clockHeightEm
        }
        val refFont = min(targetWidth / timeWidthEm, maxFontByHeight)
        val size = clockSize.coerceIn(0.1f, 1f)
        val labelLines = if (row) 2 else 1

        fun build(k: Float, boost: Float): SimpleHomeSpec {
            val font = refFont * size * k
            val cap = font * metrics.capHeight
            val timeH = font * rowBoxEm
            val stackGap = if (stacked) cap * STACK_GAP else 0f
            val clockH = font * clockHeightEm
            val dateGap = (if (row) clockArea else widthPx) * 0.04f
            val dateLine = if (!withDate) 0f else min(
                font * 0.42f,
                // Stĺpec s dňom a dátumom sa musí zmestiť vedľa času.
                (clockArea - font * timeWidthEm - dateGap) / (metrics.dateColumnWidth * widthScale).coerceAtLeast(0.01f),
            ).coerceAtLeast(0f)
            val dateLineBox = dateLine * rowBoxEm

            // Doplnky: veľkosť odvodená od hodín pri plnej veľkosti → zmenšenie hodín ich nezmenší.
            // [boost] zväčší všetky doplnky naraz (tablet), medzery sa odvodzujú z [extrasCap].
            val extrasCap = min(refFont * metrics.capHeight, widthRef * if (row) 0.38f else 0.5f) * k * boost
            val extrasFont = extrasCap / metrics.capHeight
            val w = widthRef * k
            val icon = extrasCap * if (layout == WidgetLayout.COMPACT) 0.42f else 0.45f
            val label = max(max(icon * 0.24f, w * 0.03f * boost), minTextPx)
            val tempBox = extrasFont * 0.3f * rowBoxEm
            // Riadok počasia: ikona vedľa stĺpca teplota + popis (4 dp ≈ 0.35 popisu).
            val weatherRow = max(icon, tempBox + label * 1.55f + (labelLines - 1) * label * 1.2f)
            val forecastText = max(w * 0.036f * boost, minTextPx * 0.95f)
            val forecastIcon = max(w * (if (layout == WidgetLayout.MAX_AREA) 0.09f else 0.08f) * boost, forecastText * 2.3f)
            val forecastH = if (row) forecastIcon * 1.1f + forecastText * 2.5f else max(forecastIcon, forecastText * 2.5f)
            val details = max(w * 0.032f * boost, minTextPx * 0.95f)

            // Medzery: nad prvým doplnkom pod hodinami 0.16, medzi doplnkami 0.18 / 0.12 výšky číslic.
            val firstGap = if (row) 0f else extrasCap * 0.16f
            var extrasH = 0f
            var any = false
            fun gap(between: Float) = (if (any) extrasCap * between else firstGap).also { any = true }
            val weatherTop = if (content.weather) gap(0f).also { extrasH += it + weatherRow } else 0f
            val forecastTop = if (content.forecast) gap(0.18f).also { extrasH += it + forecastH } else 0f
            val detailsTop = if (content.details) gap(if (content.forecast) 0.12f else 0.16f).also { extrasH += it + details * 1.3f } else 0f

            val total = if (row) max(clockH, extrasH) else clockH + extrasH
            return SimpleHomeSpec(
                layout = layout,
                arrangement = if (row) WidgetArrangement.ROW else WidgetArrangement.COLUMN,
                content = content,
                fontPx = font,
                widthScale = widthScale,
                timeHeightPx = timeH,
                stacked = stacked,
                stackGapPx = stackGap,
                clockHeightPx = clockH,
                cropTopPx = if (canCrop) -(metrics.ascent - metrics.capHeight) * font else 0f,
                cropBottomPx = if (canCrop) -metrics.descent * font else 0f,
                dateVisible = withDate && dateLine > font * 0.12f,
                dateGapPx = dateGap,
                dateLinePx = dateLine,
                // Dva riadky + medzera = presne výška času (ako na zamykacej obrazovke).
                dateLineGapPx = (timeH - 2 * dateLineBox).coerceAtLeast(0f),
                clockColumnPx = if (row) clockArea else 0f,
                columnGapPx = columnGap,
                extrasColumnPx = if (row) extrasW else 0f,
                weatherTopPx = weatherTop,
                iconPx = icon,
                tempPx = extrasFont * 0.3f,
                labelPx = label,
                labelLines = labelLines,
                forecastTopPx = forecastTop,
                forecastIconPx = forecastIcon,
                forecastTextPx = forecastText,
                forecastStacked = row,
                detailsTopPx = detailsTop,
                detailsTextPx = details,
                extrasHeightPx = extrasH,
                totalHeightPx = total,
            )
        }

        val boost = when {
            // Vedľa hodín je voľná celá výška stĺpca: doplnky sa zväčšia, kým sa zmestia na výšku aj na šírku.
            row -> {
                val base = build(1f, 1f)
                val byHeight = available * 0.9f / base.extrasHeightPx.coerceAtLeast(1f)
                val weatherW = base.iconPx * 1.12f + max(base.tempPx * 0.5f * 4, base.labelPx * CHAR_EM * LABEL_CHARS_TWO_LINES)
                // Stĺpec predpovede: ikona nad „-3° / 1°" (4×4) alebo „-12°C".
                val forecastChars = if (layout == WidgetLayout.MAX_AREA) 8 else 5
                val forecastW = max(base.forecastIconPx, base.forecastTextPx * 1.1f * CHAR_EM * forecastChars)
                val byWidth = min(
                    if (content.weather) extrasW / weatherW else Float.MAX_VALUE,
                    min(
                        if (content.forecast) extrasW / 3f / forecastW else Float.MAX_VALUE,
                        if (content.details) extrasW / 3f / (base.detailsTextPx * CHAR_EM * DETAILS_CHARS) else Float.MAX_VALUE,
                    ),
                )
                min(byHeight, byWidth).coerceIn(1f, ROW_EXTRAS_MAX_BOOST)
            }
            content.clockOnly -> 1f
            // Pod hodinami: tablet väčšie počasie; vo vysokom widgete (o riadky navyše) sa doplnky
            // zväčšia do voľnej výšky. Voľné miesto sa ráta s hodinami v plnej veľkosti – zmenšenie
            // hodín doplnky nezväčší.
            else -> {
                val start = if (tablet) TABLET_EXTRAS_BOOST else 1f
                val base = build(1f, start)
                val clockFull = base.clockHeightPx / size
                val free = available * 0.92f - clockFull
                if (base.totalHeightPx >= available || base.extrasHeightPx <= 0f || free <= base.extrasHeightPx) {
                    start
                } else {
                    val inner = widthPx * (1f - 2 * EDGE_FRACTION)
                    val forecastChars = if (layout == WidgetLayout.MAX_AREA) 8 else 5
                    val weatherW = base.iconPx * 1.12f + max(base.tempPx * 0.5f * 4, base.labelPx * CHAR_EM * LABEL_CHARS)
                    val forecastW = base.forecastIconPx * 1.1f + base.forecastTextPx * 1.1f * CHAR_EM * forecastChars
                    val detailsW = base.detailsTextPx * CHAR_EM * DETAILS_CHARS
                    val byWidth = min(
                        if (content.weather) inner / weatherW else Float.MAX_VALUE,
                        min(
                            if (content.forecast) inner / 3f / forecastW else Float.MAX_VALUE,
                            if (content.details) inner / 3f / detailsW else Float.MAX_VALUE,
                        ),
                    )
                    val byHeight = free / base.extrasHeightPx
                    (start * min(byHeight, byWidth)).coerceIn(start, start * COLUMN_EXTRAS_MAX_BOOST)
                }
            }
        }

        // Výška rastie so zmenšovacím faktorom (okrem minimálnych veľkostí textu) → pár krokov stačí.
        var k = 1f
        var spec = build(k, boost)
        repeat(8) {
            if (spec.totalHeightPx <= available) return spec
            k *= (available / spec.totalHeightPx) * 0.995f
            spec = build(k, boost)
        }
        return spec
    }

    // ------------------------------------------------------------------------------ preklápací

    fun flip(
        widthPx: Float,
        heightPx: Float,
        layout: WidgetLayout,
        digitMetrics: FontMetricsEm,
        content: WidgetContent = WidgetContent.auto(layout),
        arrangement: WidgetArrangement = WidgetArrangement.COLUMN,
        clockSize: Float = 1f,
    ): FlipHomeSpec {
        val row = arrangement == WidgetArrangement.ROW && content.forecast
        val glassUnits = glassUnits(content)
        val dockUnits = if (layout == WidgetLayout.MAX_AREA) FLIP_DOCK_MAX else FLIP_DOCK_STANDARD
        val heightUnits = if (content.forecast && !row) glassUnits + FLIP_DOCK_GAP + dockUnits else glassUnits
        val widthUnits = if (row) FLIP_WIDTH_UNITS + FLIP_SIDE_GAP + FLIP_SIDE_DOCK else FLIP_WIDTH_UNITS
        val cardH = min(heightPx / heightUnits, widthPx / widthUnits) * clockSize.coerceIn(0.1f, 1f)
        return FlipHomeSpec.of(widthPx, cardH, layout, digitMetrics, content, if (row) WidgetArrangement.ROW else WidgetArrangement.COLUMN)
    }

    /** Výška sklenenej dosky v jednotkách výšky karty. */
    internal fun glassUnits(content: WidgetContent): Float {
        val details = if (content.details) FLIP_DETAILS else 0f
        return if (content.weather) {
            FLIP_PAD * 1.5f + 1.05f + FLIP_INFO + details
        } else {
            FLIP_PAD * 2f + 1f + (if (content.details) 0.05f else 0f) + details
        }
    }

    // Výšky v jednotkách výšky karty.
    internal const val FLIP_PAD = 0.12f
    internal const val FLIP_INFO = 0.67f
    internal const val FLIP_DETAILS = 0.24f
    internal const val FLIP_DOCK_GAP = 0.07f
    internal const val FLIP_DOCK_STANDARD = 0.52f
    internal const val FLIP_DOCK_MAX = 0.62f

    /** Tablet: dock s predpoveďou vpravo od sklenenej dosky. */
    internal const val FLIP_SIDE_GAP = 0.12f
    internal const val FLIP_SIDE_DOCK = 2.1f

    /** Dve karty s pántmi + medzera + okraje, v jednotkách výšky karty. */
    internal const val FLIP_WIDTH_UNITS = 2 * FLIP_CARD_TOTAL_ASPECT + 0.2f + 2 * FLIP_PAD
}

/** Pomer šírka : výška karty vrátane pántov (ako [sk.bucala.flipweather.ui.flipclock.FLIP_CARD_ASPECT]). */
const val FLIP_CARD_TOTAL_ASPECT = 1.12f

/** Časť šírky obrázka karty, o ktorú pánty vytŕčajú mimo kartu (na každej strane). */
const val FLIP_HINGE_OVERHANG = 0.03f

/**
 * Všetky rozmery preklápacieho dizajnu v px. Súradnice sú relatívne k ľavému hornému rohu
 * bloku widgetu (blok sa vo widgete centruje zvisle); súradnice vnútri dosky sú relatívne k doske.
 */
data class FlipHomeSpec(
    val layout: WidgetLayout,
    val arrangement: WidgetArrangement,
    val content: WidgetContent,
    val widthPx: Float,
    val cardH: Float,
    /** Šírka obrázka karty vrátane pántov. */
    val cardW: Float,
    val pad: Float,
    val cardGap: Float,
    /** Ľavý okraj sklenenej dosky a jej šírka. */
    val glassLeft: Float,
    val glassW: Float,
    /** Ľavý okraj kariet vnútri dosky. */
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
    /** Dock: pod doskou (telefón) alebo vpravo od nej (tablet, [dockRows] riadky). */
    val dockLeft: Float,
    val dockTop: Float,
    val dockW: Float,
    val dockH: Float,
    val dockIconPx: Float,
    val dockTextPx: Float,
    val totalHeightPx: Float,
) {
    val heroVisible get() = content.weather
    val detailsVisible get() = content.details
    val dockVisible get() = content.forecast && dockH > 0f
    val dockRows get() = arrangement == WidgetArrangement.ROW

    companion object {
        fun of(
            widthPx: Float,
            cardH: Float,
            layout: WidgetLayout,
            m: FontMetricsEm,
            content: WidgetContent = WidgetContent.auto(layout),
            arrangement: WidgetArrangement = WidgetArrangement.COLUMN,
        ): FlipHomeSpec {
            val row = arrangement == WidgetArrangement.ROW
            val pad = cardH * HomeWidgetSpecs.FLIP_PAD
            val cardW = cardH * FLIP_CARD_TOTAL_ASPECT
            val gap = cardH * 0.2f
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
            val glassW = if (row) cardH * HomeWidgetSpecs.FLIP_WIDTH_UNITS else widthPx
            val sideGap = cardH * HomeWidgetSpecs.FLIP_SIDE_GAP
            val sideDockW = cardH * HomeWidgetSpecs.FLIP_SIDE_DOCK
            val glassLeft = if (row) ((widthPx - glassW - sideGap - sideDockW) / 2f).coerceAtLeast(0f) else 0f
            val glassH = cardH * HomeWidgetSpecs.glassUnits(content)
            val details = if (content.details) cardH * HomeWidgetSpecs.FLIP_DETAILS else 0f
            val bottomPad = if (content.weather) pad * 0.5f else pad

            val dockH: Float
            val dockTop: Float
            val dockIcon: Float
            val dockText: Float
            if (!content.forecast) {
                dockH = 0f; dockTop = glassH; dockIcon = 0f; dockText = 0f
            } else if (row) {
                dockH = glassH
                dockTop = 0f
                // Tri riadky (ikona | deň + teplota) pod sebou.
                val rowH = (glassH - 2 * pad) / 3f
                dockIcon = min(rowH * 0.8f, sideDockW * 0.32f)
                dockText = min(rowH * 0.3f, sideDockW * 0.12f)
            } else {
                dockH = cardH * if (isMax) HomeWidgetSpecs.FLIP_DOCK_MAX else HomeWidgetSpecs.FLIP_DOCK_STANDARD
                dockTop = glassH + cardH * HomeWidgetSpecs.FLIP_DOCK_GAP
                // Stĺpce docku sú vodorovné (ikona | deň + teplota) → väčšie, čitateľné písmo.
                dockIcon = dockH * 0.7f
                // „-3° / 1°" (≈ 4.4 em) sa musí zmestiť do tretiny docku vedľa ikony.
                dockText = min(dockH * 0.23f, (widthPx / 3f - dockIcon * 1.15f) / (if (isMax) 4.9f else 3.2f) / 1.15f)
            }
            return FlipHomeSpec(
                layout = layout,
                arrangement = arrangement,
                content = content,
                widthPx = widthPx,
                cardH = cardH,
                cardW = cardW,
                pad = pad,
                cardGap = gap,
                glassLeft = glassLeft,
                glassW = glassW,
                cardsLeft = (glassW - (2 * cardW + gap)) / 2f,
                glassH = glassH,
                glassCorner = min(glassW * 0.06f, cardH * 0.3f),
                digitFontPx = font,
                digitPaddingTop = padTop,
                // Najväčšia ikona, ktorá sa ešte zmestí na sklenenú dosku (inak by posunula dock).
                heroSize = cardH * if (isMax && !row) 1.42f else 1.22f,
                // Hero ikona začína v ~polovici kariet → prekrýva ich spodnú tretinu.
                heroTop = pad + cardH * 0.52f,
                infoTop = pad + cardH * 1.05f,
                sideColumnW = (glassW - 2 * pad) * 0.36f,
                cityPx = cardH * 0.14f,
                conditionPx = cardH * 0.19f,
                datePx = cardH * 0.12f,
                tempPx = cardH * 0.3f,
                detailsTop = glassH - bottomPad - details,
                detailsPx = cardH * 0.11f,
                dockLeft = if (row) glassLeft + glassW + sideGap else 0f,
                dockTop = dockTop,
                dockW = if (row) sideDockW else widthPx,
                dockH = dockH,
                dockIconPx = dockIcon,
                dockTextPx = dockText,
                totalHeightPx = if (row || dockH == 0f) glassH else dockTop + dockH,
            )
        }
    }
}
