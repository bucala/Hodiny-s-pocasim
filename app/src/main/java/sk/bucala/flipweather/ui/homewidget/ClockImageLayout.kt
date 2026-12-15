package sk.bucala.flipweather.ui.homewidget

import kotlin.math.max

/*
 * Rozmiestnenie času v obrázku hodín widgetu na ploche (jednoduchý dizajn).
 *
 * Launcher kreslí RemoteViews v obmedzenom kontexte, v ktorom TextView/TextClock nenačítajú
 * font pribalený v aplikácii (android:fontFamily="@font/…") – použijú systémový. Čas sa preto
 * kreslí do bitmapy priamo v aplikácii presne podľa [SimpleHomeSpec]; tu je iba geometria.
 * Čistý Kotlin bez Androidu → testovateľné na JVM.
 */

/** Šírky textov v px (už so zúžením písma). */
data class ClockTextWidths(
    val hours: Float,
    val separator: Float,
    val minutes: Float,
    /** AM/PM; 0 v 24-hodinovom formáte. */
    val amPm: Float = 0f,
    /** Širší z riadkov deň / dátum; 0 bez dátumu. */
    val date: Float = 0f,
)

/**
 * Súradnice v px v rámci bitmapy. Obsah (box číslic od vrcholu po účiarie) začína v bode
 * ([padStart], [padTop]); okraje okolo neho sú iba pre tieň a diakritiku a v layoute
 * sa „zrušia" zápornými okrajmi, takže obsah zaberá presne [contentWidth] × [contentHeight].
 */
data class ClockImageLayout(
    val width: Float,
    val height: Float,
    val padStart: Float,
    val padTop: Float,
    val padEnd: Float,
    val padBottom: Float,
    val contentWidth: Float,
    val contentHeight: Float,
    val hoursX: Float,
    val hoursBaseline: Float,
    /** Ľavý okraj dvojbodky; null bez dvojbodky (kreslí sa samostatne, aby mohla blikať). */
    val separatorX: Float?,
    val minutesX: Float,
    val minutesBaseline: Float,
    val amPmX: Float,
    val dateX: Float,
    val dayBaseline: Float,
    val dateBaseline: Float,
) {
    companion object {

        /** Rezerva pre tieň textu (polomer 10 px + posun 3 px ako v náhľade). */
        const val SHADOW_PAD = 14f

        /** Miesto nad riadkom dňa pre diakritiku verzálok (Š, Ľ, Č…) × veľkosť písma dátumu. */
        const val ACCENT_PAD = 0.3f

        fun of(
            spec: SimpleHomeSpec,
            capHeightEm: Float,
            widths: ClockTextWidths,
            showSeparator: Boolean,
            center: Boolean,
        ): ClockImageLayout {
            val timeH = spec.timeHeightPx
            val separator = widths.separator.takeIf { showSeparator && !spec.stacked }
            val firstRow = if (spec.stacked) widths.hours else widths.hours + (separator ?: 0f) + widths.minutes
            val amPm = widths.amPm
            val dateW = if (spec.dateVisible) spec.dateGapPx + widths.date else 0f
            val row1 = firstRow + amPm + dateW
            val row2 = if (spec.stacked) widths.minutes else 0f
            val contentW = max(row1, row2)
            val contentH = spec.clockHeightPx

            val padTop = max(SHADOW_PAD, if (spec.dateVisible) spec.dateLinePx * ACCENT_PAD else 0f)
            val x0 = SHADOW_PAD
            fun rowStart(rowWidth: Float) = x0 + if (center) (contentW - rowWidth) / 2f else 0f

            val start1 = rowStart(row1)
            val hoursBaseline = padTop + timeH
            val minutesX = if (spec.stacked) rowStart(row2) else start1 + widths.hours + (separator ?: 0f)
            val minutesBaseline = if (spec.stacked) hoursBaseline + spec.stackGapPx + timeH else hoursBaseline
            val amPmX = start1 + firstRow
            return ClockImageLayout(
                width = x0 + contentW + SHADOW_PAD,
                height = padTop + contentH + SHADOW_PAD,
                padStart = x0,
                padTop = padTop,
                padEnd = SHADOW_PAD,
                padBottom = SHADOW_PAD,
                contentWidth = contentW,
                contentHeight = contentH,
                hoursX = start1,
                hoursBaseline = hoursBaseline,
                separatorX = separator?.let { start1 + widths.hours },
                minutesX = minutesX,
                minutesBaseline = minutesBaseline,
                amPmX = amPmX,
                dateX = amPmX + amPm + spec.dateGapPx,
                // Dva riadky v presnej výške číslic času – ako na zamykacej obrazovke.
                dayBaseline = padTop + spec.dateLinePx * capHeightEm,
                dateBaseline = hoursBaseline,
            )
        }
    }
}

/** Jednoriadkový text (teplota) v bitmape: box od vrcholu číslic po účiarie + rezerva pre tieň. */
data class TextImageLayout(
    val width: Float,
    val height: Float,
    val pad: Float,
    val baseline: Float,
) {
    companion object {
        fun of(textWidth: Float, fontPx: Float, capHeightEm: Float, pad: Float = ClockImageLayout.SHADOW_PAD * 0.6f): TextImageLayout {
            val cap = fontPx * capHeightEm
            return TextImageLayout(width = textWidth + 2 * pad, height = cap + 2 * pad, pad = pad, baseline = pad + cap)
        }
    }
}
