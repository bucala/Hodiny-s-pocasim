package sk.bucala.flipweather

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import sk.bucala.flipweather.display.AnimationEnvironment
import sk.bucala.flipweather.homewidget.HomeWidgets
import sk.bucala.flipweather.settings.ClockFont
import sk.bucala.flipweather.settings.IconSet
import sk.bucala.flipweather.settings.WidgetSettings
import sk.bucala.flipweather.settings.WidgetStyle
import sk.bucala.flipweather.ui.homewidget.isTablet
import sk.bucala.flipweather.ui.homewidget.previewCellDp
import sk.bucala.flipweather.ui.settings.ChipRow
import sk.bucala.flipweather.ui.settings.Label
import sk.bucala.flipweather.ui.settings.RealWidgetPreview
import sk.bucala.flipweather.ui.settings.Section
import sk.bucala.flipweather.ui.settings.labelRes
import sk.bucala.flipweather.ui.settings.previewBackdrop
import sk.bucala.flipweather.ui.settings.rememberPreviewBackdrop
import sk.bucala.flipweather.ui.theme.WidgetThemeMode

/**
 * Obrazovka pri pridaní widgetu na plochu (a pri „Upraviť widget"): štýl, font, téma a ikony
 * so skutočným náhľadom. Widget dostane vlastný vzhľad, alebo ostane so spoločným.
 */
class WidgetConfigureActivity : ComponentActivity() {

    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        widgetId = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        // Zrušenie (späť) = launcher widget nepridá.
        setResult(RESULT_CANCELED, resultIntent())
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        enableEdgeToEdge()
        val container = (application as FlipWeatherApp).container
        setContent {
            val settings by container.settingsStore.settings.collectAsState(initial = null)
            AnimationEnvironment(settings?.animationHz ?: 0) {
                MaterialTheme(colorScheme = darkColorScheme()) {
                    ConfigureScreen(container)
                }
            }
        }
    }

    private fun resultIntent() = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)

    @Composable
    private fun ConfigureScreen(container: AppContainer) {
        val scope = rememberCoroutineScope()
        val snapshot by container.repository.snapshot.collectAsState(initial = null)
        var draft by remember { mutableStateOf<WidgetSettings?>(null) }
        var own by remember { mutableStateOf(true) }
        LaunchedEffect(Unit) {
            val store = container.settingsStore
            val existing = store.perWidget.first()[widgetId]
            val global = store.settings.first()
            // Nový widget začína vlastným vzhľadom podľa spoločného; upravovaný si ponechá svoj.
            draft = existing?.let(global::withAppearanceOf) ?: global
            own = existing != null || HomeWidgets.widgetIds(this@WidgetConfigureActivity).size > 1
        }
        val settings = draft ?: return
        val update: ((WidgetSettings) -> WidgetSettings) -> Unit = { t -> draft = t(settings) }
        val configuration = LocalConfiguration.current
        val tablet = isTablet(settings.deviceMode, configuration.smallestScreenWidthDp)

        Column(Modifier.fillMaxSize().background(Color(0xFF0E1116))) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color(0xFF1F3B5C), Color(0xFF3E6E8E), Color(0xFFB98A6A))))
                    .statusBarsPadding()
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                val cell = previewCellDp(settings.layout, tablet)
                // Za náhľadom tapeta, ktorá je na ploche za týmto widgetom.
                val backdrop = rememberPreviewBackdrop(settings, cell.width, cell.height, widgetId)
                BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    val scale = minOf(1f, maxWidth.value / cell.width)
                    Box(Modifier.size((cell.width * scale).dp, (cell.height * scale).dp), contentAlignment = Alignment.Center) {
                        Box(
                            Modifier
                                .requiredSize(cell.width.dp, cell.height.dp)
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                }
                                .previewBackdrop(backdrop),
                        ) {
                            RealWidgetPreview(settings, snapshot, cell.width, cell.height, backdrop = backdrop?.sampler)
                        }
                    }
                }
            }
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(stringResource(R.string.configure_title), color = Color.White, style = MaterialTheme.typography.headlineSmall)
                Section(stringResource(R.string.configure_appearance)) {
                    ChipRow(
                        listOf(true, false),
                        selected = own,
                        label = { stringResource(if (it) R.string.configure_own else R.string.configure_shared) },
                        onSelect = { own = it },
                    )
                    Text(
                        stringResource(if (own) R.string.configure_own_hint else R.string.configure_shared_hint),
                        color = Color(0x99FFFFFF),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (own) {
                    Section(stringResource(R.string.settings_style)) {
                        ChipRow(
                            WidgetStyle.entries,
                            selected = settings.style,
                            label = { stringResource(if (it == WidgetStyle.SIMPLE) R.string.style_simple else R.string.style_flip) },
                            onSelect = { s -> update { it.copy(style = s) } },
                        )
                        if (settings.style == WidgetStyle.SIMPLE) {
                            Label(stringResource(R.string.settings_font))
                            ChipRow(
                                ClockFont.entries.filter { it != ClockFont.CUSTOM || settings.customFontPath != null },
                                selected = settings.clockFont,
                                label = { stringResource(it.labelRes()) },
                                onSelect = { f -> update { it.withFont(f) } },
                            )
                        } else {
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
                        Label(stringResource(R.string.icons_title))
                        ChipRow(
                            IconSet.entries,
                            selected = settings.iconSet,
                            label = { stringResource(it.labelRes()) },
                            onSelect = { set -> update { it.copy(iconSet = set) } },
                        )
                    }
                    Text(stringResource(R.string.configure_more_hint), color = Color(0x99FFFFFF), style = MaterialTheme.typography.bodySmall)
                }
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
            ) {
                OutlinedButton(onClick = { finish() }) { Text(stringResource(R.string.configure_cancel)) }
                Button(onClick = {
                    scope.launch {
                        val store = container.settingsStore
                        if (own) store.setWidget(widgetId, settings) else store.clearWidget(widgetId)
                        HomeWidgets.update(applicationContext, intArrayOf(widgetId))
                        setResult(RESULT_OK, resultIntent())
                        finish()
                    }
                }) { Text(stringResource(R.string.configure_done)) }
            }
        }
    }
}
