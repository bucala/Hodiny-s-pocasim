package sk.bucala.flipweather

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import sk.bucala.flipweather.data.SampleWeather
import sk.bucala.flipweather.data.model.WeatherCondition
import sk.bucala.flipweather.data.model.WeatherSnapshot
import sk.bucala.flipweather.data.remote.OpenMeteoClient
import sk.bucala.flipweather.ui.theme.WidgetPalettes
import sk.bucala.flipweather.ui.theme.WidgetThemeMode
import sk.bucala.flipweather.ui.widget.ClockWeatherWidget
import sk.bucala.flipweather.ui.widget.WidgetLayout
import sk.bucala.flipweather.ui.widget.labelRes
import java.time.LocalDate
import java.time.LocalTime

/**
 * Demo / ladiaca obrazovka: widget na „tapete" + prepínače rozloženia, témy a počasia.
 * Samotný app widget (RemoteViews/Glance) a launcher modul prídu vo fázach 3–4.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) { DemoScreen() }
        }
    }
}

@Composable
private fun DemoScreen() {
    var layout by remember { mutableStateOf(WidgetLayout.STANDARD) }
    var theme by remember { mutableStateOf(WidgetThemeMode.GLASS) }
    var condition by remember { mutableStateOf(WeatherCondition.CLOUDY) }
    var use24h by remember { mutableStateOf(true) }
    var secondsDemo by remember { mutableStateOf(false) }
    var night by remember { mutableStateOf(false) }
    var live by remember { mutableStateOf<WeatherSnapshot?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val client = remember { OpenMeteoClient() }

    val now by rememberTicker()
    val weather = live ?: SampleWeather.bratislava(condition, isDay = !night)

    Box(
        Modifier
            .fillMaxSize()
            .wallpaper(),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) {
            Spacer(Modifier.height(24.dp))
            ClockWeatherWidget(
                time = now,
                date = LocalDate.now(),
                weather = weather,
                layout = layout,
                palette = WidgetPalettes.of(theme),
                use24h = use24h,
                secondsDemo = secondsDemo,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(32.dp))

            ControlsCard {
                Label(stringResource(R.string.demo_layout))
                ChipRow(
                    WidgetLayout.entries,
                    selected = layout,
                    label = {
                        when (it) {
                            WidgetLayout.COMPACT -> stringResource(R.string.demo_layout_compact)
                            WidgetLayout.STANDARD -> stringResource(R.string.demo_layout_standard)
                            WidgetLayout.MAX_AREA -> stringResource(R.string.demo_layout_max)
                        }
                    },
                    onSelect = { layout = it },
                )
                Label(stringResource(R.string.demo_theme))
                ChipRow(
                    WidgetThemeMode.entries,
                    selected = theme,
                    label = {
                        when (it) {
                            WidgetThemeMode.LIGHT -> stringResource(R.string.demo_theme_light)
                            WidgetThemeMode.DARK -> stringResource(R.string.demo_theme_dark)
                            WidgetThemeMode.GLASS -> stringResource(R.string.demo_theme_glass)
                        }
                    },
                    onSelect = { theme = it },
                )
                Label(stringResource(R.string.demo_condition))
                ChipRow(
                    WeatherCondition.entries,
                    selected = live?.current?.condition ?: condition,
                    label = { stringResource(it.labelRes()) },
                    onSelect = { condition = it; live = null },
                )
                Toggle(stringResource(R.string.demo_night), night) { night = it; live = null }
                Toggle(stringResource(R.string.demo_24h), use24h) { use24h = it }
                Toggle(stringResource(R.string.demo_seconds), secondsDemo) { secondsDemo = it }

                val loading = stringResource(R.string.demo_loading)
                val context = LocalContext.current
                Button(
                    onClick = {
                        status = loading
                        scope.launch {
                            status = try {
                                live = client.fetch(48.1486, 17.1077, "Bratislava")
                                null
                            } catch (e: Exception) {
                                context.getString(R.string.demo_error, e.message ?: e.javaClass.simpleName)
                            }
                        }
                    },
                    modifier = Modifier.padding(top = 8.dp),
                ) { Text(stringResource(R.string.demo_live)) }
                status?.let { Text(it, color = Color.White, modifier = Modifier.padding(top = 4.dp)) }
            }
        }
    }
}

/** Aktuálny čas zarovnaný na celé sekundy (karty preklopia len pri zmene zobrazenej hodnoty). */
@Composable
private fun rememberTicker() = remember { mutableStateOf(LocalTime.now()) }.also { state ->
    LaunchedEffect(Unit) {
        while (true) {
            val t = LocalTime.now()
            state.value = t.withNano(0)
            delay(1000L - t.nano / 1_000_000L)
        }
    }
}

/** Náhradná „tapeta", aby bol vidieť sklenený efekt. */
private fun Modifier.wallpaper() = this
    .background(Brush.verticalGradient(listOf(Color(0xFF1F3B5C), Color(0xFF3E6E8E), Color(0xFFB98A6A))))
    .drawBehind {
        drawCircle(
            Brush.radialGradient(listOf(Color(0x88FF8A65), Color.Transparent), Offset(size.width * 0.85f, size.height * 0.2f), size.width * 0.6f),
            radius = size.width * 0.6f,
            center = Offset(size.width * 0.85f, size.height * 0.2f),
        )
        drawCircle(
            Brush.radialGradient(listOf(Color(0x664FC3F7), Color.Transparent), Offset(size.width * 0.1f, size.height * 0.45f), size.width * 0.5f),
            radius = size.width * 0.5f,
            center = Offset(size.width * 0.1f, size.height * 0.45f),
        )
    }

@Composable
private fun ControlsCard(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Color(0x99101418), MaterialTheme.shapes.large)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) { content() }
}

@Composable
private fun Label(text: String) = Text(text, color = Color.White, style = MaterialTheme.typography.titleSmall)

@Composable
private fun <T> ChipRow(items: List<T>, selected: T, label: @Composable (T) -> String, onSelect: (T) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { item ->
            FilterChip(selected = item == selected, onClick = { onSelect(item) }, label = { Text(label(item)) })
        }
    }
}

@Composable
private fun Toggle(text: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text, color = Color.White, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
