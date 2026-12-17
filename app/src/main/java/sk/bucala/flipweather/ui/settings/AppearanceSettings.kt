package sk.bucala.flipweather.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import sk.bucala.flipweather.BuildConfig
import sk.bucala.flipweather.R
import sk.bucala.flipweather.data.model.WeatherCondition
import sk.bucala.flipweather.data.model.WeatherSnapshot
import sk.bucala.flipweather.homewidget.WidgetColors
import sk.bucala.flipweather.settings.IconSet
import sk.bucala.flipweather.settings.NightMode
import sk.bucala.flipweather.settings.WidgetSettings
import sk.bucala.flipweather.settings.WidgetStyle
import sk.bucala.flipweather.ui.WeatherViewModel
import sk.bucala.flipweather.ui.homewidget.WidgetAppearance
import sk.bucala.flipweather.ui.theme.WidgetThemeMode
import sk.bucala.flipweather.ui.weather.drawWeatherIcon
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val Hint = Color(0x99FFFFFF)

/** Výber, ktorý widget sa upravuje: všetky spolu, alebo jeden s vlastným vzhľadom. */
@Composable
fun WidgetTargetSection(
    placed: List<Int>,
    own: Set<Int>,
    target: Int?,
    onSelect: (Int?) -> Unit,
    onReset: (Int) -> Unit,
) {
    if (placed.isEmpty()) return
    Section(stringResource(R.string.target_title)) {
        val items = listOf<Int?>(null) + placed
        ChipRow(
            items,
            selected = target,
            label = { id ->
                if (id == null) {
                    stringResource(R.string.target_all)
                } else {
                    val n = placed.indexOf(id) + 1
                    if (id in own) stringResource(R.string.target_widget_own, n) else stringResource(R.string.target_widget, n)
                }
            },
            onSelect = onSelect,
        )
        val hint = when {
            target == null -> stringResource(R.string.target_all_hint)
            target in own -> stringResource(R.string.target_own_hint)
            else -> stringResource(R.string.target_shared_hint)
        }
        Text(hint, color = Hint, style = MaterialTheme.typography.bodySmall)
        if (target != null && target in own) {
            TextButton(onClick = { onReset(target) }) { Text(stringResource(R.string.target_reset)) }
        }
    }
}

/** Sada ikon, doska (sklo), farba podľa oblohy, zaoblenie a krytie. */
@Composable
fun IconsAndPanelSection(settings: WidgetSettings, update: ((WidgetSettings) -> WidgetSettings) -> Unit) {
    Section(stringResource(R.string.panel_title)) {
        Label(stringResource(R.string.icons_title))
        ChipRow(
            IconSet.entries,
            selected = settings.iconSet,
            label = { stringResource(it.labelRes()) },
            onSelect = { set -> update { it.copy(iconSet = set) } },
        )
        IconSample(settings.iconSet)
        if (settings.iconSet != IconSet.CURRENT) {
            Text(stringResource(R.string.icons_static_hint), color = Hint, style = MaterialTheme.typography.bodySmall)
        }

        if (settings.style == WidgetStyle.SIMPLE) {
            Toggle(stringResource(R.string.panel_simple), settings.simplePanel) { v -> update { it.copy(simplePanel = v) } }
        }
        val hasPanel = settings.style == WidgetStyle.FLIP || settings.simplePanel
        if (hasPanel) {
            val skyPossible = settings.style == WidgetStyle.SIMPLE || settings.theme == WidgetThemeMode.GLASS
            Toggle(stringResource(R.string.panel_sky), settings.skyBackground && skyPossible) { v ->
                update { it.copy(skyBackground = v, theme = if (v && it.style == WidgetStyle.FLIP) WidgetThemeMode.GLASS else it.theme) }
            }
            Text(stringResource(R.string.panel_sky_hint), color = Hint, style = MaterialTheme.typography.bodySmall)

            Label(stringResource(R.string.panel_corner, (settings.panelCorner * 100).toInt()))
            Slider(
                value = settings.panelCorner,
                onValueChange = { v -> update { it.copy(panelCorner = (v * 20).toInt() / 20f) } },
                valueRange = WidgetSettings.MIN_PANEL_CORNER..WidgetSettings.MAX_PANEL_CORNER,
            )
            Label(stringResource(R.string.panel_opacity, (settings.panelOpacity * 100).toInt()))
            Slider(
                value = settings.panelOpacity,
                onValueChange = { v -> update { it.copy(panelOpacity = (v * 20).toInt() / 20f) } },
                valueRange = WidgetSettings.MIN_PANEL_OPACITY..WidgetSettings.MAX_PANEL_OPACITY,
            )
        }
    }
}

