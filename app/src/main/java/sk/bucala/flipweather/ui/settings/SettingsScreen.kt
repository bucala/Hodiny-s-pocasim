package sk.bucala.flipweather.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.graphics.graphicsLayer
import sk.bucala.flipweather.settings.DeviceMode
import sk.bucala.flipweather.settings.ExtraVisibility
import sk.bucala.flipweather.ui.homewidget.CellSizeDp
import sk.bucala.flipweather.ui.homewidget.FunPreviewOverlay
import sk.bucala.flipweather.ui.homewidget.FunPreviewRequest
import sk.bucala.flipweather.ui.homewidget.isTablet
import sk.bucala.flipweather.ui.homewidget.previewCellDp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import sk.bucala.flipweather.BuildConfig
import sk.bucala.flipweather.R
import sk.bucala.flipweather.homewidget.HomeWidgets
import sk.bucala.flipweather.homewidget.WidgetColors
import sk.bucala.flipweather.data.RefreshResult
import sk.bucala.flipweather.data.SampleWeather
import sk.bucala.flipweather.data.model.GeoLocation
import sk.bucala.flipweather.data.model.LocationMode
import sk.bucala.flipweather.data.model.WeatherCondition
import sk.bucala.flipweather.data.model.WeatherSnapshot
import sk.bucala.flipweather.settings.ClockAlignment
import sk.bucala.flipweather.settings.ClockFont
import sk.bucala.flipweather.settings.WidgetSettings
import sk.bucala.flipweather.settings.WidgetStyle
import sk.bucala.flipweather.ui.SearchState
import sk.bucala.flipweather.ui.WeatherViewModel
import sk.bucala.flipweather.ui.overlay.OverlayScene
import sk.bucala.flipweather.ui.overlay.UnlockOverlayPreview
import sk.bucala.flipweather.ui.theme.WidgetThemeMode
import sk.bucala.flipweather.ui.widget.WeatherClockWidget
import sk.bucala.flipweather.ui.widget.WidgetLayout
import sk.bucala.flipweather.ui.widget.labelRes
import java.time.LocalDate
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import java.time.LocalTime

/**
 * Konfiguračná obrazovka: živý náhľad widgetu hore, pod ním všetky nastavenia.
 * Každá zmena sa hneď ukladá (DataStore) a prejaví v náhľade.
 */
