package sk.bucala.flipweather.homewidget

import android.content.Context
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import androidx.annotation.LayoutRes
import sk.bucala.flipweather.R
import sk.bucala.flipweather.settings.ClockFont
import sk.bucala.flipweather.ui.homewidget.FontMetricsEm
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Fonty widgetu na ploche.
 *
 * RemoteViews nevedia zmeniť font za behu (setTypeface nie je „remotable"), font sa preto
 * určuje v XML layoute cez `android:fontFamily`. Pre každý pribalený font existuje jeden
 * layout s rovnakými ID (plus „_wide" variant pre tablet; generuje ich `tools/generate_widget_layouts.py`). Zúženie písma
 * (`setTextScaleX`), veľkosť a farby sa nastavujú za behu.
 *
 * Vlastný súbor fontu launcher načítať nevie (nie je to resource aplikácie) – widget vtedy
 * použije Anton so zúžením z nastavení.
 */
object WidgetFonts {

    private enum class Face(@LayoutRes val layout: Int, @LayoutRes val wideLayout: Int) {
        ANTON(R.layout.widget_simple_anton, R.layout.widget_simple_anton_wide),
        BEBAS(R.layout.widget_simple_bebas, R.layout.widget_simple_bebas_wide),
        LEAGUE(R.layout.widget_simple_league, R.layout.widget_simple_league_wide),
        SHOULDERS(R.layout.widget_simple_shoulders, R.layout.widget_simple_shoulders_wide),
        CONDENSED(R.layout.widget_simple_condensed, R.layout.widget_simple_condensed_wide),
        OSWALD(R.layout.widget_simple_oswald, R.layout.widget_simple_oswald_wide),
        TEKO(R.layout.widget_simple_teko, R.layout.widget_simple_teko_wide),
        BARLOW(R.layout.widget_simple_barlow, R.layout.widget_simple_barlow_wide),
        SAIRA(R.layout.widget_simple_saira, R.layout.widget_simple_saira_wide),
        ORBITRON(R.layout.widget_simple_orbitron, R.layout.widget_simple_orbitron_wide),
    }

    private fun face(font: ClockFont): Face = when (font) {
        ClockFont.LOCKSCREEN, ClockFont.ANTON, ClockFont.CUSTOM -> Face.ANTON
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

    /** @param wide tablet: hodiny vľavo, doplnky vpravo */
    @LayoutRes
    fun simpleLayout(font: ClockFont, wide: Boolean = false): Int = face(font).let { if (wide) it.wideLayout else it.layout }

    /** True, ak widget nevie zobraziť presne zvolený font (vlastný súbor). */
    fun usesFallback(font: ClockFont): Boolean = font == ClockFont.CUSTOM

    private val metricsCache = ConcurrentHashMap<String, FontMetricsEm>()

    fun simpleMetrics(context: Context, font: ClockFont, locale: Locale, datePattern: String): FontMetricsEm {
        val face = face(font)
        return metricsCache.getOrPut("${face.name}|${locale.toLanguageTag()}|$datePattern") {
            measure(typeface(context, face), locale, datePattern)
        }
    }

    /** Číslice preklápacích kariet: systémový úzky tučný font (Roboto Condensed Bold). */
    fun flipMetrics(locale: Locale): FontMetricsEm = metricsCache.getOrPut("FLIP|${locale.toLanguageTag()}") {
        measure(condensedBold(), locale, "d. M.")
    }

    private fun condensedBold(): Typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)

    private fun typeface(context: Context, face: Face): Typeface {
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
