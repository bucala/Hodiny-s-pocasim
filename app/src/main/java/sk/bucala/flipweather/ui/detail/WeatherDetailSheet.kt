package sk.bucala.flipweather.ui.detail

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import sk.bucala.flipweather.data.model.DayDetail
import sk.bucala.flipweather.data.model.HourlyForecast
import sk.bucala.flipweather.data.model.WeatherCondition
import sk.bucala.flipweather.data.model.WeatherSnapshot
import sk.bucala.flipweather.ui.weather.WeatherHeroIcon
import sk.bucala.flipweather.settings.IconSet
import sk.bucala.flipweather.ui.weather.drawWeatherIcon
import sk.bucala.flipweather.ui.weather.isAnimated
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

/** Texty okna – Activity ich naplní z resources (desktopové testy z predvolených slovenských). */
@Immutable
data class DetailLabels(
    val tabToday: String = "Dnes",
    val tabTomorrow: String = "Zajtra",
    val tabWeek: String = "7 dní",
    val feelsLike: String = "Pocitovo %1\$d°",
    val dayNight: String = "Deň %1\$d°  Noc %2\$d°",
    val wind: String = "Vietor",
    val gusts: String = "Nárazy",
    val humidity: String = "Vlhkosť",
    val pressure: String = "Tlak",
    val uv: String = "UV index",
    val precipitation: String = "Zrážky",
    val precipitationSum: String = "Úhrn zrážok",
    val sunrise: String = "Východ slnka",
    val sunset: String = "Západ slnka",
    val hourly: String = "Po hodinách",
    val details: String = "Podrobnosti",
    val noHourly: String = "Hodinová predpoveď bude po najbližšej aktualizácii.",
    val noWeather: String = "Počasie zatiaľ nie je stiahnuté.",
    val updated: String = "Aktualizované %1\$s",
    val close: String = "Zavrieť",
    val compass: List<String> = listOf("S", "SV", "V", "JV", "J", "JZ", "Z", "SZ"),
    val today: String = "Dnes",
    val tabRadar: String = "Radar",
)

/**
 * Vzhľad okna (nastavenia „Okno s počasím"): pozadie s jemným prechodom k farbe textu, krytie
 * pozadia a farba textu, čiar a grafu. Predvolené: čierne pozadie, biely text.
 */
@Immutable
data class DetailStyle(
    val background: Color = Color.Black,
    val ink: Color = Color.White,
    val opacity: Float = 1f,
    /** Rozmazanie plochy za oknom (0–1). Rozmazáva okno Activity; tu sa podľa neho zjemní tmavý závoj. */
    val blur: Float = 0f,
) {
    val gradient: List<Color>
        get() = listOf(background.copy(alpha = opacity), lerp(background, ink, 0.11f).copy(alpha = opacity))
}

/** Farba textu a čiar okna – nastaví ju [WeatherDetailSheet] zo [DetailStyle]. */
val LocalDetailInk = staticCompositionLocalOf { Color.White }

/**
 * Obsah okna s kompletným počasím: hlavička s miestom, záložky Dnes / Zajtra / 7 dní,
 * veľká teplota s animovanou ikonou, graf po hodinách a dlaždice s podrobnosťami.
 */