/** Ukážka zvolenej sady: jasno, polojasno, dážď, búrka, sneh. */
@Composable
private fun IconSample(set: IconSet) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(Color(0xFF26303C), RoundedCornerShape(12.dp))
            .padding(8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        listOf(
            WeatherCondition.CLEAR to true,
            WeatherCondition.PARTLY_CLOUDY to true,
            WeatherCondition.RAIN to true,
            WeatherCondition.THUNDERSTORM to true,
            WeatherCondition.SNOW to true,
            WeatherCondition.CLEAR to false,
        ).forEach { (condition, day) ->
            Canvas(Modifier.size(44.dp)) { drawWeatherIcon(set, condition, day, t = 0.35f) }
        }
    }
}

/** Material You (farby z tapety) – časť nastavení hodín jednoduchého štýlu. */
@Composable
fun MaterialYouToggle(settings: WidgetSettings, update: ((WidgetSettings) -> WidgetSettings) -> Unit) {
    if (WidgetColors.available) {
        Toggle(stringResource(R.string.material_you), settings.materialYou) { v -> update { it.copy(materialYou = v) } }
        Text(stringResource(R.string.material_you_hint), color = Hint, style = MaterialTheme.typography.bodySmall)
    } else {
        Text(stringResource(R.string.material_you_unavailable), color = Hint, style = MaterialTheme.typography.bodySmall)
    }
}

/** Nočný režim: stlmenie alebo červený odtieň od západu do východu slnka. */
@Composable
fun NightModeSection(
    settings: WidgetSettings,
    snapshot: WeatherSnapshot?,
    update: ((WidgetSettings) -> WidgetSettings) -> Unit,
) {
    Section(stringResource(R.string.night_title)) {
        ChipRow(
            NightMode.entries,
            selected = settings.nightMode,
            label = {
                when (it) {
                    NightMode.OFF -> stringResource(R.string.night_off)
                    NightMode.DIM -> stringResource(R.string.night_dim)
                    NightMode.RED -> stringResource(R.string.night_red)
                }
            },
            onSelect = { m -> update { it.copy(nightMode = m) } },
        )
        val sun = WidgetAppearance.sunTimes(snapshot, LocalDate.now())
        val f = DateTimeFormatter.ofPattern("H:mm")
        Text(
            stringResource(R.string.night_hint, sun.sunset.format(f), sun.sunrise.format(f)),
            color = Hint,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

/** Export a import nastavení do súboru (napr. pri prechode na nový telefón). */
@Composable
fun BackupSection(viewModel: WeatherViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf<String?>(null) }
    val exported = stringResource(R.string.backup_exported)
    val imported = stringResource(R.string.backup_imported)
    val failed = stringResource(R.string.backup_failed)
    val invalid = stringResource(R.string.backup_invalid)

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            status = runCatching {
                val json = viewModel.exportSettings(BuildConfig.VERSION_NAME)
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(json.toByteArray()) }
                        ?: error("no stream")
                }
            }.fold({ exported }, { failed })
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            status = try {
                val raw = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } ?: error("no stream")
                }
                viewModel.importSettings(raw)
                imported
            } catch (e: IllegalArgumentException) {
                invalid
            } catch (e: Exception) {
                failed
            }
        }
    }

    Section(stringResource(R.string.backup_title)) {
        Text(stringResource(R.string.backup_hint), color = Hint, style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { exportLauncher.launch("my-clock-weather-nastavenia.json") }) {
                Text(stringResource(R.string.backup_export))
            }
            OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }) {
                Text(stringResource(R.string.backup_import))
            }
        }
        status?.let { Text(it, color = Color.White, style = MaterialTheme.typography.bodySmall) }
    }
}

internal fun IconSet.labelRes(): Int = when (this) {
    IconSet.CURRENT -> R.string.icons_current
    IconSet.FLAT -> R.string.icons_flat
    IconSet.LINE -> R.string.icons_line
    IconSet.RETRO -> R.string.icons_retro
}
