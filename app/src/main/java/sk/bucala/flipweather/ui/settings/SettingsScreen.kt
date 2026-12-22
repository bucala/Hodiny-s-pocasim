package sk.bucala.flipweather.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import sk.bucala.flipweather.BuildConfig
import sk.bucala.flipweather.R
import sk.bucala.flipweather.data.RefreshResult
import sk.bucala.flipweather.data.SampleWeather
import sk.bucala.flipweather.data.model.GeoLocation
import sk.bucala.flipweather.data.model.LocationMode
import sk.bucala.flipweather.data.model.WeatherCondition
import sk.bucala.flipweather.data.model.WeatherSnapshot
import sk.bucala.flipweather.homewidget.HomeWidgets
import sk.bucala.flipweather.homewidget.WidgetColors
import sk.bucala.flipweather.overlay.UnlockOverlay
import sk.bucala.flipweather.settings.ClockAlignment
import sk.bucala.flipweather.settings.ClockFont
import sk.bucala.flipweather.settings.DeviceMode
import sk.bucala.flipweather.settings.ExtraVisibility
import sk.bucala.flipweather.settings.WidgetSettings
import sk.bucala.flipweather.settings.WidgetStyle
import sk.bucala.flipweather.ui.SearchState
import sk.bucala.flipweather.ui.WeatherViewModel
import sk.bucala.flipweather.ui.homewidget.CellSizeDp
import sk.bucala.flipweather.ui.homewidget.FunPreviewOverlay
import sk.bucala.flipweather.ui.homewidget.FunPreviewRequest
import sk.bucala.flipweather.ui.homewidget.isTablet
import sk.bucala.flipweather.ui.homewidget.previewCellDp
import sk.bucala.flipweather.ui.overlay.OverlayScene
import sk.bucala.flipweather.ui.overlay.UnlockOverlayPreview
import sk.bucala.flipweather.ui.theme.WidgetThemeMode
import sk.bucala.flipweather.ui.widget.WidgetLayout
import sk.bucala.flipweather.ui.widget.labelRes

/** Skupiny nastavení – spodná lišta (telefón) alebo bočná lišta (široký displej). */
private enum class SettingsTab(val title: Int, val icon: () -> ImageVector) {
    CLOCK(R.string.tab_clock, { SettingsIcons.Clock }),
    COLORS(R.string.tab_colors, { SettingsIcons.Palette }),
    WEATHER(R.string.tab_weather, { SettingsIcons.Cloud }),
    BEHAVIOR(R.string.tab_behavior, { SettingsIcons.Tune }),
}

/**
 * Konfiguračná obrazovka: živý náhľad widgetu je stále viditeľný, nastavenia sú v štyroch
 * skupinách. Každá zmena sa hneď ukladá (DataStore) a prejaví v náhľade.
 */