@Composable
fun SettingsScreen(viewModel: WeatherViewModel) {
    val settings by viewModel.widgetSettings.collectAsStateWithLifecycle()
    val snapshot by viewModel.snapshot.collectAsStateWithLifecycle()
    var liveData by rememberSaveable { mutableStateOf(true) }
    var sampleCondition by rememberSaveable { mutableStateOf(WeatherCondition.RAIN) }
    var secondsDemo by rememberSaveable { mutableStateOf(false) }
    val update = viewModel::updateWidgetSettings

    val now by rememberTicker()
    val sample = SampleWeather.bratislava(sampleCondition)
    val weather = if (liveData) snapshot ?: sample else sample
    val font = rememberClockFont(settings.clockFont, settings.customFontPath)

    LocationPermissionEffect(enabled = liveData, onResult = { viewModel.refresh(force = true) })
    LifecycleResumeEffect(liveData) {
        if (liveData) viewModel.refresh()
        onPauseOrDispose { }
    }

    val context = LocalContext.current
    val placed by viewModel.placedWidgets.collectAsStateWithLifecycle()
    val own by viewModel.ownWidgets.collectAsStateWithLifecycle()
    val target by viewModel.editTarget.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        viewModel.setPlacedWidgets(HomeWidgets.widgetIds(context).toList())
        onPauseOrDispose { }
    }
    var realPreview by rememberSaveable { mutableStateOf(true) }

    var previewScene by remember { mutableStateOf<OverlayScene?>(null) }
    var funPreview by remember { mutableStateOf<FunPreviewRequest?>(null) }
    var funPreviewSerial by remember { mutableIntStateOf(0) }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().background(Color(0xFF0E1116))) {
            val configuration = LocalConfiguration.current
            val tablet = isTablet(settings.deviceMode, configuration.smallestScreenWidthDp)
            // Široký displej (tablet na šírku): náhľad vľavo, nastavenia vpravo.
            val twoPane = configuration.screenWidthDp >= TWO_PANE_MIN_WIDTH_DP
            val preview: @Composable (Modifier) -> Unit = { modifier ->
                Box(
                    modifier
                        .wallpaper()
                        .statusBarsPadding()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val cell = previewCellDp(settings.layout, tablet)
                    WidgetPreview(cell) {
                        if (realPreview && funPreview == null) {
                            RealWidgetPreview(settings, weather, cell.width, cell.height)
                        } else WeatherClockWidget(
                            settings = WidgetColors.resolve(context, settings),
                            clockFont = font.family,
                            clockFontWeight = font.weight,
                            digitHeightEm = font.digitHeightEm,
                            time = now,
                            date = LocalDate.now(),
                            weather = weather,
                            tablet = tablet,
                            secondsDemo = secondsDemo,
                            canCrop = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
                            modifier = Modifier.fillMaxSize(),
                        )
                        FunPreviewOverlay(
                            settings = settings,
                            request = funPreview,
                            widthDp = cell.width,
                            heightDp = cell.height,
                            onDone = { funPreview = null },
                        )
                    }
                }
            }
            val settingsColumn: @Composable (Modifier) -> Unit = { modifier ->
                Column(
                    modifier
                        .verticalScroll(rememberScrollState())
                        .then(if (twoPane) Modifier.statusBarsPadding() else Modifier)
                        .navigationBarsPadding()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    WidgetTargetSection(
                        placed = placed,
                        own = own,
                        target = target,
                        onSelect = viewModel::editWidget,
                        onReset = viewModel::resetWidget,
                    )
                    Section(stringResource(R.string.settings_appearance)) {
                        Label(stringResource(R.string.preview_mode))
                        ChipRow(
                            listOf(true, false),
                            selected = realPreview,
                            label = { stringResource(if (it) R.string.preview_real else R.string.preview_animated) },
                            onSelect = { realPreview = it },
                        )
                        Text(
                            stringResource(if (realPreview) R.string.preview_real_hint else R.string.preview_animated_hint),
                            color = Color(0x99FFFFFF),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Label(stringResource(R.string.settings_style))
                        ChipRow(
                            WidgetStyle.entries,
                            selected = settings.style,
                            label = {
                                stringResource(if (it == WidgetStyle.SIMPLE) R.string.style_simple else R.string.style_flip)
                            },
                            onSelect = { s -> update { it.copy(style = s) } },
                        )
                        Label(stringResource(R.string.demo_layout))
                        ChipRow(
                            WidgetLayout.entries,
                            selected = settings.layout,
                            label = {
                                when (it) {
                                    WidgetLayout.COMPACT -> stringResource(R.string.demo_layout_compact)
                                    WidgetLayout.STANDARD -> stringResource(R.string.demo_layout_standard)
                                    WidgetLayout.MAX_AREA -> stringResource(R.string.demo_layout_max)
                                }
                            },
                            onSelect = { l -> update { it.copy(layout = l) } },
                        )
                        Toggle(stringResource(R.string.demo_24h), settings.use24h) { v -> update { it.copy(use24h = v) } }
                        Label(stringResource(R.string.settings_device))
                        ChipRow(
                            DeviceMode.entries,
                            selected = settings.deviceMode,
                            label = {
                                when (it) {
                                    DeviceMode.AUTO -> stringResource(R.string.device_auto)
                                    DeviceMode.PHONE -> stringResource(R.string.device_phone)
                                    DeviceMode.TABLET -> stringResource(R.string.device_tablet)
                                }
                            },
                            onSelect = { m -> update { it.copy(deviceMode = m) } },
                        )
                        Text(stringResource(R.string.device_hint), color = Color(0x99FFFFFF), style = MaterialTheme.typography.bodySmall)
                    }

                    ContentSettings(settings, update)

                    if (settings.style == WidgetStyle.SIMPLE) {
                        SimpleClockSettings(settings, update)
                    } else {
                        Section(stringResource(R.string.settings_flip)) {
                            Label(stringResource(R.string.demo_theme))
                            ChipRow(
                                WidgetThemeMode.entries,
                                selected = settings.theme,
                                label = {
                                    when (it) {
                                        WidgetThemeMode.LIGHT -> stringResource(R.string.demo_theme_light)
                                        WidgetThemeMode.DARK -> stringResource(R.string.demo_theme_dark)
                                        WidgetThemeMode.GLASS -> stringResource(R.string.demo_theme_glass)
                                    }
                                },
                                onSelect = { t -> update { it.copy(theme = t) } },
                            )
                        }
                    }

                    IconsAndPanelSection(settings, update)
                    NightModeSection(settings, weather, update)
                    HomeWidgetSection(settings, update)
                    DetailWindowSection(settings, update)
                    LiveIconSection()
                    FunAnimationSection(settings, update) { mode -> funPreview = FunPreviewRequest(mode, ++funPreviewSerial) }

                    Section(stringResource(R.string.settings_location)) {
                        ChipRow(
                            listOf(true, false),
                            selected = liveData,
                            label = { stringResource(if (it) R.string.data_live else R.string.data_sample) },
                            onSelect = { liveData = it },
                        )
                        if (liveData) {
                            LiveDataControls(viewModel)
                        } else {
                            ChipRow(
                                WeatherCondition.entries,
                                selected = sampleCondition,
                                label = { stringResource(it.labelRes()) },
                                onSelect = { sampleCondition = it },
                            )
                        }
                    }

                    UnlockAnimationSection(
                        settings = settings,
                        update = update,
                        currentScene = previewScene ?: OverlayScene.of(weather.current.condition, weather.current.isDay),
                        onPreview = { previewScene = it },
                    )

                    Section(stringResource(R.string.settings_updates)) {
                        Label(stringResource(R.string.settings_refresh_interval))
                        ChipRow(
                            WidgetSettings.REFRESH_INTERVALS,
                            selected = settings.refreshIntervalMinutes,
                            label = { stringResource(R.string.minutes_value, it) },
                            onSelect = { m -> update { it.copy(refreshIntervalMinutes = m) } },
                        )
                        Toggle(stringResource(R.string.demo_seconds), secondsDemo) { secondsDemo = it }
                    }

                    BackupSection(viewModel)

                    Text(
                        stringResource(R.string.app_version, stringResource(R.string.app_name), BuildConfig.VERSION_NAME),
                        color = Color(0x66FFFFFF),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )
                }
            }

            if (twoPane) {
                Row(Modifier.fillMaxSize()) {
                    preview(Modifier.weight(1f).fillMaxHeight())
                    settingsColumn(Modifier.weight(1f).fillMaxHeight())
                }
            } else {
                // Náhľad ostáva hore, nastavenia sa posúvajú pod ním.
                preview(Modifier.fillMaxWidth())
                settingsColumn(Modifier.fillMaxSize())
            }
        }
        // Prehranie animácie odomknutia priamo v aplikácii (rovnaká scéna ako systémový overlay).
        previewScene?.let { scene ->
            UnlockOverlayPreview(scene, onFinished = { previewScene = null })
        }
    }
}

