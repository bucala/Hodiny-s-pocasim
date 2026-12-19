package sk.bucala.flipweather.ui.widget

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import sk.bucala.flipweather.data.model.WeatherSnapshot
import sk.bucala.flipweather.settings.WidgetSettings
import sk.bucala.flipweather.settings.WidgetStyle
import sk.bucala.flipweather.ui.homewidget.FontMetricsEm
import sk.bucala.flipweather.ui.homewidget.HomeWidgetSpecs
import sk.bucala.flipweather.ui.homewidget.arrangementFor
import sk.bucala.flipweather.ui.homewidget.contentFor
import sk.bucala.flipweather.ui.homewidget.minTextDp
import sk.bucala.flipweather.ui.homewidget.widgetLayoutForHeight
import sk.bucala.flipweather.ui.theme.WidgetPalettes
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as DateTextStyle
import java.util.Locale

/** Približné metriky číslic preklápacích kariet (Roboto Condensed Bold) – v aplikácii ich kreslí FlipCard. */
private val FlipDigitMetrics = FontMetricsEm(pairWidth = 0.96f, separatorWidth = 0.22f, capHeight = 0.711f, ascent = 0.928f, descent = 0.244f)

/**
 * Vstupný bod: widget vo veľkosti [modifier] (napr. 340 × 203 dp) podľa nastavení – štýl, font,
 * doplnky, iba hodiny, veľkosť hodín a režim telefón / tablet. Rozmery počíta [HomeWidgetSpecs],
 * rovnako ako pre widget na ploche.
 */
@Composable
fun WeatherClockWidget(
    settings: WidgetSettings,
    clockFont: FontFamily,
    clockFontWeight: FontWeight,
    digitHeightEm: Float,
    time: LocalTime,
    date: LocalDate,
    weather: WeatherSnapshot,
    tablet: Boolean,
    modifier: Modifier = Modifier,
    animate: Boolean = true,
    secondsDemo: Boolean = false,
    /** Orezanie prázdneho miesta nad/pod číslicami – na ploche až od Androidu 12. */
    canCrop: Boolean = true,
) {
    val density = LocalDensity.current
    BoxWithConstraints(modifier) {
        val widthPx = constraints.maxWidth.toFloat()
        val heightPx = constraints.maxHeight.toFloat()
        val layout = widgetLayoutForHeight(maxHeight.value, tablet)
        val content = settings.contentFor(layout)
        val arrangement = arrangementFor(tablet, maxWidth.value, maxHeight.value, content)

        when (settings.style) {
            WidgetStyle.FLIP -> {
                val spec = remember(widthPx, heightPx, layout, content, arrangement, settings.clockSize) {
                    HomeWidgetSpecs.flip(widthPx, heightPx, layout, FlipDigitMetrics, content, arrangement, settings.clockSize)
                }
                ClockWeatherWidget(
                    spec = spec,
                    time = time,
                    date = date,
                    weather = weather,
                    palette = WidgetPalettes.of(settings.theme),
                    use24h = settings.use24h,
                    animate = animate,
                    secondsDemo = secondsDemo,
                )
            }

            WidgetStyle.SIMPLE -> {
                val metrics = rememberFontMetricsEm(clockFont, clockFontWeight, digitHeightEm)
                val minText = minTextDp(tablet) * density.density
                val spec = remember(widthPx, heightPx, layout, content, arrangement, settings, metrics, canCrop, minText) {
                    HomeWidgetSpecs.simple(
                        widthPx = widthPx,
                        heightPx = heightPx,
                        layout = layout,
                        alignment = settings.alignment,
                        showSeparator = settings.showSeparator,
                        widthScale = settings.fontWidth,
                        metrics = metrics,
                        canCrop = canCrop,
                        minTextPx = minText,
                        content = content,
                        arrangement = arrangement,
                        clockSize = settings.clockSize,
                        tablet = tablet,
                    )
                }
                SimpleClockWeatherWidget(
                    spec = spec,
                    metrics = metrics,
                    time = time,
                    date = date,
                    weather = weather,
                    clock = SimpleClockStyle(
                        fontFamily = clockFont,
                        fontWeight = clockFontWeight,
                        hourColor = Color(settings.hourColor.toInt()),
                        minuteColor = Color(settings.minuteColor.toInt()),
                        showSeparator = settings.showSeparator,
                        alignment = settings.alignment,
                    ),
                    use24h = settings.use24h,
                    animate = animate,
                    secondsDemo = secondsDemo,
                    canCrop = canCrop,
                )
            }
        }
    }
}

/**
 * Metriky fontu v em pre [HomeWidgetSpecs] (na ploche ich meria Paint, tu TextMeasurer).
 * [digitHeightEm] je zmeraná výška číslic daného fontu.
 */
@Composable
fun rememberFontMetricsEm(family: FontFamily, weight: FontWeight, digitHeightEm: Float): FontMetricsEm {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    return remember(family, weight, digitHeightEm, locale, density) {
        val style = TextStyle(fontFamily = family, fontWeight = weight, fontSize = 100.sp)
        val sizePx = with(density) { 100.sp.toPx() }
        fun width(text: String) = measurer.measure(text, style).size.width / sizePx
        val probe = measurer.measure("88", style)
        val ascent = probe.firstBaseline / sizePx
        val dates = DayOfWeek.entries.map { it.getDisplayName(DateTextStyle.FULL, locale).uppercase(locale) } +
            LocalDate.of(2026, 12, 28).format(DateTimeFormatter.ofPattern("d. M.", locale))
        FontMetricsEm(
            pairWidth = probe.size.width / sizePx,
            separatorWidth = width(":"),
            capHeight = digitHeightEm,
            ascent = ascent,
            descent = probe.size.height / sizePx - ascent,
            dateColumnWidth = dates.maxOf(::width),
        )
    }
}
