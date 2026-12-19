package sk.bucala.flipweather.ui.widget

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import sk.bucala.flipweather.R
import sk.bucala.flipweather.data.model.DailyForecast
import sk.bucala.flipweather.data.model.WeatherSnapshot
import sk.bucala.flipweather.settings.ClockAlignment
import sk.bucala.flipweather.ui.homewidget.FontMetricsEm
import sk.bucala.flipweather.ui.homewidget.HomeWidgetSpecs
import sk.bucala.flipweather.ui.homewidget.SimpleHomeSpec
import sk.bucala.flipweather.ui.homewidget.WidgetArrangement
import sk.bucala.flipweather.ui.weather.WeatherHeroIcon
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as DateTextStyle
import java.util.Locale
import kotlin.math.roundToInt

/** Vzhľad času v jednoduchom dizajne. */
data class SimpleClockStyle(
    val fontFamily: FontFamily,
    val fontWeight: FontWeight = FontWeight.Normal,
    val hourColor: Color = Color.White,
    val minuteColor: Color = Color.White,
    val showSeparator: Boolean = false,
    val alignment: ClockAlignment = ClockAlignment.CENTER,
)

private val TextShadow = Shadow(Color(0x99000000), Offset(0f, 3f), 10f)
private val SecondaryText = Color(0xEEFFFFFF)

/**
 * Jednoduchý dizajn: bez sklenenej dosky a preklápacích kariet. Veľký čas vo fonte
 * zamykacej obrazovky (hodiny a minúty vo vlastnej farbe), doplnky priamo na tapete.
 *
 * Rozmery dáva [SimpleHomeSpec] – rovnaký výpočet ako widget na ploche, takže náhľad
 * v aplikácii zodpovedá tomu, čo bude na ploche (vrátane doplnkov, iba hodín a tabletu).
 */
@Composable
fun SimpleClockWeatherWidget(
    spec: SimpleHomeSpec,
    metrics: FontMetricsEm,
    time: LocalTime,
    date: LocalDate,
    weather: WeatherSnapshot,
    clock: SimpleClockStyle,
    modifier: Modifier = Modifier,
    use24h: Boolean = true,
    animate: Boolean = true,
    secondsDemo: Boolean = false,
    canCrop: Boolean = true,
) {
    val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    val center = clock.alignment == ClockAlignment.CENTER
    val horizontal = if (center) Alignment.CenterHorizontally else Alignment.Start

    BoxWithConstraints(modifier.fillMaxSize()) {
        val edge = constraints.maxWidth * HomeWidgetSpecs.EDGE_FRACTION
        Box(Modifier.fillMaxSize().padding(horizontal = px(edge)), contentAlignment = Alignment.CenterStart) {
            if (spec.arrangement == WidgetArrangement.ROW) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.width(px(spec.clockColumnPx)),
                        contentAlignment = if (center) Alignment.Center else Alignment.CenterStart,
                    ) {
                        ClockBlock(spec, metrics, time, date, locale, clock, use24h, secondsDemo, canCrop, horizontal)
                    }
                    Spacer(Modifier.width(px(spec.columnGapPx)))
                    Column(Modifier.width(px(spec.extrasColumnPx))) {
                        Extras(spec, metrics, weather, date, locale, clock, animate, canCrop)
                    }
                }
            } else {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = horizontal) {
                    ClockBlock(spec, metrics, time, date, locale, clock, use24h, secondsDemo, canCrop, horizontal)
                    Extras(spec, metrics, weather, date, locale, clock, animate, canCrop)
                }
            }
        }
    }
}

@Composable
private fun ClockBlock(
    spec: SimpleHomeSpec,
    metrics: FontMetricsEm,
    time: LocalTime,
    date: LocalDate,
    locale: Locale,
    clock: SimpleClockStyle,
    use24h: Boolean,
    secondsDemo: Boolean,
    canCrop: Boolean,
    horizontal: Alignment.Horizontal,
) {
    val parts = timeParts(time, use24h, secondsDemo)
    val base = TextStyle(fontFamily = clock.fontFamily, fontWeight = clock.fontWeight, shadow = TextShadow)
    val timeStyle = base.copy(fontSize = pxSp(spec.fontPx))
    val digits = Modifier.horizontalScale(spec.widthScale).crop(canCrop, spec.fontPx * metrics.capHeight)

    @Composable
    fun digitsText(text: String, color: Color) =
        Text(text, style = timeStyle.copy(color = color), maxLines = 1, softWrap = false, modifier = digits)

    Column(horizontalAlignment = horizontal) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            digitsText(parts.left, clock.hourColor)
            if (!spec.stacked) {
                if (clock.showSeparator) digitsText(":", clock.hourColor)
                digitsText(parts.right, clock.minuteColor)
            }
            parts.amPm?.let {
                Text(
                    it,
                    style = timeStyle.copy(color = clock.minuteColor, fontSize = pxSp(spec.fontPx * 0.22f)),
                    modifier = Modifier.align(Alignment.Bottom),
                )
            }
            if (spec.dateVisible) {
                val dateStyle = base.copy(color = clock.hourColor, fontSize = pxSp(spec.dateLinePx))
                val dateMod = Modifier.horizontalScale(spec.widthScale).crop(canCrop, spec.dateLinePx * metrics.capHeight)
                Column(Modifier.padding(start = px(spec.dateGapPx))) {
                    Text(
                        date.dayOfWeek.getDisplayName(DateTextStyle.FULL, locale).uppercase(locale),
                        style = dateStyle, maxLines = 1, softWrap = false, modifier = dateMod,
                    )
                    Spacer(Modifier.height(px(spec.dateLineGapPx)))
                    Text(
                        date.format(DateTimeFormatter.ofPattern("d. M.", locale)),
                        style = dateStyle, maxLines = 1, softWrap = false, modifier = dateMod,
                    )
                }
            }
        }
        if (spec.stacked) {
            Spacer(Modifier.height(px(spec.stackGapPx)))
            digitsText(parts.right, clock.minuteColor)
        }
    }
}