@Composable
fun WeatherDetailSheet(
    snapshot: WeatherSnapshot?,
    placeName: String,
    labels: DetailLabels,
    conditionLabel: (WeatherCondition) -> String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    locale: Locale = Locale.getDefault(),
    initialTab: DetailTab = DetailTab.TODAY,
    animate: Boolean = true,
    updatedText: String? = null,
    iconSet: IconSet = IconSet.CURRENT,
    /** Obsah záložky Radar (mapa zrážok); null = záložka sa nezobrazí. */
    radar: (@Composable (WeatherSnapshot) -> Unit)? = null,
    style: DetailStyle = DetailStyle(),
) {
    var tab by rememberSaveable { mutableStateOf(initialTab) }
    val current = snapshot?.current
    val ink = style.ink
    CompositionLocalProvider(LocalDetailInk provides ink) {
    Column(
        modifier
            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(Brush.verticalGradient(style.gradient)),
    ) {
        // Úchyt + hlavička.
        Box(Modifier.fillMaxWidth().padding(top = 10.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(40.dp, 4.dp).clip(CircleShape).background(ink.copy(alpha = 0.45f)))
        }
        Row(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 8.dp, top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                placeName,
                color = ink,
                fontSize = 22.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Box(
                Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onClose),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(Modifier.size(16.dp)) {
                    val s = Stroke(width = 2.dp.toPx())
                    drawLine(ink, Offset.Zero, Offset(size.width, size.height), s.width)
                    drawLine(ink, Offset(size.width, 0f), Offset(0f, size.height), s.width)
                }
            }
        }
        Tabs(tab, labels, withRadar = radar != null) { tab = it }

        if (snapshot == null || current == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(labels.noWeather, color = ink.copy(alpha = 0.85f), fontSize = 16.sp)
            }
            return@Column
        }

        if (tab == DetailTab.RADAR && radar != null) {
            radar(snapshot)
            return@Column
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            when (tab) {
                DetailTab.TODAY, DetailTab.TOMORROW, DetailTab.RADAR ->
                    DayPage(snapshot, if (tab == DetailTab.RADAR) DetailTab.TODAY else tab, labels, conditionLabel, locale, animate, updatedText, iconSet)
                DetailTab.WEEK -> WeekPage(snapshot, labels, conditionLabel, locale, iconSet)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
    }
}

@Composable
private fun Tabs(selected: DetailTab, labels: DetailLabels, withRadar: Boolean, onSelect: (DetailTab) -> Unit) {
    val ink = LocalDetailInk.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
        val tabs = listOf(
            DetailTab.TODAY to labels.tabToday,
            DetailTab.TOMORROW to labels.tabTomorrow,
            DetailTab.WEEK to labels.tabWeek,
        ) + if (withRadar) listOf(DetailTab.RADAR to labels.tabRadar) else emptyList()
        for ((t, text) in tabs) {
            val active = t == selected
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable { onSelect(t) }.padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text.uppercase(),
                    color = ink.copy(alpha = if (active) 1f else 0.6f),
                    fontSize = 14.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                    letterSpacing = 1.sp,
                )
                Spacer(Modifier.height(6.dp))
                Box(
                    Modifier.size(width = 36.dp, height = 3.dp).clip(CircleShape)
                        .background(if (active) ink else Color.Transparent),
                )
            }
        }
    }
}

@Composable
private fun DayPage(
    snapshot: WeatherSnapshot,
    tab: DetailTab,
    labels: DetailLabels,
    conditionLabel: (WeatherCondition) -> String,
    locale: Locale,
    animate: Boolean,
    updatedText: String?,
    iconSet: IconSet,
) {
    val current = snapshot.current
    val day = WeatherDetailModel.day(snapshot, tab)
    val ink = LocalDetailInk.current
    val isToday = tab == DetailTab.TODAY
    val date = day?.date ?: WeatherDetailModel.today(snapshot).plusDays(if (isToday) 0 else 1)
    val condition = if (isToday) current.condition else day?.condition ?: current.condition
    val isDay = if (isToday) current.isDay else true

    Text(
        dateLine(date, locale) + (if (isToday && updatedText != null) "  ·  $updatedText" else ""),
        color = ink.copy(alpha = 0.7f),
        fontSize = 13.sp,
        modifier = Modifier.padding(start = 24.dp, top = 8.dp),
    )
    Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            if (isToday) {
                Text(
                    "${current.temperatureC.roundToInt()}°",
                    color = ink,
                    fontSize = 84.sp,
                    fontWeight = FontWeight.Light,
                    lineHeight = 90.sp,
                )
                Text(labels.feelsLike.format(current.apparentTemperatureC.roundToInt()), color = ink, fontSize = 15.sp)
            } else {
                Text(
                    conditionLabel(condition),
                    color = ink,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Light,
                    modifier = Modifier.padding(top = 18.dp),
                )
            }
            if (day != null) {
                Text(
                    labels.dayNight.format(day.maxC.roundToInt(), day.minC.roundToInt()),
                    color = ink,
                    fontSize = 15.sp,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (iconSet.isAnimated) {
                WeatherHeroIcon(condition, isDay, Modifier.size(140.dp), animate = animate)
            } else {
                Canvas(Modifier.size(140.dp)) { drawWeatherIcon(iconSet, condition, isDay) }
            }
            if (isToday) Text(conditionLabel(condition), color = ink, fontSize = 20.sp)
        }
    }

    val hours = WeatherDetailModel.hours(snapshot, tab)
    SectionTitle(labels.hourly)
    if (hours.size >= 2) {
        HourlyChart(hours, Modifier.fillMaxWidth(), iconSet)
    } else {
        Text(
            labels.noHourly,
            color = ink.copy(alpha = 0.75f),
            fontSize = 13.sp,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        )
    }

    SectionTitle(labels.details)
    val tiles = buildList {
        val d = snapshot.details
        if (isToday) {
            val dir = d?.windDirectionDeg?.let { " " + labels.compass[WeatherDetailModel.compassIndex(it)] } ?: ""
            add(labels.wind to "${current.windSpeedKmh.roundToInt()} km/h$dir")
            d?.windGustsKmh?.let { add(labels.gusts to "${it.roundToInt()} km/h") }
            add(labels.humidity to "${current.humidityPercent} %")
            d?.pressureHpa?.let { add(labels.pressure to "${it.roundToInt()} hPa") }
        }
        day?.precipitationProbability?.let { add(labels.precipitation to "$it %") }
        day?.precipitationMm?.let { add(labels.precipitationSum to "%.1f mm".format(locale, it)) }
        day?.uvIndexMax?.let { add(labels.uv to "%.1f".format(locale, it)) }
        val tf = DateTimeFormatter.ofPattern("H:mm", locale)
        day?.sunrise?.let { add(labels.sunrise to it.format(tf)) }
        day?.sunset?.let { add(labels.sunset to it.format(tf)) }
    }
    TileGrid(tiles)
}

