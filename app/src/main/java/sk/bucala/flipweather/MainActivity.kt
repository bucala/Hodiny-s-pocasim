package sk.bucala.flipweather

import android.os.Bundle
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import sk.bucala.flipweather.data.RefreshResult
import sk.bucala.flipweather.data.model.GeoLocation
import sk.bucala.flipweather.data.model.LocationMode
import sk.bucala.flipweather.ui.SearchState
import sk.bucala.flipweather.ui.WeatherViewModel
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
import sk.bucala.flipweather.data.SampleWeather
import sk.bucala.flipweather.data.model.WeatherCondition
import sk.bucala.flipweather.data.model.WeatherSnapshot
import sk.bucala.flipweather.ui.theme.WidgetPalettes
import sk.bucala.flipweather.ui.theme.WidgetThemeMode
import sk.bucala.flipweather.ui.widget.ClockWeatherWidget
import sk.bucala.flipweather.ui.widget.WidgetLayout
import sk.bucala.flipweather.ui.widget.labelRes
import java.time.LocalDate
import java.time.LocalTime

/**
 * Demo / ladiaca obrazovka: widget na „tapete" s reálnymi dátami (poloha, vyhľadávanie miest,
 * cache) alebo ukážkovými dátami + prepínače rozloženia a témy.
 * Samotný app widget (RemoteViews/Glance) a launcher modul prídu v ďalších fázach.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as FlipWeatherApp).container
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                DemoScreen(viewModel(factory = WeatherViewModel.factory(container)))
            }
        }
    }
}

@Composable
private fun DemoScreen(viewModel: WeatherViewModel) {
    var layout by remember { mutableStateOf(WidgetLayout.STANDARD) }
    var theme by remember { mutableStateOf(WidgetThemeMode.GLASS) }
    var condition by remember { mutableStateOf(WeatherCondition.CLOUDY) }
    var use24h by remember { mutableStateOf(true) }
    var secondsDemo by remember { mutableStateOf(false) }
    var night by remember { mutableStateOf(false) }
    var liveData by rememberSaveable { mutableStateOf(true) }

    val snapshot by viewModel.snapshot.collectAsStateWithLifecycle()
    val now by rememberTicker()
    val sample = SampleWeather.bratislava(condition, isDay = !night)
    val weather = if (liveData) snapshot ?: sample else sample

    LocationPermissionEffect(enabled = liveData, onResult = { viewModel.refresh(force = true) })
    // Pri každom návrate do popredia (nie častejšie než minRefreshInterval v repozitári).
    LifecycleResumeEffect(liveData) {
        if (liveData) viewModel.refresh()
        onPauseOrDispose { }
    }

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
                ChipRow(
                    listOf(true, false),
                    selected = liveData,
                    label = { stringResource(if (it) R.string.data_live else R.string.data_sample) },
                    onSelect = { liveData = it },
                )
                if (liveData) {
                    LiveDataControls(viewModel)
                } else {
                    Label(stringResource(R.string.demo_condition))
                    ChipRow(
                        WeatherCondition.entries,
                        selected = condition,
                        label = { stringResource(it.labelRes()) },
                        onSelect = { condition = it },
                    )
                    Toggle(stringResource(R.string.demo_night), night) { night = it }
                }
            }
            Spacer(Modifier.height(16.dp))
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
                Toggle(stringResource(R.string.demo_24h), use24h) { use24h = it }
                Toggle(stringResource(R.string.demo_seconds), secondsDemo) { secondsDemo = it }
            }
        }
    }
}

/** Stav dát, výber polohy (zariadenie / vyhľadávanie / nedávne mestá) a obnovenie. */
@Composable
private fun LiveDataControls(viewModel: WeatherViewModel) {
    val snapshot by viewModel.snapshot.collectAsStateWithLifecycle()
    val settings by viewModel.locationSettings.collectAsStateWithLifecycle()
    val refreshing by viewModel.refreshing.collectAsStateWithLifecycle()
    val lastResult by viewModel.lastResult.collectAsStateWithLifecycle()
    val search by viewModel.search.collectAsStateWithLifecycle()
    val language = LocalConfiguration.current.locales[0]?.language ?: "sk"
    var query by rememberSaveable { mutableStateOf("") }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            statusText(snapshot, lastResult),
            color = Color.White,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f),
        )
        if (refreshing) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        } else {
            TextButton(onClick = { viewModel.refresh(force = true) }) { Text(stringResource(R.string.refresh)) }
        }
    }

    FilterChip(
        selected = settings.mode == LocationMode.AUTO,
        onClick = { viewModel.useDeviceLocation() },
        label = { Text(stringResource(R.string.location_device)) },
    )
    if (settings.mode == LocationMode.AUTO && lastResult == RefreshResult.NoLocation) {
        Text(stringResource(R.string.location_permission_needed), color = Color(0xFFFFCC80), style = MaterialTheme.typography.bodySmall)
    }

    OutlinedTextField(
        value = query,
        onValueChange = {
            query = it
            viewModel.search(it, language)
        },
        placeholder = { Text(stringResource(R.string.location_search_hint)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    when (val s = search) {
        SearchState.Idle -> Unit
        SearchState.Loading -> CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        is SearchState.Error -> Text(stringResource(R.string.status_failed, s.message), color = Color(0xFFFF8A80))
        is SearchState.Results -> {
            if (s.items.isEmpty()) Text(stringResource(R.string.search_no_results), color = Color.White)
            s.items.forEach { place ->
                Text(
                    place.displayName(),
                    color = Color.White,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            query = ""
                            viewModel.selectCity(place)
                        }
                        .padding(vertical = 10.dp),
                )
            }
        }
    }

    if (settings.recent.isNotEmpty()) {
        Label(stringResource(R.string.location_recent))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            settings.recent.forEach { place ->
                FilterChip(
                    selected = settings.mode == LocationMode.MANUAL && settings.manual?.isSamePlace(place) == true,
                    onClick = { viewModel.selectCity(place) },
                    label = { Text(place.name) },
                )
            }
        }
    }
}

@Composable
private fun statusText(snapshot: WeatherSnapshot?, result: RefreshResult?): String = when {
    result == RefreshResult.NoLocation && snapshot == null -> stringResource(R.string.status_no_location)
    result is RefreshResult.Failed && snapshot != null -> stringResource(R.string.status_failed_cached)
    result is RefreshResult.Failed ->
        stringResource(R.string.status_failed, result.errors.lastOrNull()?.message ?: "?")
    snapshot == null -> stringResource(R.string.status_no_data)
    else -> {
        val minutes = (snapshot.ageMs(System.currentTimeMillis()) / 60_000).toInt()
        if (minutes < 1) stringResource(R.string.status_updated_now, snapshot.source)
        else stringResource(R.string.status_updated, minutes, snapshot.source)
    }
}

private fun GeoLocation.displayName(): String = listOfNotNull(name, region, country).distinct().joinToString(", ")

/** Pri prvom spustení požiada o približnú polohu (ak ešte nebolo udelené). */
@Composable
private fun LocationPermissionEffect(enabled: Boolean, onResult: (Boolean) -> Unit) {
    val context = LocalContext.current
    var asked by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission(), onResult)
    LaunchedEffect(enabled) {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        if (enabled && !granted && !asked) {
            asked = true
            launcher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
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
