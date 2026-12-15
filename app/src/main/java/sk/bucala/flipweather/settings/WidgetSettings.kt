package sk.bucala.flipweather.settings

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import sk.bucala.flipweather.ui.theme.WidgetThemeMode
import sk.bucala.flipweather.ui.widget.WidgetLayout

/** Vizuálny štýl widgetu. */
enum class WidgetStyle {
    /** Preklápacie karty na sklenenej doske. */
    FLIP,

    /** Bez skla a kariet: veľký čas vo fonte zamykacej obrazovky, počasie priamo na tapete. */
    SIMPLE,
}

/**
 * Font času v jednoduchom dizajne.
 * [defaultWidth] = odporúčané horizontálne zúženie (1.0 = pôvodná šírka).
 */
enum class ClockFont(val defaultWidth: Float) {
    /** Anton zúžený – najbližšia voľná náhrada úzkeho tučného fontu zamykacej obrazovky. */
    LOCKSCREEN(0.58f),
    ANTON(1f),
    BEBAS_NEUE(1f),
    LEAGUE_GOTHIC(1f),
    BIG_SHOULDERS(1f),
    SYSTEM_CONDENSED(1f),

    /** Vlastný súbor .ttf/.otf vybraný používateľom. */
    CUSTOM(1f),
}

/** Rozloženie času v jednoduchom dizajne. */
enum class ClockAlignment {
    /** Iba čas na stred. */
    CENTER,

    /** Iba čas vľavo. */
    START,

    /** Čas vľavo, vpravo menším písmom deň a dátum. */
    START_WITH_DATE,
}

@Serializable
data class WidgetSettings(
    val style: WidgetStyle = WidgetStyle.SIMPLE,
    val layout: WidgetLayout = WidgetLayout.STANDARD,
    val theme: WidgetThemeMode = WidgetThemeMode.GLASS,
    val use24h: Boolean = true,
    val clockFont: ClockFont = ClockFont.LOCKSCREEN,
    /** Horizontálne zúženie písma času (0.45–1.0). */
    val fontWidth: Float = ClockFont.LOCKSCREEN.defaultWidth,
    val customFontPath: String? = null,
    /** ARGB farba hodín. */
    val hourColor: Long = WHITE,
    /** ARGB farba minút. */
    val minuteColor: Long = PEACH,
    val showSeparator: Boolean = false,
    val alignment: ClockAlignment = ClockAlignment.START_WITH_DATE,
    val refreshIntervalMinutes: Int = 30,
    /** Fullscreen animácia počasia pri odomknutí (vyžaduje povolenie „Zobrazovať cez iné aplikácie"). */
    val unlockAnimation: Boolean = false,
) {
    fun withFont(font: ClockFont, customPath: String? = customFontPath) =
        copy(clockFont = font, fontWidth = font.defaultWidth, customFontPath = customPath)

    companion object {
        const val WHITE = 0xFFFFFAF7L
        const val PEACH = 0xFFFFAD80L
        val REFRESH_INTERVALS = listOf(15, 20, 30)
        const val MIN_FONT_WIDTH = 0.45f
        const val MAX_FONT_WIDTH = 1f

        private val json = Json { ignoreUnknownKeys = true }

        fun encode(settings: WidgetSettings): String = json.encodeToString(serializer(), settings)

        /** Neznáme/poškodené hodnoty → predvolené nastavenia. */
        fun decode(raw: String?): WidgetSettings =
            raw?.let { runCatching { json.decodeFromString(serializer(), it) }.getOrNull() } ?: WidgetSettings()
    }
}
