package sk.bucala.flipweather.ui.widget

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp

import sk.bucala.flipweather.R
import sk.bucala.flipweather.data.model.WeatherSnapshot
import sk.bucala.flipweather.settings.ClockAlignment
import sk.bucala.flipweather.ui.weather.WeatherHeroIcon
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as DateTextStyle
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToInt

/** Vzhľad času v jednoduchom dizajne. */
data class SimpleClockStyle(
    val fontFamily: FontFamily,
    val fontWeight: FontWeight = FontWeight.Normal,
    /** Horizontálne zúženie písma (1 = pôvodná šírka). */
    val widthScale: Float = 1f,
    /** Výška číslic v em – na orezanie prázdneho miesta nad/pod časom. */
    val digitHeightEm: Float = 0.72f,
    val hourColor: Color = Color.White,
    val minuteColor: Color = Color.White,
    val showSeparator: Boolean = false,
    val alignment: ClockAlignment = ClockAlignment.CENTER,
)

private val TextShadowColor = Color(0x99000000)
private val SecondaryText = Color(0xEEFFFFFF)

/**
 * Jednoduchý dizajn: bez sklenenej dosky a preklápacích kariet. Veľký čas vo fonte
 * zamykacej obrazovky (hodiny a minúty vo vlastnej farbe), pod ním počasie priamo na tapete.
 * Čitateľnosť drží iba jemný drop shadow, presne ako pri systémových hodinách.
 */
@Composable
fun SimpleClockWeatherWidget(
    time: LocalTime,
    date: LocalDate,
    weather: WeatherSnapshot,
    layout: WidgetLayout,
    clock: SimpleClockStyle,
    modifier: Modifier = Modifier,
    use24h: Boolean = true,
    animate: Boolean = true,
    secondsDemo: Boolean = false,
) {
    val density = LocalDensity.current
    val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    val measurer = rememberTextMeasurer()

    BoxWithConstraints(modifier) {
        val widthPx = constraints.maxWidth.toFloat()
        val widgetWidth = maxWidth
        val withDate = clock.alignment == ClockAlignment.START_WITH_DATE
        val center = clock.alignment == ClockAlignment.CENTER
        val separator = if (clock.showSeparator) ":" else ""

        val parts = timeParts(time, use24h, secondsDemo)
        val baseStyle = TextStyle(
            fontFamily = clock.fontFamily,
            fontWeight = clock.fontWeight,
            shadow = Shadow(TextShadowColor, Offset(0f, 3f), 10f),
        )

        // Veľkosť písma: čas vyplní cieľovú šírku, no neprekročí max. výšku pre daný počet riadkov.
        val fontSizePx = remember(widthPx, clock, separator, layout) {
            val probe = measurer.measure("88${separator}88", baseStyle.copy(fontSize = with(density) { 100f.toSp() }))
            val targetWidth = widthPx * when {
                withDate -> 0.6f
                center -> 0.8f
                else -> 0.72f
            }
            val maxHeight = widthPx * when (layout) {
                WidgetLayout.COMPACT -> 0.4f
                WidgetLayout.STANDARD -> 0.5f
                WidgetLayout.MAX_AREA -> 0.62f
            }
            100f * min(
                targetWidth / (probe.size.width * clock.widthScale).coerceAtLeast(1f),
                maxHeight / (100f * clock.digitHeightEm),
            )
        }
        val fontSize = with(density) { fontSizePx.toSp() }
        val timeStyle = baseStyle.copy(fontSize = fontSize)
        val capPx = fontSizePx * clock.digitHeightEm
        val timeHeight: Dp = with(density) { capPx.toDp() }

        val timeText = buildAnnotatedString {
            withStyle(SpanStyle(color = clock.hourColor)) { append(parts.left) }
            if (separator.isNotEmpty()) withStyle(SpanStyle(color = clock.hourColor)) { append(separator) }
            withStyle(SpanStyle(color = clock.minuteColor)) { append(parts.right) }
            parts.amPm?.let {
                withStyle(SpanStyle(color = clock.minuteColor, fontSize = fontSize * 0.22f)) { append(" $it") }
            }
        }

        val horizontal = if (center) Alignment.CenterHorizontally else Alignment.Start
        Column(Modifier.fillMaxWidth(), horizontalAlignment = horizontal) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    timeText,
                    style = timeStyle,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.horizontalScale(clock.widthScale).cropToCapHeight(capPx),
                )
                if (withDate) {
                    Spacer(Modifier.width(widgetWidth * 0.04f))
                    DayAndDate(
                        date = date,
                        locale = locale,
                        style = baseStyle.copy(color = clock.hourColor),
                        lineSize = fontSize * 0.42f,
                        capHeightPx = fontSizePx * 0.42f * clock.digitHeightEm,
                        gap = timeHeight - with(density) { (fontSizePx * 0.84f * clock.digitHeightEm).toDp() },
                        modifier = Modifier.weight(1f).horizontalScale(clock.widthScale),
                    )
                }
            }
            Spacer(Modifier.height(timeHeight * 0.16f))
            CurrentWeatherRow(
                weather = weather,
                iconSize = timeHeight * if (layout == WidgetLayout.COMPACT) 0.42f else 0.45f,
                tempStyle = baseStyle.copy(color = Color.White, fontSize = fontSize * 0.3f),
                tempCapPx = fontSizePx * 0.3f * clock.digitHeightEm,
                animate = animate,
                widthScale = clock.widthScale,
            )
            if (layout != WidgetLayout.COMPACT) {
                Spacer(Modifier.height(timeHeight * 0.18f))
                SimpleForecastRow(
                    weather = weather,
                    locale = locale,
                    iconSize = widgetWidth * if (layout == WidgetLayout.MAX_AREA) 0.09f else 0.08f,
                    textSize = with(density) { (widgetWidth * 0.036f).toSp() },
                    showMinMax = layout == WidgetLayout.MAX_AREA,
                )
            }
            if (layout == WidgetLayout.MAX_AREA) {
                Spacer(Modifier.height(timeHeight * 0.12f))
                val c = weather.current
                val detail = shadowed(with(density) { (widgetWidth * 0.032f).toSp() }, SecondaryText, TextShadowColor)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(R.string.detail_feels_like, c.apparentTemperatureC.roundToInt()), style = detail)
                    Text(stringResource(R.string.detail_wind, c.windSpeedKmh.roundToInt()), style = detail)
                    Text(stringResource(R.string.detail_humidity, c.humidityPercent), style = detail)
                }
            }
        }
    }
}

