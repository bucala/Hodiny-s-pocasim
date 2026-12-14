package sk.bucala.flipweather.ui.widget

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import sk.bucala.flipweather.R
import sk.bucala.flipweather.data.model.WeatherCondition
import sk.bucala.flipweather.data.model.WeatherSnapshot
import sk.bucala.flipweather.ui.flipclock.FLIP_CARD_ASPECT
import sk.bucala.flipweather.ui.flipclock.FlipClock
import sk.bucala.flipweather.ui.theme.WidgetPalette
import sk.bucala.flipweather.ui.weather.WeatherHeroIcon
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Vrstvený layout widgetu:
 *
 *  ┌──────────── sklenená doska ────────────┐
 *  │  ┌──────┐                 ┌──────┐     │
 *  │ ◘│  09  │◘               ◘│  41  │◘    │  ← preklápacie karty s pántmi
 *  │  └───☁☁☁☁☁☁☁☁☁☁☁☁☁☁☁☁☁☁☁☁☁───┘     │  ← hero ikona prekrýva spodnú tretinu kariet
 *  │ Bratislava      ☁☁☁☁☁       14. decembra │
 *  │ Oblačno          ☁☁☁           Pondelok │
 *  │                                    9°C │
 *  └────────────────────────────────────────┘
 *  ┌──── dock: UT · ST · ŠT ────┐  (Standard / Max Area)
 *
 * Všetky rozmery sa odvodzujú zo šírky, takže widget plynulo škáluje.
 */
@Composable
fun ClockWeatherWidget(
    time: LocalTime,
    date: LocalDate,
    weather: WeatherSnapshot,
    layout: WidgetLayout,
    palette: WidgetPalette,
    modifier: Modifier = Modifier,
    use24h: Boolean = true,
    animate: Boolean = true,
    secondsDemo: Boolean = false,
) {
    val density = LocalDensity.current
    val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    val g = palette.glass
    val isMax = layout == WidgetLayout.MAX_AREA

    BoxWithConstraints(modifier) {
        val w = maxWidth
        val pad = w * 0.045f
        val cardGap = w * if (isMax) 0.075f else 0.065f
        val cardW = (w - pad * 2 - cardGap) / 2
        val cardH = cardW / FLIP_CARD_ASPECT
        val heroSize = cardH * if (isMax) 1.28f else 1.1f
        // Hero ikona začína v ~polovici kariet → prekrýva ich spodnú tretinu.
        val heroTop = pad + cardH * 0.56f
        val infoTop = pad + cardH + pad * 0.35f
        val infoH = cardH * 0.78f
        val detailsH = if (isMax) cardH * 0.26f else 0.dp
        val glassH = max(heroTop + heroSize, infoTop + infoH) + detailsH + pad * 0.55f
        // Textové stĺpce môžu zasahovať pod okraj oblaku – drop shadow drží čitateľnosť.
        val sideColumnW = (w - pad * 2) * 0.42f

        fun sp(dp: Dp) = with(density) { dp.toSp() }

        Column {
            GlassPanel(g, Modifier.fillMaxWidth().height(glassH), cornerRadius = w * 0.06f) {
                FlipClock(
                    time = time,
                    colors = palette.card,
                    cardWidth = cardW,
                    spacing = cardGap,
                    use24h = use24h,
                    secondsDemo = secondsDemo,
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = pad),
                )

                // Hero vrstva – kreslená PO kartách (prekrýva ich), texty idú až nad ňu.
                WeatherHeroIcon(
                    condition = weather.current.condition,
                    isDay = weather.current.isDay,
                    animate = animate,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset(y = heroTop)
                        .size(heroSize),
                )

                // Ľavý stĺpec: mesto + stav
                Column(
                    Modifier
                        .align(Alignment.TopStart)
                        .offset(x = pad, y = infoTop + infoH * 0.12f)
                        .width(sideColumnW),
                ) {
                    AutoShrinkText(
                        weather.locationName.ifBlank { stringResource(R.string.current_location) },
                        style = shadowed(sp(cardH * 0.15f), g.secondaryText, g.textShadow, FontWeight.Medium),
                    )
                    AutoShrinkText(
                        stringResource(weather.current.condition.labelRes()),
                        style = shadowed(sp(cardH * 0.2f), g.text, g.textShadow, FontWeight.SemiBold),
                    )
                }

                // Pravý stĺpec: dátum, deň, teplota
                Column(
                    Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = -pad, y = infoTop)
                        .width(sideColumnW),
                    horizontalAlignment = Alignment.End,
                ) {
                    AutoShrinkText(
                        date.format(DateTimeFormatter.ofPattern("d. MMMM", locale)),
                        style = shadowed(sp(cardH * 0.13f), g.secondaryText, g.textShadow),
                    )
                    Text(
                        date.format(DateTimeFormatter.ofPattern("EEEE", locale))
                            .replaceFirstChar { it.titlecase(locale) },
                        style = shadowed(sp(cardH * 0.13f), g.secondaryText, g.textShadow),
                        maxLines = 1,
                    )
                    Text(
                        "${weather.current.temperatureC.roundToInt()}°C",
                        style = shadowed(sp(cardH * 0.36f), g.text, g.textShadow, FontWeight.Bold, condensed = true),
                        maxLines = 1,
                        textAlign = TextAlign.End,
                    )
                }

                if (isMax) {
                    DetailsRow(
                        weather = weather,
                        palette = palette,
                        textSize = sp(cardH * 0.12f),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = pad)
                            .padding(bottom = pad * 0.5f)
                            .height(detailsH),
                    )
                }
            }

            if (layout != WidgetLayout.COMPACT) {
                Spacer(Modifier.height(pad * 0.6f))
                ForecastDock(
                    forecast = weather.forecast,
                    palette = palette,
                    height = cardH * if (isMax) 0.95f else 0.78f,
                    locale = locale,
                    showMinMax = isMax,
                )
            }
        }
    }
}

@Composable
private fun DetailsRow(
    weather: WeatherSnapshot,
    palette: WidgetPalette,
    textSize: androidx.compose.ui.unit.TextUnit,
    modifier: Modifier = Modifier,
) {
    val g = palette.glass
    val c = weather.current
    val style = shadowed(textSize, g.secondaryText, g.textShadow)
    Row(modifier, horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.detail_feels_like, c.apparentTemperatureC.roundToInt()), style = style)
        Text(stringResource(R.string.detail_wind, c.windSpeedKmh.roundToInt()), style = style)
        Text(stringResource(R.string.detail_humidity, c.humidityPercent), style = style)
    }
}

fun WeatherCondition.labelRes(): Int = when (this) {
    WeatherCondition.CLEAR -> R.string.condition_clear
    WeatherCondition.PARTLY_CLOUDY -> R.string.condition_partly_cloudy
    WeatherCondition.CLOUDY -> R.string.condition_cloudy
    WeatherCondition.FOG -> R.string.condition_fog
    WeatherCondition.DRIZZLE -> R.string.condition_drizzle
    WeatherCondition.RAIN -> R.string.condition_rain
    WeatherCondition.THUNDERSTORM -> R.string.condition_thunderstorm
    WeatherCondition.SNOW -> R.string.condition_snow
}
