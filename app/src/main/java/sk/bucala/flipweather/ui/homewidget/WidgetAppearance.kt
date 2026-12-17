package sk.bucala.flipweather.ui.homewidget

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import sk.bucala.flipweather.data.model.WeatherCondition
import sk.bucala.flipweather.data.model.WeatherSnapshot
import sk.bucala.flipweather.settings.NightMode
import sk.bucala.flipweather.settings.WidgetSettings
import sk.bucala.flipweather.ui.theme.GlassColors
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * Vzhľad widgetu podľa dennej doby: farba dosky (svitanie, deň, západ, noc + počasie)
 * a nočný režim. Čisté funkcie bez Androidu – testujú sa na JVM.
 */
object WidgetAppearance {

    /** Východ a západ slnka pre [date] z predpovede; bez nej rozumný odhad. */
    data class SunTimes(val sunrise: LocalTime, val sunset: LocalTime)

    val FALLBACK = SunTimes(LocalTime.of(6, 30), LocalTime.of(19, 30))

    fun sunTimes(snapshot: WeatherSnapshot?, date: LocalDate): SunTimes {
        val day = snapshot?.details?.days?.firstOrNull { it.date == date }
            ?: snapshot?.details?.days?.firstOrNull()
        val rise = day?.sunrise
        val set = day?.sunset
        return if (rise != null && set != null && rise < set) SunTimes(rise, set) else FALLBACK
    }

    /** Je noc (po západe, pred východom slnka)? */
    fun isNight(now: LocalTime, sun: SunTimes): Boolean = now < sun.sunrise || now >= sun.sunset

    /** Nočný režim práve platí? */
    fun nightActive(settings: WidgetSettings, now: LocalTime, sun: SunTimes): Boolean =
        settings.nightMode != NightMode.OFF && isNight(now, sun)

    // -------------------------------------------------------------------- obloha

    /** Prechod okolo východu a západu slnka (± minúty). */
    private const val TWILIGHT_MIN = 75L

    /** Farby oblohy (zhora nadol) pre fázy dňa – za jasného počasia. */
    private val NIGHT = listOf(Color(0xFF0B1630), Color(0xFF1B2A4A))
    private val DAWN = listOf(Color(0xFF3B4A7A), Color(0xFFF3A27A))
    private val DAY = listOf(Color(0xFF3D8DE0), Color(0xFF9CD1F5))
    private val DUSK = listOf(Color(0xFF4A3A78), Color(0xFFF07A4A))

    /**
     * Gradient oblohy v čase [now]: medzi fázami sa farby plynulo prelínajú, počasie ich
     * stlmí do sivej (oblačno, dážď) alebo zosvetlí (sneh, hmla).
     */
    fun skyColors(condition: WeatherCondition?, now: LocalTime, sun: SunTimes): List<Color> {
        val m = now.toSecondOfDay() / 60f
        val rise = sun.sunrise.toSecondOfDay() / 60f
        val set = sun.sunset.toSecondOfDay() / 60f
        val t = TWILIGHT_MIN.toFloat()
        // Kľúčové body dňa (minúty) a ich farby; medzi nimi lineárne prelínanie.
        val stops = listOf(
            rise - t to NIGHT,
            rise to DAWN,
            rise + t to DAY,
            set - t to DAY,
            set to DUSK,
            set + t to NIGHT,
        )
        val clear = when {
            m <= stops.first().first || m >= stops.last().first -> NIGHT
            else -> {
                val i = stops.indexOfLast { it.first <= m }
                val (a, ca) = stops[i]
                val (b, cb) = stops[i + 1]
                val f = if (b > a) (m - a) / (b - a) else 0f
                ca.indices.map { lerp(ca[it], cb[it], f) }
            }
        }
        return clear.map { weatherTone(it, condition) }
    }