@Composable
fun SettingsScreen(viewModel: WeatherViewModel) {
    val settings by viewModel.widgetSettings.collectAsStateWithLifecycle()
    val snapshot by viewModel.snapshot.collectAsStateWithLifecycle()
    val update = viewModel::updateWidgetSettings

    // Náhľad ukazuje skutočné počasie (keď prší, prší); vzorka iba kým nie sú žiadne dáta.
    val weather = snapshot ?: SampleWeather.bratislava(WeatherCondition.CLOUDY)

    val context = LocalContext.current
    var resumed by remember { mutableIntStateOf(0) }
    LocationPermissionEffect(enabled = true, onResult = { viewModel.refresh(force = true) })
    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        viewModel.setPlacedWidgets(HomeWidgets.widgetIds(context).toList())
        resumed++
        onPauseOrDispose { }
    }
    // Aplikácia je v popredí → smie spustiť / zastaviť službu (nezávisle od otvorenej skupiny).
    LaunchedEffect(settings.unlockAnimation, settings.instantClock, settings.style, resumed) {
        UnlockOverlay.sync(context)
    }

    var tab by rememberSaveable { mutableStateOf(SettingsTab.CLOCK) }
    val tabStates = rememberSaveableStateHolder()
    var previewScene by remember { mutableStateOf<OverlayScene?>(null) }
    var funPreview by remember { mutableStateOf<FunPreviewRequest?>(null) }
    var funPreviewSerial by remember { mutableIntStateOf(0) }

    val configuration = LocalConfiguration.current
    val tablet = isTablet(settings.deviceMode, configuration.smallestScreenWidthDp)
    // Široký displej (tablet na šírku, TV): lišta vľavo, náhľad a nastavenia vedľa seba.
    val twoPane = configuration.screenWidthDp >= TWO_PANE_MIN_WIDTH_DP

    val preview: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.extraLarge)
                    .wallpaper()
                    .padding(12.dp),
                contentAlignment = Alignment.Center,
            ) {
                val cell = previewCellDp(settings.layout, tablet)
                // Za náhľadom tá časť tapety, ktorá je za widgetom na ploche (farby sa riadia ňou).
                val backdrop = rememberPreviewBackdrop(settings, cell.width, cell.height)
                val maxHeight = configuration.screenHeightDp * if (twoPane) 0.7f else 0.32f
                WidgetPreview(cell, maxHeight, backdrop) {
                    // Vždy skutočný widget (rovnaké RemoteViews ako na ploche, s animáciami).
                    RealWidgetPreview(settings, weather, cell.width, cell.height, backdrop = backdrop?.sampler)
                    FunPreviewOverlay(
                        settings = settings,
                        request = funPreview,
                        widthDp = cell.width,
                        heightDp = cell.height,
                        onDone = { funPreview = null },
                    )
                }
            }
            // Veľkosť je vlastnosť náhľadu (na ploche ju určuje launcher) → patrí k nemu.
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
        }
    }
    val content: @Composable (Modifier) -> Unit = { modifier ->
        // Každá skupina si pamätá vlastné posunutie.
        tabStates.SaveableStateProvider(tab) {
            Column(
                modifier
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, top = if (twoPane) 16.dp else 0.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (tab) {
                    SettingsTab.CLOCK -> ClockTab(settings, update)
                    SettingsTab.COLORS -> {
                        Section(stringResource(R.string.wallpaper_title)) { WallpaperAdaptSection(settings, update) }
                        if (settings.style == WidgetStyle.SIMPLE) ClockColorsSection(settings, update)
                        PanelSection(settings, update)
                        NightModeSection(settings, weather, update)
                    }
                    SettingsTab.WEATHER -> {
                        Section(stringResource(R.string.settings_location)) { LiveDataControls(viewModel, settings, update) }
                        ContentSettings(settings, update)
                        IconSetSection(settings, update)
                        DetailWindowSection(settings, update)
                    }
                    SettingsTab.BEHAVIOR -> {
                        HomeWidgetSection(settings, update)
                        UnlockAnimationSection(
                            settings = settings,
                            update = update,
                            currentScene = previewScene ?: OverlayScene.of(weather.current.condition, weather.current.isDay),
                            onPreview = { previewScene = it },
                        )
                        FunAnimationSection(settings, update) { mode -> funPreview = FunPreviewRequest(mode, ++funPreviewSerial) }
                        BackupSection(viewModel)
                        Text(
                            stringResource(R.string.app_version, stringResource(R.string.app_name), BuildConfig.VERSION_NAME),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.align(Alignment.CenterHorizontally).padding(8.dp),
                        )
                    }
                }
            }
        }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        if (twoPane) {
            Row(Modifier.fillMaxSize()) {
                NavigationRail {
                    Spacer(Modifier.weight(1f))
                    SettingsTab.entries.forEach { t ->
                        NavigationRailItem(
                            selected = t == tab,
                            onClick = { tab = t },
                            icon = { Icon(t.icon(), contentDescription = null) },
                            label = { Text(stringResource(t.title)) },
                        )
                    }
                    Spacer(Modifier.weight(1f))
                }
                Row(
                    Modifier
                        .weight(1f)
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.End)),
                ) {
                    preview(Modifier.weight(1f).fillMaxHeight())
                    content(Modifier.weight(1f).fillMaxHeight())
                }
            }
        } else {
            // Pri písaní (hľadanie mesta) ustúpi náhľad aj lišta klávesnici.
            val typing = WindowInsets.ime.getBottom(LocalDensity.current) > 0
            Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
                if (!typing) preview(Modifier.fillMaxWidth())
                content(Modifier.fillMaxWidth().weight(1f))
                if (!typing) {
                    NavigationBar {
                        SettingsTab.entries.forEach { t ->
                            NavigationBarItem(
                                selected = t == tab,
                                onClick = { tab = t },
                                icon = { Icon(t.icon(), contentDescription = null) },
                                label = { Text(stringResource(t.title), maxLines = 1) },
                            )
                        }
                    }
                }
            }
        }
    }
    // Prehranie animácie odomknutia priamo v aplikácii (rovnaká scéna ako systémový overlay).
    previewScene?.let { scene ->
        UnlockOverlayPreview(scene, onFinished = { previewScene = null })
    }
}

