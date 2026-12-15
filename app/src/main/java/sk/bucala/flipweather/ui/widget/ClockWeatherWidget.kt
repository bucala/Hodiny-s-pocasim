package sk.bucala.flipweather.ui.widget

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import sk.bucala.flipweather.R
import sk.bucala.flipweather.data.model.DailyForecast
import sk.bucala.flipweather.data.model.WeatherSnapshot
import sk.bucala.flipweather.ui.flipclock.FlipClock
import sk.bucala.flipweather.ui.homewidget.FlipHomeSpec
import sk.bucala.flipweather.ui.homewidget.drawGlassPanel
import sk.bucala.flipweather.ui.theme.WidgetPalette
import sk.bucala.flipweather.ui.weather.WeatherHeroIcon
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as DateTextStyle
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Vrstvený layout preklápacieho dizajnu:
 *
 *  ┌──────────── sklenená doska ────────────┐
 *  │  ┌──────┐                 ┌──────┐     │
 *  │ ◘│  09  │◘               ◘│  41  │◘    │  ← preklápacie karty s pántmi
 *  │  └───☁☁☁☁☁☁☁☁☁☁☁☁☁☁☁☁☁☁☁☁☁───┘     │  ← hero ikona prekrýva spodnú tretinu kariet
 *  │ Bratislava      ☁☁☁☁☁       14. decembra │
 *  │ Oblačno          ☁☁☁           Pondelok │
 *  │                                    9°C │
 *  └────────────────────────────────────────┘
 *  ┌──── dock: UT · ST · ŠT ────┐  (pod doskou; na tablete vpravo od nej)
 *
 * Rozmery dáva [FlipHomeSpec] – rovnaký výpočet ako widget na ploche. V aplikácii sa navyše
 * karty preklápajú a ikona počasia je animovaná.
 */