/** Názov dňa a dátum vpravo od času (ako na zamykacej obrazovke: „UTOROK / 15. 12."). */
@Composable
private fun DayAndDate(
    date: LocalDate,
    locale: Locale,
    style: TextStyle,
    lineSize: TextUnit,
    capHeightPx: Float,
    gap: Dp,
    modifier: Modifier = Modifier,
) {
    val lineStyle = style.copy(fontSize = lineSize)
    // Dva riadky rovnakej výšky; spolu s medzerou presne vyplnia výšku času.
    Column(modifier, verticalArrangement = Arrangement.spacedBy(gap)) {
        AutoShrinkText(
            date.dayOfWeek.getDisplayName(DateTextStyle.FULL, locale).uppercase(locale),
            lineStyle,
            minScale = 0.4f,
            modifier = Modifier.cropToCapHeight(capHeightPx),
        )
        AutoShrinkText(
            date.format(DateTimeFormatter.ofPattern("d. M.", locale)),
            lineStyle,
            minScale = 0.4f,
            modifier = Modifier.cropToCapHeight(capHeightPx),
        )
    }
}

@Composable
private fun CurrentWeatherRow(
    weather: WeatherSnapshot,
    iconSize: Dp,
    tempStyle: TextStyle,
    tempCapPx: Float,
    animate: Boolean,
    widthScale: Float,
) {
    val c = weather.current
    val labelSize = with(LocalDensity.current) { (iconSize * 0.24f).toSp() }
    Row(verticalAlignment = Alignment.CenterVertically) {
        WeatherHeroIcon(c.condition, c.isDay, Modifier.size(iconSize), animate = animate)
        Spacer(Modifier.width(iconSize * 0.12f))
        Column {
            Text(
                "${c.temperatureC.roundToInt()}°C",
                style = tempStyle,
                maxLines = 1,
                modifier = Modifier.horizontalScale(widthScale).cropToCapHeight(tempCapPx),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                listOf(
                    stringResource(c.condition.labelRes()),
                    weather.locationName.ifBlank { stringResource(R.string.current_location) },
                ).joinToString(" · "),
                style = shadowed(labelSize, SecondaryText, TextShadowColor, FontWeight.Medium),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun SimpleForecastRow(
    weather: WeatherSnapshot,
    locale: Locale,
    iconSize: Dp,
    textSize: TextUnit,
    showMinMax: Boolean,
) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        weather.forecast.take(3).forEach { day ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                WeatherHeroIcon(day.condition, isDay = true, modifier = Modifier.size(iconSize), animate = false, timeOffset = 0.35f)
                Spacer(Modifier.width(4.dp))
                Column {
                    Text(
                        day.date.dayOfWeek.getDisplayName(DateTextStyle.SHORT, locale).trimEnd('.').uppercase(locale),
                        style = shadowed(textSize, SecondaryText, TextShadowColor, FontWeight.SemiBold),
                    )
                    Text(
                        if (showMinMax) "${day.minC.roundToInt()}° / ${day.maxC.roundToInt()}°" else "${day.maxC.roundToInt()}°C",
                        style = shadowed(textSize * 1.1f, Color.White, TextShadowColor, FontWeight.Medium),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

private data class TimeParts(val left: String, val right: String, val amPm: String?)

private fun timeParts(time: LocalTime, use24h: Boolean, secondsDemo: Boolean): TimeParts {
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

