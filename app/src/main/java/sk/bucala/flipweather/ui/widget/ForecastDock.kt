package sk.bucala.flipweather.ui.widget

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import sk.bucala.flipweather.data.model.DailyForecast
import sk.bucala.flipweather.ui.theme.WidgetPalette
import sk.bucala.flipweather.ui.weather.WeatherHeroIcon
import java.time.format.TextStyle as DateTextStyle
import java.util.Locale
import kotlin.math.roundToInt

/** Oddelený sklenený dock s 3 symetrickými stĺpcami predpovede. */
@Composable
fun ForecastDock(
    forecast: List<DailyForecast>,
    palette: WidgetPalette,
    height: Dp,
    locale: Locale,
    modifier: Modifier = Modifier,
    showMinMax: Boolean = true,
) {
    val density = LocalDensity.current
    val labelSize = with(density) { (height * 0.14f).toSp() }
    val tempSize = with(density) { (height * 0.15f).toSp() }
    val g = palette.glass

    GlassPanel(g, modifier.fillMaxWidth().height(height), cornerRadius = height * 0.3f, elevation = 6.dp) {
        Row(
            Modifier.fillMaxSize().padding(vertical = height * 0.07f),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            forecast.take(3).forEach { day ->
                Column(
                    Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        day.date.dayOfWeek.getDisplayName(DateTextStyle.SHORT, locale).trimEnd('.').uppercase(locale),
                        style = shadowed(labelSize, g.secondaryText, g.textShadow, FontWeight.SemiBold),
                    )
                    WeatherHeroIcon(
                        condition = day.condition,
                        isDay = true,
                        animate = false,
                        timeOffset = 0.35f,
                        modifier = Modifier.size(height * 0.38f),
                    )
                    val temps = if (showMinMax) {
                        "${day.minC.roundToInt()}° / ${day.maxC.roundToInt()}°C"
                    } else {
                        "${day.maxC.roundToInt()}°C"
                    }
                    Text(temps, style = shadowed(tempSize, g.text, g.textShadow, FontWeight.Medium))
                }
            }
        }
    }
}