/** Hodiny: štýl, písmo a rozloženie. */
@Composable
private fun ClockTab(settings: WidgetSettings, update: ((WidgetSettings) -> WidgetSettings) -> Unit) {
    val simple = settings.style == WidgetStyle.SIMPLE
    Section(stringResource(R.string.settings_style)) {
        ChipRow(
            WidgetStyle.entries,
            selected = settings.style,
            label = { stringResource(if (it == WidgetStyle.SIMPLE) R.string.style_simple else R.string.style_flip) },
            onSelect = { s -> update { it.copy(style = s) } },
        )
        if (!simple) {
            Label(stringResource(R.string.demo_theme))
            FlipThemeRow(settings, update)
        }
        Toggle(stringResource(R.string.demo_24h), settings.use24h) { v -> update { it.copy(use24h = v) } }
    }
    if (simple) FontSection(settings, update)
    Section(stringResource(R.string.settings_arrangement)) {
        SettingSlider(
            label = { stringResource(R.string.settings_clock_size, (it * 100).roundToInt()) },
            value = settings.clockSize,
            range = WidgetSettings.MIN_CLOCK_SIZE..WidgetSettings.MAX_CLOCK_SIZE,
            step = 0.01f,
        ) { v -> update { it.copy(clockSize = v) } }
        if (simple) {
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
            Toggle(stringResource(R.string.settings_separator), settings.showSeparator) { v -> update { it.copy(showSeparator = v) } }
        }
        Label(stringResource(R.string.settings_device), info = stringResource(R.string.device_hint))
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
    }
}