@Composable
private fun Extras(
    spec: SimpleHomeSpec,
    metrics: FontMetricsEm,
    weather: WeatherSnapshot,
    date: LocalDate,
    locale: Locale,
    clock: SimpleClockStyle,
    animate: Boolean,
    canCrop: Boolean,
) {
    val c = weather.current
    if (spec.weatherVisible) {
        Spacer(Modifier.height(px(spec.weatherTopPx)))
        Row(verticalAlignment = Alignment.CenterVertically) {
            WeatherHeroIcon(c.condition, c.isDay, Modifier.size(px(spec.iconPx)), animate = animate)
            Spacer(Modifier.width(px(spec.iconPx * 0.12f)))
            Column {
                Text(
                    "${c.temperatureC.roundToInt()}°C",
                    // Teplota v rovnakom fonte a zúžení ako čas.
                    style = TextStyle(
                        fontFamily = clock.fontFamily,
                        fontWeight = clock.fontWeight,
                        color = Color.White,
                        fontSize = pxSp(spec.tempPx),
                        shadow = TextShadow,
                    ),
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.horizontalScale(spec.widthScale).crop(canCrop, spec.tempPx * metrics.capHeight),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    listOf(
                        stringResource(c.condition.labelRes()),
                        weather.locationName.ifBlank { stringResource(R.string.current_location) },
                    ).joinToString(if (spec.labelLines > 1) "\n" else " · "),
                    style = TextStyle(color = SecondaryText, fontSize = pxSp(spec.labelPx), fontWeight = FontWeight.Medium, shadow = TextShadow),
                    maxLines = spec.labelLines,
                    // softWrap = false by obmedzil text s trojbodkou na jeden riadok.
                    softWrap = spec.labelLines > 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
    val upcoming = weather.forecast.filter { it.date.isAfter(date) }.take(3)
    if (spec.forecastVisible && upcoming.isNotEmpty()) {
        val showMinMax = spec.layout == WidgetLayout.MAX_AREA
        Spacer(Modifier.height(px(spec.forecastTopPx)))
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
            for (i in 0 until 3) {
                val day = upcoming.getOrNull(i)
                @Composable
                fun ForecastDay(day: DailyForecast) {
                    WeatherHeroIcon(day.condition, isDay = true, modifier = Modifier.size(px(spec.forecastIconPx)), animate = false, timeOffset = 0.35f)
                    if (spec.forecastStacked) {
                        Spacer(Modifier.height(px(spec.forecastIconPx * 0.1f)))
                    } else {
                        Spacer(Modifier.width(px(spec.forecastIconPx * 0.1f)))
                    }
                    Column(horizontalAlignment = if (spec.forecastStacked) Alignment.CenterHorizontally else Alignment.Start) {
                        Text(
                            day.date.dayOfWeek.getDisplayName(DateTextStyle.SHORT, locale).trimEnd('.').uppercase(locale),
                            style = TextStyle(color = SecondaryText, fontSize = pxSp(spec.forecastTextPx), fontWeight = FontWeight.Medium, shadow = TextShadow),
                            maxLines = 1,
                        )
                        Text(
                            if (showMinMax) "${day.minC.roundToInt()}° / ${day.maxC.roundToInt()}°" else "${day.maxC.roundToInt()}°C",
                            style = TextStyle(color = Color.White, fontSize = pxSp(spec.forecastTextPx * 1.1f), shadow = TextShadow),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
                if (spec.forecastStacked) {
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        if (day != null) ForecastDay(day)
                    }
                } else {
                    Row(
                        Modifier.weight(1f),
                        horizontalArrangement = when (i) {
                            0 -> Arrangement.Start
                            1 -> Arrangement.Center
                            else -> Arrangement.End
                        },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (day != null) ForecastDay(day)
                    }
                }
            }
        }
    }
    if (spec.detailsVisible) {
        val style = TextStyle(color = SecondaryText, fontSize = pxSp(spec.detailsTextPx), shadow = TextShadow)
        Spacer(Modifier.height(px(spec.detailsTopPx)))
        Row(Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.detail_feels_like, c.apparentTemperatureC.roundToInt()), style = style, maxLines = 1, modifier = Modifier.weight(1f))
            Text(stringResource(R.string.detail_wind, c.windSpeedKmh.roundToInt()), style = style, maxLines = 1, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            Text(stringResource(R.string.detail_humidity, c.humidityPercent), style = style, maxLines = 1, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
        }
    }
}

private fun Modifier.crop(enabled: Boolean, capPx: Float): Modifier = if (enabled) cropToCapHeight(capPx) else this

internal data class TimeParts(val left: String, val right: String, val amPm: String?)

internal fun timeParts(time: LocalTime, use24h: Boolean, secondsDemo: Boolean): TimeParts {
    fun Int.two() = toString().padStart(2, '0')
    return when {
        secondsDemo -> TimeParts(time.minute.two(), time.second.two(), null)
        use24h -> TimeParts(time.hour.two(), time.minute.two(), null)
        else -> TimeParts(
            ((time.hour % 12).let { if (it == 0) 12 else it }).two(),
            time.minute.two(),
            if (time.hour < 12) "AM" else "PM",
        )
    }
}