@Composable
fun ClockWeatherWidget(
    spec: FlipHomeSpec,
    time: LocalTime,
    date: LocalDate,
    weather: WeatherSnapshot,
    palette: WidgetPalette,
    modifier: Modifier = Modifier,
    use24h: Boolean = true,
    animate: Boolean = true,
    secondsDemo: Boolean = false,
) {
    val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    val g = palette.glass
    val c = weather.current
    val upcoming = weather.forecast.filter { it.date.isAfter(date) }.take(3)
    val showMinMax = spec.layout == WidgetLayout.MAX_AREA

    Box(modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
        Box(Modifier.fillMaxWidth().height(px(spec.totalHeightPx))) {
            // Sklenená doska s kartami, ikonou a textami.
            Box(Modifier.offset(x = px(spec.glassLeft)).size(px(spec.glassW), px(spec.glassH))) {
                Canvas(Modifier.fillMaxSize()) { drawGlassPanel(g, spec.glassCorner) }
                FlipClock(
                    time = time,
                    colors = palette.card,
                    cardWidth = px(spec.cardW),
                    spacing = px(spec.cardGap),
                    use24h = use24h,
                    secondsDemo = secondsDemo,
                    modifier = Modifier.offset(px(spec.cardsLeft), px(spec.pad)),
                )

                if (spec.heroVisible) {
                    // Hero vrstva – kreslená PO kartách (prekrýva ich spodnú tretinu).
                    WeatherHeroIcon(
                        condition = c.condition,
                        isDay = c.isDay,
                        animate = animate,
                        modifier = Modifier
                            .offset(px((spec.glassW - spec.heroSize) / 2f), px(spec.heroTop))
                            .size(px(spec.heroSize)),
                    )
                    // Ľavý stĺpec: mesto + stav.
                    Column(
                        Modifier
                            .offset(px(spec.pad), px(spec.infoTop + spec.cardH * 0.06f))
                            .widthIn(max = px(spec.sideColumnW)),
                    ) {
                        AutoShrinkText(
                            weather.locationName.ifBlank { stringResource(R.string.current_location) },
                            style = shadowed(pxSp(spec.cityPx), g.secondaryText, g.textShadow, FontWeight.Medium),
                        )
                        AutoShrinkText(
                            stringResource(c.condition.labelRes()),
                            style = shadowed(pxSp(spec.conditionPx), g.text, g.textShadow, FontWeight.Bold),
                        )
                    }
                    // Pravý stĺpec: dátum, deň, teplota.
                    Column(
                        Modifier
                            .align(Alignment.TopEnd)
                            .offset(px(-spec.pad), px(spec.infoTop))
                            .widthIn(max = px(spec.sideColumnW)),
                        horizontalAlignment = Alignment.End,
                    ) {
                        AutoShrinkText(
                            date.format(DateTimeFormatter.ofPattern("d. MMMM", locale)),
                            style = shadowed(pxSp(spec.datePx), g.secondaryText, g.textShadow),
                        )
                        AutoShrinkText(
                            date.format(DateTimeFormatter.ofPattern("EEEE", locale)).replaceFirstChar { it.titlecase(locale) },
                            style = shadowed(pxSp(spec.datePx), g.secondaryText, g.textShadow),
                        )
                        Text(
                            "${c.temperatureC.roundToInt()}°C",
                            style = shadowed(pxSp(spec.tempPx), g.text, g.textShadow, FontWeight.Bold, condensed = true),
                            maxLines = 1,
                            textAlign = TextAlign.End,
                        )
                    }
                }

                if (spec.detailsVisible) {
                    val style = shadowed(pxSp(spec.detailsPx), g.secondaryText, g.textShadow)
                    Row(
                        Modifier
                            .offset(y = px(spec.detailsTop))
                            .fillMaxWidth()
                            .padding(horizontal = px(spec.pad)),
                    ) {
                        Text(stringResource(R.string.detail_feels_like, c.apparentTemperatureC.roundToInt()), style = style, maxLines = 1, modifier = Modifier.weight(1f))
                        Text(stringResource(R.string.detail_wind, c.windSpeedKmh.roundToInt()), style = style, maxLines = 1, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                        Text(stringResource(R.string.detail_humidity, c.humidityPercent), style = style, maxLines = 1, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                    }
                }
            }

            // Dock s 3-dňovou predpoveďou: pod doskou, na tablete vpravo od nej (riadky pod sebou).
            if (spec.dockVisible && upcoming.isNotEmpty()) {
                Box(
                    Modifier
                        .offset(px(spec.dockLeft), px(spec.dockTop))
                        .size(px(spec.dockW), px(spec.dockH)),
                ) {
                    Canvas(Modifier.fillMaxSize()) { drawGlassPanel(g, spec.glassCorner * 0.8f) }
                    val item: @Composable (Modifier, DailyForecast?) -> Unit = { mod, day ->
                        Row(mod, horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                            if (day != null) DockDay(spec, palette, day, locale, showMinMax)
                        }
                    }
                    if (spec.dockRows) {
                        Column(Modifier.fillMaxSize().padding(vertical = px(spec.pad))) {
                            for (i in 0 until 3) item(Modifier.weight(1f).fillMaxWidth(), upcoming.getOrNull(i))
                        }
                    } else {
                        Row(Modifier.fillMaxSize()) {
                            for (i in 0 until 3) item(Modifier.weight(1f).fillMaxHeight(), upcoming.getOrNull(i))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DockDay(spec: FlipHomeSpec, palette: WidgetPalette, day: DailyForecast, locale: Locale, showMinMax: Boolean) {
    val g = palette.glass
    WeatherHeroIcon(day.condition, isDay = true, modifier = Modifier.size(px(spec.dockIconPx)), animate = false, timeOffset = 0.35f)
    Spacer(Modifier.width(px(spec.dockIconPx * 0.08f)))
    Column {
        Text(
            day.date.dayOfWeek.getDisplayName(DateTextStyle.SHORT, locale).trimEnd('.').uppercase(locale),
            style = shadowed(pxSp(spec.dockTextPx), g.secondaryText, g.textShadow, FontWeight.Medium),
            maxLines = 1,
        )
        Text(
            if (showMinMax) "${day.minC.roundToInt()}° / ${day.maxC.roundToInt()}°" else "${day.maxC.roundToInt()}°C",
            style = shadowed(pxSp(spec.dockTextPx * 1.15f), g.text, g.textShadow, FontWeight.Bold, condensed = true),
            maxLines = 1,
            softWrap = false,
        )
    }
}