/** Font, šírka písma, rozloženie času, oddeľovač a farby hodín/minút. */
@Composable
private fun SimpleClockSettings(settings: WidgetSettings, update: ((WidgetSettings) -> WidgetSettings) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var fontError by remember { mutableStateOf(false) }
    val pickFont = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val path = ClockFonts.importCustomFont(context, uri)
            fontError = path == null
            if (path != null) update { it.withFont(ClockFont.CUSTOM, path) }
        }
    }

    Section(stringResource(R.string.settings_clock)) {
        Label(stringResource(R.string.settings_alignment))
        ChipRow(
            ClockAlignment.entries,
            selected = settings.alignment,
            label = {
                when (it) {
                    ClockAlignment.CENTER -> stringResource(R.string.align_center)
                    ClockAlignment.START -> stringResource(R.string.align_start)
                    ClockAlignment.START_WITH_DATE -> stringResource(R.string.align_start_date)
                    ClockAlignment.STACKED -> stringResource(R.string.align_stacked)
                }
            },
            onSelect = { a -> update { it.copy(alignment = a) } },
        )

        Label(stringResource(R.string.settings_font))
        ChipRow(
            ClockFont.entries,
            selected = settings.clockFont,
            label = { stringResource(it.labelRes()) },
            onSelect = { f ->
                if (f == ClockFont.CUSTOM && settings.customFontPath == null) {
                    pickFont.launch(arrayOf("font/*", "application/x-font-ttf", "application/x-font-otf", "application/octet-stream"))
                } else {
                    update { it.withFont(f) }
                }
            },
        )
        if (settings.clockFont == ClockFont.CUSTOM) {
            TextButton(onClick = {
                pickFont.launch(arrayOf("font/*", "application/x-font-ttf", "application/x-font-otf", "application/octet-stream"))
            }) { Text(stringResource(R.string.font_pick_file)) }
        }
        if (fontError) {
            Text(stringResource(R.string.font_invalid), color = Color(0xFFFF8A80), style = MaterialTheme.typography.bodySmall)
        }
        Text(stringResource(R.string.font_lockscreen_hint), color = Color(0x99FFFFFF), style = MaterialTheme.typography.bodySmall)

        Label(stringResource(R.string.settings_font_width, (settings.fontWidth * 100).toInt()))
        Slider(
            value = settings.fontWidth,
            onValueChange = { w -> update { it.copy(fontWidth = (w * 100).toInt() / 100f) } },
            valueRange = WidgetSettings.MIN_FONT_WIDTH..WidgetSettings.MAX_FONT_WIDTH,
        )
        Toggle(stringResource(R.string.settings_separator), settings.showSeparator) { v -> update { it.copy(showSeparator = v) } }

        HorizontalDivider(color = Color(0x22FFFFFF))
        MaterialYouToggle(settings, update)
        if (!(settings.materialYou && WidgetColors.available)) {
            ColorPicker(stringResource(R.string.settings_hour_color), settings.hourColor, { c -> update { it.copy(hourColor = c) } })
            ColorPicker(stringResource(R.string.settings_minute_color), settings.minuteColor, { c -> update { it.copy(minuteColor = c) } })
        }
    }
}