    private fun weatherTone(c: Color, condition: WeatherCondition?): Color {
        val grey = Color(0.30f * c.red + 0.59f * c.green + 0.11f * c.blue, 0.30f * c.red + 0.59f * c.green + 0.11f * c.blue, 0.30f * c.red + 0.59f * c.green + 0.11f * c.blue)
        return when (condition) {
            null, WeatherCondition.CLEAR -> c
            WeatherCondition.PARTLY_CLOUDY -> lerp(c, grey, 0.25f)
            WeatherCondition.CLOUDY -> lerp(c, grey, 0.6f)
            WeatherCondition.FOG -> lerp(lerp(c, grey, 0.7f), Color(0xFFB8C0C8), 0.3f)
            WeatherCondition.DRIZZLE -> lerp(c, grey, 0.55f).darken(0.85f)
            WeatherCondition.RAIN -> lerp(c, grey, 0.65f).darken(0.7f)
            WeatherCondition.THUNDERSTORM -> lerp(lerp(c, grey, 0.6f), Color(0xFF2A2440), 0.35f).darken(0.6f)
            WeatherCondition.SNOW -> lerp(lerp(c, grey, 0.5f), Color(0xFFE8EEF5), 0.35f)
        }
    }

    private fun Color.darken(f: Float) = Color(red * f, green * f, blue * f, alpha)

    /**
     * Sklo s farbou oblohy: priesvitné (tapeta jemne presvitá), s rovnakým okrajom a leskom
     * ako bežné sklo.
     */
    fun skyGlass(base: GlassColors, sky: List<Color>): GlassColors =
        base.copy(fill = listOf(sky[0].copy(alpha = 0.72f), sky[1].copy(alpha = 0.6f)))

    /** Krytie dosky ([opacity] 0–2 voči predvolenému). */
    fun GlassColors.withOpacity(opacity: Float): GlassColors {
        if (opacity == 1f) return this
        fun Color.scaled(f: Float) = copy(alpha = (alpha * f).coerceIn(0f, 1f))
        return copy(
            fill = fill.map { it.scaled(opacity) },
            borderTop = borderTop.scaled(opacity.coerceAtMost(1f)),
            borderBottom = borderBottom.scaled(opacity.coerceAtMost(1f)),
            innerShadow = innerShadow.scaled(opacity),
        )
    }

    // -------------------------------------------------------------------- plánovanie

    /**
     * Najbližší okamih (epoch ms), keď sa vzhľad zmení: hranica noci (východ/západ) pre nočný
     * režim; pri oblohe navyše každých [SKY_STEP_MIN] minút počas prechodov svitania a západu
     * (cez deň a v noci je farba stála). Null = nič nečaká.
     */
    fun nextChangeMs(settings: WidgetSettings, nowMs: Long, zone: ZoneId, sun: SunTimes): Long? {
        val sky = settings.skyBackground
        val night = settings.nightMode != NightMode.OFF
        if (!sky && !night) return null
        val now = LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(nowMs), zone)
        val today = now.toLocalDate()
        val candidates = mutableListOf<LocalDateTime>()
        for (date in listOf(today, today.plusDays(1))) {
            candidates += date.atTime(sun.sunrise)
            candidates += date.atTime(sun.sunset)
            if (sky) {
                for (edge in listOf(sun.sunrise, sun.sunset)) {
                    val start = date.atTime(edge).minusMinutes(TWILIGHT_MIN)
                    val end = date.atTime(edge).plusMinutes(TWILIGHT_MIN)
                    var at = start
                    while (!at.isAfter(end)) {
                        candidates += at
                        at = at.plusMinutes(SKY_STEP_MIN)
                    }
                }
            }
        }
        val next = candidates.filter { Duration.between(now, it).toMillis() > 30_000 }.minOrNull() ?: return null
        return next.atZone(zone).toInstant().toEpochMilli()
    }

    private const val SKY_STEP_MIN = 15L

    /** Stlmenie celého widgetu v nočnom režime. */
    fun nightAlpha(mode: NightMode): Float = when (mode) {
        NightMode.OFF -> 1f
        NightMode.DIM -> 0.42f
        NightMode.RED -> 0.8f
    }

    /** Farba textu v červenom nočnom režime: jas pôvodnej farby → odtieň červenej. */
    fun redTint(argb: Int): Int {
        val a = argb ushr 24 and 0xFF
        val r = argb shr 16 and 0xFF
        val g = argb shr 8 and 0xFF
        val b = argb and 0xFF
        val lum = (0.30f * r + 0.59f * g + 0.11f * b) / 255f
        val red = (60 + 195 * lum).toInt().coerceIn(0, 255)
        val green = (25 * lum).toInt().coerceIn(0, 255)
        return (a shl 24) or (red shl 16) or (green shl 8) or (green / 2)
    }
}