@Composable
private fun SectionTitle(text: String) {
    val ink = LocalDetailInk.current
    Text(
        text,
        color = ink.copy(alpha = 0.75f),
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(start = 24.dp, top = 20.dp, bottom = 6.dp),
    )
}

@Composable
private fun TileGrid(tiles: List<Pair<String, String>>) {
    val ink = LocalDetailInk.current
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        tiles.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (label, value) ->
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                            .background(ink.copy(alpha = 0.12f))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        Text(label, color = ink.copy(alpha = 0.7f), fontSize = 12.sp)
                        Text(value, color = ink, fontSize = 18.sp, fontWeight = FontWeight.Medium)
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** Vodorovne posúvateľný graf: krivka teplôt s výplňou, % zrážok, malé ikony a hodiny. */
@Composable
private fun HourlyChart(hours: List<HourlyForecast>, modifier: Modifier = Modifier, iconSet: IconSet = IconSet.CURRENT) {
    val column = 58.dp
    val ink = LocalDetailInk.current
    Box(modifier.horizontalScroll(rememberScrollState())) {
        Box(Modifier.width(column * hours.size + 16.dp).height(190.dp).padding(start = 8.dp, end = 8.dp)) {
            val ys = remember(hours) { hours.map { it.temperatureC } }
            Canvas(Modifier.fillMaxSize()) {
                val colW = column.toPx()
                val top = 28.dp.toPx()
                val bottom = 70.dp.toPx()
                val pts = WeatherDetailModel.chartY(ys, top, bottom).mapIndexed { i, y -> Offset(colW * (i + 0.5f), y) }
                val fill = Path().apply {
                    moveTo(0f, pts.first().y)
                    pts.forEachIndexed { i, p ->
                        if (i == 0) lineTo(p.x, p.y) else {
                            val prev = pts[i - 1]
                            val mx = (prev.x + p.x) / 2
                            cubicTo(mx, prev.y, mx, p.y, p.x, p.y)
                        }
                    }
                    lineTo(size.width, pts.last().y)
                    lineTo(size.width, size.height - 30.dp.toPx())
                    lineTo(0f, size.height - 30.dp.toPx())
                    close()
                }
                drawPath(fill, Brush.verticalGradient(listOf(ink.copy(alpha = 0.32f), ink.copy(alpha = 0.06f))))
                pts.forEach { drawCircle(ink, 3.dp.toPx(), it) }
                // Ikony – statický snímok (rovnaká kresba ako hero ikona).
                val icon = 46.dp.toPx()
                val iconTop = size.height - 30.dp.toPx() - icon - 6.dp.toPx()
                hours.forEachIndexed { i, h ->
                    val left = colW * (i + 0.5f) - icon / 2
                    // inset zmenší DrawScope na štvorec ikony – drawWeather kreslí do celej plochy.
                    inset(left, iconTop, size.width - left - icon, size.height - iconTop - icon) {
                        drawWeatherIcon(iconSet, h.condition, h.isDay, 0f)
                    }
                }
                drawLine(
                    ink.copy(alpha = 0.25f),
                    Offset(0f, size.height - 28.dp.toPx()),
                    Offset(size.width, size.height - 28.dp.toPx()),
                    1.dp.toPx(),
                )
            }
            Row(Modifier.fillMaxSize()) {
                val chartYs = remember(hours) { WeatherDetailModel.chartY(ys, 28f, 70f) }
                hours.forEachIndexed { i, h ->
                    Box(Modifier.width(column).fillMaxHeight()) {
                        Text(
                            "${h.temperatureC.roundToInt()}°",
                            color = ink,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(top = (chartYs[i] - 24f).coerceAtLeast(0f).dp),
                        )
                        h.precipitationProbability?.takeIf { it >= 10 }?.let { p ->
                            Text(
                                "$p %",
                                color = ink.copy(alpha = 0.72f),
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter).padding(bottom = 84.dp),
                            )
                        }
                        Text(
                            "%d:00".format(h.time.hour),
                            color = ink.copy(alpha = 0.85f),
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter).padding(bottom = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekPage(
    snapshot: WeatherSnapshot,
    labels: DetailLabels,
    conditionLabel: (WeatherCondition) -> String,
    locale: Locale,
    iconSet: IconSet,
) {
    val week = WeatherDetailModel.week(snapshot)
    val today = WeatherDetailModel.today(snapshot)
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        week.forEach { day -> WeekRow(day, week, today, labels, conditionLabel, locale, iconSet) }
    }
}

@Composable
private fun WeekRow(
    day: DayDetail,
    week: List<DayDetail>,
    today: LocalDate,
    labels: DetailLabels,
    conditionLabel: (WeatherCondition) -> String,
    locale: Locale,
    iconSet: IconSet,
) {
    val ink = LocalDetailInk.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(ink.copy(alpha = 0.1f))
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.width(92.dp)) {
            val name = if (day.date == today) labels.today
            else day.date.dayOfWeek.getDisplayName(TextStyle.FULL, locale).replaceFirstChar { it.titlecase(locale) }
            Text(name, color = ink, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1)
            Text(
                conditionLabel(day.condition),
                color = ink.copy(alpha = 0.7f),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (iconSet.isAnimated) {
            WeatherHeroIcon(day.condition, true, Modifier.size(40.dp), animate = false)
        } else {
            Canvas(Modifier.size(40.dp)) { drawWeatherIcon(iconSet, day.condition, true) }
        }
        Text(
            day.precipitationProbability?.takeIf { it >= 10 }?.let { "$it %" } ?: "",
            color = ink.copy(alpha = 0.72f),
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(44.dp),
        )
        Text("${day.minC.roundToInt()}°", color = ink.copy(alpha = 0.75f), fontSize = 15.sp, modifier = Modifier.width(34.dp), textAlign = TextAlign.End)
        val (from, to) = WeatherDetailModel.rangeFraction(day, week)
        Box(Modifier.weight(1f).padding(horizontal = 8.dp).height(6.dp)) {
            Canvas(Modifier.fillMaxSize()) {
                val r = CornerRadius(size.height / 2)
                drawRoundRect(ink.copy(alpha = 0.18f), cornerRadius = r)
                drawRoundRect(
                    Brush.horizontalGradient(listOf(ink.copy(alpha = 0.55f), ink)),
                    topLeft = Offset(size.width * from, 0f),
                    size = Size((size.width * (to - from)).coerceAtLeast(size.height), size.height),
                    cornerRadius = r,
                )
            }
        }
        Text("${day.maxC.roundToInt()}°", color = ink, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}

private fun dateLine(date: LocalDate, locale: Locale): String {
    val dow = date.dayOfWeek.getDisplayName(TextStyle.FULL, locale).replaceFirstChar { it.titlecase(locale) }
    return "$dow, " + date.format(DateTimeFormatter.ofPattern("d. MMMM", locale))
}

/** Celoobrazovkový obal: stmavené pozadie (ťuk = zavrieť) a list na 75 % výšky. */
@Composable
fun WeatherDetailScreen(
    snapshot: WeatherSnapshot?,
    placeName: String,
    labels: DetailLabels,
    conditionLabel: (WeatherCondition) -> String,
    onClose: () -> Unit,
    locale: Locale = Locale.getDefault(),
    animate: Boolean = true,
    updatedText: String? = null,
    iconSet: IconSet = IconSet.CURRENT,
    radar: (@Composable (WeatherSnapshot) -> Unit)? = null,
    style: DetailStyle = DetailStyle(),
) {
    Box(
        // Pri rozmazaní plochy je závoj jemnejší, aby rozmazanie bolo vidno.
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f * (1f - 0.6f * style.blur)))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose),
        contentAlignment = Alignment.BottomCenter,
    ) {
        WeatherDetailSheet(
            snapshot = snapshot,
            placeName = placeName,
            labels = labels,
            conditionLabel = conditionLabel,
            onClose = onClose,
            locale = locale,
            animate = animate,
            updatedText = updatedText,
            iconSet = iconSet,
            radar = radar,
            style = style,
            modifier = Modifier.fillMaxWidth().fillMaxHeight(0.75f)
                // Ťuk do listu nesmie zavrieť okno.
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
        )
    }
}