/** Téma preklápacích kariet. */
@Composable
internal fun FlipThemeRow(settings: WidgetSettings, update: ((WidgetSettings) -> WidgetSettings) -> Unit) = ChipRow(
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

/** Font (karty s ukážkou číslic), vlastný súbor a šírka písma. */
@Composable
private fun FontSection(settings: WidgetSettings, update: ((WidgetSettings) -> WidgetSettings) -> Unit) {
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
    fun pick() = pickFont.launch(arrayOf("font/*", "application/x-font-ttf", "application/x-font-otf", "application/octet-stream"))

    Section(stringResource(R.string.settings_font), info = stringResource(R.string.font_lockscreen_hint)) {
        FontRow(ClockFont.entries, settings) { f ->
            if (f == ClockFont.CUSTOM && settings.customFontPath == null) pick() else update { it.withFont(f) }
        }
        if (settings.clockFont == ClockFont.CUSTOM) {
            OutlinedButton(onClick = ::pick) { Text(stringResource(R.string.font_pick_file)) }
        }
        if (fontError) HintText(stringResource(R.string.font_invalid), warning = true)
        SettingSlider(
            label = { stringResource(R.string.settings_font_width, (it * 100).roundToInt()) },
            value = settings.fontWidth,
            range = WidgetSettings.MIN_FONT_WIDTH..WidgetSettings.MAX_FONT_WIDTH,
            step = 0.01f,
        ) { w -> update { it.copy(fontWidth = w) } }
    }
}

/** Fonty ako karty: číslice sú priamo v danom fonte. */
@Composable
internal fun FontRow(fonts: List<ClockFont>, settings: WidgetSettings, onSelect: (ClockFont) -> Unit) {
    val start = remember { fonts.indexOf(settings.clockFont).coerceAtLeast(0) }
    LazyRow(state = rememberLazyListState(start), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(fonts) { font ->
            val selected = font == settings.clockFont
            Surface(
                selected = selected,
                onClick = { onSelect(font) },
                modifier = Modifier.size(112.dp, 84.dp),
                shape = MaterialTheme.shapes.large,
                color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
            ) {
                Column(
                    Modifier.padding(horizontal = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    val spec = rememberClockFont(font, settings.customFontPath)
                    Text("12:34", fontFamily = spec.family, fontWeight = spec.weight, fontSize = 30.sp, lineHeight = 40.sp, maxLines = 1, softWrap = false)
                    Text(
                        stringResource(font.labelRes()),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** Farby hodín a minút (jednoduchý dizajn). */
@Composable
private fun ClockColorsSection(settings: WidgetSettings, update: ((WidgetSettings) -> WidgetSettings) -> Unit) {
    Section(stringResource(R.string.settings_clock_colors)) {
        MaterialYouToggle(settings, update)
        if (!(settings.materialYou && WidgetColors.available)) {
            ColorPicker(stringResource(R.string.settings_hour_color), settings.hourColor, { c -> update { it.copy(hourColor = c) } })
            ColorPicker(stringResource(R.string.settings_minute_color), settings.minuteColor, { c -> update { it.copy(minuteColor = c) } })
        }
    }
}

/** Obsah widgetu: čo je pod hodinami (počasie, predpoveď, detaily) alebo iba hodiny. */
@Composable
private fun ContentSettings(settings: WidgetSettings, update: ((WidgetSettings) -> WidgetSettings) -> Unit) {
    Section(stringResource(R.string.settings_content), info = stringResource(R.string.content_auto_hint)) {
        Toggle(stringResource(R.string.content_clock_only), settings.clockOnly) { v -> update { it.copy(clockOnly = v) } }
        if (!settings.clockOnly) {
            VisibilityRow(stringResource(R.string.content_weather), settings.showWeather) { v -> update { it.copy(showWeather = v) } }
            VisibilityRow(stringResource(R.string.content_forecast), settings.showForecast) { v -> update { it.copy(showForecast = v) } }
            VisibilityRow(stringResource(R.string.content_details), settings.showDetails) { v -> update { it.copy(showDetails = v) } }
        }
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
 * Náhľad v skutočnom pomere bunky widgetu ([cell], dp). Ak je väčší ako dostupné miesto,
 * celý sa zmenší (graphicsLayer) – rozloženie vnútri ostáva presne ako na ploche.
 */
@Composable
internal fun WidgetPreview(cell: CellSizeDp, maxHeightDp: Float, backdrop: PreviewBackdrop? = null, content: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val scale = minOf(1f, maxWidth.value / cell.width, maxHeightDp / cell.height)
        Box(Modifier.size((cell.width * scale).dp, (cell.height * scale).dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .requiredSize(cell.width.dp, cell.height.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .previewBackdrop(backdrop),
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


/** Stav dát, výber polohy (zariadenie / vyhľadávanie / nedávne mestá) a obnovenie. */
@Composable
private fun LiveDataControls(
    viewModel: WeatherViewModel,
    widget: WidgetSettings,
    update: ((WidgetSettings) -> WidgetSettings) -> Unit,
) {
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
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        if (refreshing) {
            CircularProgressIndicator(Modifier.padding(14.dp).size(20.dp), strokeWidth = 2.dp)
        } else {
            IconButton(onClick = { viewModel.refresh(force = true) }) {
                Icon(SettingsIcons.Refresh, contentDescription = stringResource(R.string.refresh))
            }
        }
    }

    FilterChip(
        selected = settings.mode == LocationMode.AUTO,
        onClick = { viewModel.useDeviceLocation() },
        label = { Text(stringResource(R.string.location_device)) },
        leadingIcon = { Icon(SettingsIcons.Place, contentDescription = null, modifier = Modifier.size(18.dp)) },
    )
    if (settings.mode == LocationMode.AUTO && lastResult == RefreshResult.NoLocation) {
        HintText(stringResource(R.string.location_permission_needed), warning = true)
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
        is SearchState.Error -> HintText(stringResource(R.string.status_failed, s.message), warning = true)
        is SearchState.Results -> {
            if (s.items.isEmpty()) HintText(stringResource(R.string.search_no_results))
            s.items.forEach { place ->
                Text(
                    place.displayName(),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            query = ""
                            viewModel.selectCity(place)
                        }
                        .padding(vertical = 14.dp),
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

    Label(stringResource(R.string.settings_refresh_interval))
    ChipRow(
        WidgetSettings.REFRESH_INTERVALS,
        selected = widget.refreshIntervalMinutes,
        label = { stringResource(R.string.minutes_value, it) },
        onSelect = { m -> update { it.copy(refreshIntervalMinutes = m) } },
    )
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

/** Náhradná „tapeta" pod náhľadom – aby bolo vidieť sklo aj čitateľnosť textov s tieňom. */
internal fun Modifier.wallpaper() = this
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
