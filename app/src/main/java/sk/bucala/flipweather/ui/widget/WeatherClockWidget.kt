package sk.bucala.flipweather.ui.widget

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import sk.bucala.flipweather.data.model.WeatherSnapshot
import sk.bucala.flipweather.settings.WidgetSettings
import sk.bucala.flipweather.settings.WidgetStyle
import sk.bucala.flipweather.ui.theme.WidgetPalettes
import java.time.LocalDate
import java.time.LocalTime

/** Vstupný bod: vykreslí widget podľa používateľských nastavení (štýl, veľkosť, téma, font). */
@Composable
fun WeatherClockWidget(
    settings: WidgetSettings,
    clockFont: FontFamily,
    clockFontWeight: FontWeight,
    digitHeightEm: Float,
    time: LocalTime,
    date: LocalDate,
    weather: WeatherSnapshot,
    modifier: Modifier = Modifier,
    animate: Boolean = true,
    secondsDemo: Boolean = false,
) {
    when (settings.style) {
        WidgetStyle.FLIP -> ClockWeatherWidget(
            time = time,
            date = date,
            weather = weather,
            layout = settings.layout,
            palette = WidgetPalettes.of(settings.theme),
            use24h = settings.use24h,
            animate = animate,
            secondsDemo = secondsDemo,
            modifier = modifier,
        )

        WidgetStyle.SIMPLE -> SimpleClockWeatherWidget(
            time = time,
            date = date,
            weather = weather,
            layout = settings.layout,
            clock = SimpleClockStyle(
                fontFamily = clockFont,
                fontWeight = clockFontWeight,
                widthScale = settings.fontWidth,
                digitHeightEm = digitHeightEm,
                hourColor = Color(settings.hourColor.toInt()),
                minuteColor = Color(settings.minuteColor.toInt()),
                showSeparator = settings.showSeparator,
                alignment = settings.alignment,
            ),
            use24h = settings.use24h,
            animate = animate,
            secondsDemo = secondsDemo,
            modifier = modifier,
        )
    }
}