/**
 * Obsah widgetu: čo je pod hodinami (počasie, predpoveď, detaily), režim „iba hodiny"
 * a veľkosť hodín. Platí pre oba štýly aj pre widget na ploche.
 */
@Composable
private fun ContentSettings(settings: WidgetSettings, update: ((WidgetSettings) -> WidgetSettings) -> Unit) {
    Section(stringResource(R.string.settings_content)) {
        Toggle(stringResource(R.string.content_clock_only), settings.clockOnly) { v -> update { it.copy(clockOnly = v) } }
        if (!settings.clockOnly) {
            VisibilityRow(stringResource(R.string.content_weather), settings.showWeather) { v -> update { it.copy(showWeather = v) } }
            VisibilityRow(stringResource(R.string.content_forecast), settings.showForecast) { v -> update { it.copy(showForecast = v) } }
            VisibilityRow(stringResource(R.string.content_details), settings.showDetails) { v -> update { it.copy(showDetails = v) } }
            Text(stringResource(R.string.content_auto_hint), color = Color(0x99FFFFFF), style = MaterialTheme.typography.bodySmall)
        }
        Label(stringResource(R.string.settings_clock_size, (settings.clockSize * 100).toInt()))
        Slider(
            value = settings.clockSize,
            onValueChange = { v -> update { it.copy(clockSize = (v * 100).toInt() / 100f) } },
            valueRange = WidgetSettings.MIN_CLOCK_SIZE..WidgetSettings.MAX_CLOCK_SIZE,
        )
    }
}

