package sk.bucala.flipweather.ui.homewidget

import sk.bucala.flipweather.settings.DeviceMode
import sk.bucala.flipweather.settings.WidgetSettings
import sk.bucala.flipweather.ui.widget.WidgetLayout

/*
 * Čo widget zobrazí a ako to rozvrhne. Čistý Kotlin (bez Androidu) – rovnaké pravidlá
 * pre náhľad v aplikácii aj pre widget na ploche.
 */

/** Doplnky pod hodinami. Všetko vypnuté = iba hodiny. */
data class WidgetContent(
    /** Aktuálne počasie (ikona, teplota, stav, miesto). */
    val weather: Boolean,
    /** Predpoveď na 3 dni. */
    val forecast: Boolean,
    /** Pocitová teplota, vietor, vlhkosť. */
    val details: Boolean,
) {
    val clockOnly: Boolean get() = !weather && !forecast && !details

    companion object {
        val CLOCK_ONLY = WidgetContent(weather = false, forecast = false, details = false)

        /** Predvolený obsah podľa veľkosti: 4×2 počasie, 4×3 + predpoveď, 4×4 + detaily. */
        fun auto(layout: WidgetLayout) = WidgetContent(
            weather = true,
            forecast = layout != WidgetLayout.COMPACT,
            details = layout == WidgetLayout.MAX_AREA,
        )
    }
}

/** Obsah pre danú veľkosť podľa nastavení (Auto = podľa veľkosti, inak vždy zap./vyp.). */
fun WidgetSettings.contentFor(layout: WidgetLayout): WidgetContent {
    if (clockOnly) return WidgetContent.CLOCK_ONLY
    val auto = WidgetContent.auto(layout)
    return WidgetContent(
        weather = showWeather.resolve(auto.weather),
        forecast = showForecast.resolve(auto.forecast),
        details = showDetails.resolve(auto.details),
    )
}

/** Rozvrhnutie widgetu. */
enum class WidgetArrangement {
    /** Doplnky pod hodinami (telefón). */
    COLUMN,

    /** Hodiny vľavo, doplnky vpravo vedľa nich (tablet, široký widget). */
    ROW,
}

/** Najkratšia strana displeja, od ktorej sa zariadenie v režime Auto považuje za tablet. */
const val TABLET_MIN_SMALLEST_WIDTH_DP = 600

/** Od tohto pomeru šírka : výška sa na tablete doplnky presunú vedľa hodín. */
const val ROW_MIN_ASPECT = 1.4f

fun isTablet(mode: DeviceMode, smallestScreenWidthDp: Int): Boolean = when (mode) {
    DeviceMode.PHONE -> false
    DeviceMode.TABLET -> true
    DeviceMode.AUTO -> smallestScreenWidthDp >= TABLET_MIN_SMALLEST_WIDTH_DP
}

fun arrangementFor(tablet: Boolean, widthDp: Float, heightDp: Float, content: WidgetContent): WidgetArrangement =
    if (tablet && !content.clockOnly && heightDp > 0f && widthDp / heightDp >= ROW_MIN_ASPECT) {
        WidgetArrangement.ROW
    } else {
        WidgetArrangement.COLUMN
    }

/** Typická veľkosť widgetu v dp pre náhľad v aplikácii (šírka × výška). */
data class CellSizeDp(val width: Float, val height: Float)

fun previewCellDp(layout: WidgetLayout, tablet: Boolean): CellSizeDp = if (tablet) {
    // Tablet (na šírku): bunky sú väčšie a widget výrazne širší než vysoký.
    when (layout) {
        WidgetLayout.COMPACT -> CellSizeDp(560f, 220f)
        WidgetLayout.STANDARD -> CellSizeDp(560f, 340f)
        WidgetLayout.MAX_AREA -> CellSizeDp(560f, 450f)
    }
} else {
    when (layout) {
        WidgetLayout.COMPACT -> CellSizeDp(340f, 130f)
        WidgetLayout.STANDARD -> CellSizeDp(340f, 203f)
        WidgetLayout.MAX_AREA -> CellSizeDp(340f, 276f)
    }
}

/** Najmenšie písmo drobných textov v dp (na tablete sa číta z väčšej vzdialenosti). */
fun minTextDp(tablet: Boolean): Float = if (tablet) 12f else 11f
