package sk.bucala.flipweather.homewidget

import android.content.Context
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import androidx.annotation.LayoutRes
import sk.bucala.flipweather.R
import sk.bucala.flipweather.settings.ClockFont
import sk.bucala.flipweather.ui.homewidget.FontMetricsEm
import java.io.File
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Fonty widgetu na ploche.
 *
 * Launcher nafukuje RemoteViews v obmedzenom kontexte, v ktorom TextView nenačíta font
 * z resources aplikácie (`android:fontFamily="@font/…"` by skončil systémovým písmom).
 * Čas a teplota jednoduchého dizajnu sa preto kreslia do bitmáp ([ClockImages]) priamo
 * v aplikácii – zvoleným fontom vrátane vlastného súboru .ttf/.otf.
 */
object WidgetFonts {

    private enum class Face { ANTON, BEBAS, LEAGUE, SHOULDERS, CONDENSED, OSWALD, TEKO, BARLOW, SAIRA, ORBITRON, CUSTOM }

    private fun face(font: ClockFont, customPath: String?): Face = when (font) {
        ClockFont.CUSTOM -> if (customPath != null && File(customPath).exists()) Face.CUSTOM else Face.ANTON
        ClockFont.LOCKSCREEN, ClockFont.ANTON -> Face.ANTON
        ClockFont.BEBAS_NEUE -> Face.BEBAS
        ClockFont.LEAGUE_GOTHIC -> Face.LEAGUE
        ClockFont.BIG_SHOULDERS -> Face.SHOULDERS
        ClockFont.SYSTEM_CONDENSED -> Face.CONDENSED
        ClockFont.OSWALD -> Face.OSWALD
        ClockFont.TEKO -> Face.TEKO
        ClockFont.BARLOW_CONDENSED -> Face.BARLOW
        ClockFont.SAIRA_CONDENSED -> Face.SAIRA
        ClockFont.ORBITRON -> Face.ORBITRON
    }

    /**
     * @param wide tablet: hodiny vľavo, doplnky vpravo
     * @param alt identická kópia rozloženia (striedaním launcher widget vytvorí nanovo)
     * @param dark tmavé texty so svetlým tieňom (svetlá tapeta za widgetom)
     */
    @LayoutRes
    fun simpleLayout(wide: Boolean = false, alt: Boolean = false, dark: Boolean = false): Int = when {
        dark -> when {
            wide && alt -> R.layout.widget_simple_wide_dark_alt
            wide -> R.layout.widget_simple_wide_dark
            alt -> R.layout.widget_simple_dark_alt
            else -> R.layout.widget_simple_dark
        }
        wide && alt -> R.layout.widget_simple_wide_alt
        wide -> R.layout.widget_simple_wide
        alt -> R.layout.widget_simple_alt
        else -> R.layout.widget_simple
    }

    @LayoutRes
    fun flipLayout(wide: Boolean = false, alt: Boolean = false, dark: Boolean = false): Int = when {
        dark -> when {
            wide && alt -> R.layout.widget_flip_wide_dark_alt
            wide -> R.layout.widget_flip_wide_dark
            alt -> R.layout.widget_flip_dark_alt
            else -> R.layout.widget_flip_dark
        }
        wide && alt -> R.layout.widget_flip_wide_alt
        wide -> R.layout.widget_flip_wide
        alt -> R.layout.widget_flip_alt
        else -> R.layout.widget_flip
    }

    private val metricsCache = ConcurrentHashMap<String, FontMetricsEm>()

    private val typefaceCache = ConcurrentHashMap<String, Typeface>()

    fun simpleMetrics(context: Context, font: ClockFont, customPath: String?, locale: Locale, datePattern: String): FontMetricsEm {
        val face = face(font, customPath)
        return metricsCache.getOrPut("${face.name}|${customPath.takeIf { face == Face.CUSTOM }}|${locale.toLanguageTag()}|$datePattern") {
            measure(simpleTypeface(context, font, customPath), locale, datePattern)
        }
    }

    /** Font času jednoduchého dizajnu (vlastný súbor, ak existuje; inak Anton). */
    fun simpleTypeface(context: Context, font: ClockFont, customPath: String?): Typeface {
        val face = face(font, customPath)
        val key = if (face == Face.CUSTOM) "CUSTOM|$customPath" else face.name
        return typefaceCache.getOrPut(key) { typeface(context, face, customPath) }
    }

    /** Číslice preklápacích kariet: systémový úzky tučný font (Roboto Condensed Bold). */
    fun flipMetrics(locale: Locale): FontMetricsEm = metricsCache.getOrPut("FLIP|${locale.toLanguageTag()}") {
        measure(condensedBold(), locale, "d. M.")
    }

    private fun condensedBold(): Typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)

    private fun typeface(context: Context, face: Face, customPath: String?): Typeface {
        if (face == Face.CUSTOM) {
            return runCatching { Typeface.createFromFile(customPath) }.getOrNull() ?: typeface(context, Face.ANTON, null)
        }
        val res = when (face) {
            Face.ANTON -> R.font.anton_regular
            Face.BEBAS -> R.font.bebas_neue_regular
            Face.LEAGUE -> R.font.league_gothic
            Face.SHOULDERS -> R.font.big_shoulders_black
            Face.CONDENSED -> return condensedBold()
            Face.OSWALD -> R.font.oswald_bold
            Face.TEKO -> R.font.teko_semibold
            Face.BARLOW -> R.font.barlow_condensed_bold
            Face.SAIRA -> R.font.saira_extra_condensed_bold
            Face.ORBITRON -> R.font.orbitron_black
            Face.CUSTOM -> R.font.anton_regular
        }
        return runCatching { context.resources.getFont(res) }.getOrDefault(Typeface.DEFAULT_BOLD)
    }

    private fun measure(typeface: Typeface, locale: Locale, datePattern: String): FontMetricsEm {
        val size = 100f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = size
        }
        val bounds = Rect()
        paint.getTextBounds("0123456789", 0, 10, bounds)
        val fm = paint.fontMetrics
        val days = DayOfWeek.entries.map { it.getDisplayName(TextStyle.FULL, locale).uppercase(locale) }
        val sampleDate = java.time.LocalDate.of(2026, 12, 28)
            .format(java.time.format.DateTimeFormatter.ofPattern(datePattern, locale))
        val widest = (days + sampleDate).maxOf { paint.measureText(it) }
        return FontMetricsEm(
            pairWidth = paint.measureText("88") / size,
            separatorWidth = paint.measureText(":") / size,
            capHeight = (-bounds.top / size).takeIf { it in 0.3f..1.2f } ?: 0.72f,
            ascent = -fm.ascent / size,
            descent = fm.descent / size,
            dateColumnWidth = widest / size,
        )
    }
}