@Composable
private fun VisibilityRow(title: String, value: ExtraVisibility, onChange: (ExtraVisibility) -> Unit) {
    Label(title)
    ChipRow(
        ExtraVisibility.entries,
        selected = value,
        label = {
            when (it) {
                ExtraVisibility.AUTO -> stringResource(R.string.visibility_auto)
                ExtraVisibility.SHOW -> stringResource(R.string.visibility_show)
                ExtraVisibility.HIDE -> stringResource(R.string.visibility_hide)
            }
        },
        onSelect = onChange,
    )
}

/**
 * Náhľad v skutočnom pomere bunky widgetu ([cell], dp). Ak je širší ako dostupné miesto,
 * celý sa zmenší (graphicsLayer) – rozloženie vnútri ostáva presne ako na ploche.
 */
@Composable
private fun WidgetPreview(cell: CellSizeDp, content: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val scale = minOf(1f, maxWidth.value / cell.width)
        Box(Modifier.size((cell.width * scale).dp, (cell.height * scale).dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .requiredSize(cell.width.dp, cell.height.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    },
            ) { content() }
        }
    }
}

private const val TWO_PANE_MIN_WIDTH_DP = 700

internal fun ClockFont.labelRes(): Int = when (this) {
    ClockFont.LOCKSCREEN -> R.string.font_lockscreen
    ClockFont.ANTON -> R.string.font_anton
    ClockFont.BEBAS_NEUE -> R.string.font_bebas
    ClockFont.LEAGUE_GOTHIC -> R.string.font_league_gothic
    ClockFont.BIG_SHOULDERS -> R.string.font_big_shoulders
    ClockFont.SYSTEM_CONDENSED -> R.string.font_system
    ClockFont.OSWALD -> R.string.font_oswald
    ClockFont.TEKO -> R.string.font_teko
    ClockFont.BARLOW_CONDENSED -> R.string.font_barlow
    ClockFont.SAIRA_CONDENSED -> R.string.font_saira
    ClockFont.ORBITRON -> R.string.font_orbitron
    ClockFont.CUSTOM -> R.string.font_custom
}

@Composable
internal fun Section(title: String, content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Color(0xFF1A1F27), MaterialTheme.shapes.large)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(title, color = Color.White, style = MaterialTheme.typography.titleMedium)
        content()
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

/**
 * Aktuálny čas zarovnaný na celé sekundy (karty preklopia len pri zmene zobrazenej hodnoty).
 * Tiká iba pri viditeľnom okne – pri zhasnutom displeji sa korutina úplne uspí.
 */
@Composable
private fun rememberTicker() = remember { mutableStateOf(LocalTime.now()) }.also { state ->
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val t = LocalTime.now()
                state.value = t.withNano(0)
                delay(1000L - t.nano / 1_000_000L)
            }
        }
    }
}

/** Náhradná „tapeta" pod náhľadom – aby bolo vidieť sklo aj čitateľnosť textov s tieňom. */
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
internal fun Label(text: String) = Text(text, color = Color.White, style = MaterialTheme.typography.titleSmall)

@Composable
internal fun <T> ChipRow(items: List<T>, selected: T, label: @Composable (T) -> String, onSelect: (T) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { item ->
            FilterChip(selected = item == selected, onClick = { onSelect(item) }, label = { Text(label(item)) })
        }
    }
}

@Composable
internal fun Toggle(text: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text, color = Color.White, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
