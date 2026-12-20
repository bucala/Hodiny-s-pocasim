package sk.bucala.flipweather.ui.settings

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import sk.bucala.flipweather.R
import sk.bucala.flipweather.display.DisplayRefresh
import sk.bucala.flipweather.homewidget.FunDiagnostics
import sk.bucala.flipweather.homewidget.HomeWidgets
import sk.bucala.flipweather.overlay.UnlockOverlay
import sk.bucala.flipweather.settings.FunPosition
import sk.bucala.flipweather.settings.WidgetSettings
import sk.bucala.flipweather.ui.homewidget.FunPreviewMode
import sk.bucala.flipweather.ui.overlay.OverlayScene
import sk.bucala.flipweather.ui.weather.FramePacing
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

private val HintColor = Color(0xB3FFFFFF)
private val WarningColor = Color(0xFFFFB38A)

/** Widget na ploche: pripnutie a vysvetlenie, ako sa prispôsobí veľkosti. */
@Composable
internal fun HomeWidgetSection(
    settings: WidgetSettings,
    update: ((WidgetSettings) -> WidgetSettings) -> Unit,
) {
    val context = LocalContext.current
    val manager = remember { AppWidgetManager.getInstance(context) }
    Section(stringResource(R.string.settings_home_widget), info = stringResource(R.string.home_widget_hint)) {
        Toggle(stringResource(R.string.home_animation_toggle), settings.homeAnimation, info = stringResource(R.string.home_animation_hint)) { enabled ->
            update { it.copy(homeAnimation = enabled) }
        }
        // Voľby podľa displeja: TV 60 Hz → Auto/30/60, tablet 90 Hz → …/90, telefón 120 Hz → …/120.
        val choices = remember { FramePacing.choices(DisplayRefresh.supportedHz(context)) }
        Label(stringResource(R.string.animation_hz), info = stringResource(R.string.animation_hz_hint))
        ChipRow(choices, FramePacing.sanitize(settings.animationHz, choices.map { it.toFloat() }), { hz ->
            if (hz == FramePacing.AUTO) stringResource(R.string.animation_hz_auto) else stringResource(R.string.animation_hz_value, hz)
        }) { hz -> update { it.copy(animationHz = hz) } }
        if (manager.isRequestPinAppWidgetSupported) {
            TextButton(onClick = { manager.requestPinAppWidget(HomeWidgets.component(context), null, null) }) {
                Text(stringResource(R.string.home_widget_add))
            }
        }
    }
}

/** Hodinové prekvapenie (GIF na widgete): zapnutie, poloha, veľkosť, priebeh a interval. */
@Composable
internal fun FunAnimationSection(
    settings: WidgetSettings,
    update: ((WidgetSettings) -> WidgetSettings) -> Unit,
    onPreview: (FunPreviewMode) -> Unit,
) {
    val context = LocalContext.current
    ToggleSection(
        stringResource(R.string.fun_anim_section),
        checked = settings.funAnimation,
        onChange = { enabled ->
            update { it.copy(funAnimation = enabled) }
            if (enabled) onPreview(FunPreviewMode.PLACEMENT)
        },
        info = stringResource(R.string.fun_anim_hint),
    ) {

        Label(stringResource(R.string.fun_anim_position))
        ChipRow(FunPosition.entries, settings.funPosition, { stringResource(it.labelRes()) }) { p ->
            update { it.copy(funPosition = p) }
            onPreview(FunPreviewMode.PLACEMENT)
        }

        Label(stringResource(R.string.fun_anim_size, (settings.funSize * 100).roundToInt()), info = stringResource(R.string.fun_anim_preview_hint))
        Slider(
            value = settings.funSize,
            onValueChange = { v ->
                update { it.copy(funSize = (v * 100).roundToInt() / 100f) }
                onPreview(FunPreviewMode.PLACEMENT)
            },
            valueRange = WidgetSettings.MIN_FUN_SIZE..WidgetSettings.MAX_FUN_SIZE,
        )

        Label(stringResource(R.string.fun_anim_fade, settings.funFadeS))
        Slider(
            value = settings.funFadeS,
            onValueChange = { v -> update { it.copy(funFadeS = (v * 2).roundToInt() / 2f) } },
            valueRange = WidgetSettings.MIN_FUN_FADE_S..WidgetSettings.MAX_FUN_FADE_S,
            steps = ((WidgetSettings.MAX_FUN_FADE_S - WidgetSettings.MIN_FUN_FADE_S) * 2).roundToInt() - 1,
        )

        Label(stringResource(R.string.fun_anim_cycles, settings.funCycles))
        Slider(
            value = settings.funCycles.toFloat(),
            onValueChange = { v -> update { it.copy(funCycles = v.roundToInt()) } },
            valueRange = WidgetSettings.MIN_FUN_CYCLES.toFloat()..WidgetSettings.MAX_FUN_CYCLES.toFloat(),
            steps = WidgetSettings.MAX_FUN_CYCLES - WidgetSettings.MIN_FUN_CYCLES - 1,
        )

        Label(stringResource(R.string.fun_anim_interval))
        ChipRow(WidgetSettings.FUN_INTERVALS, settings.funIntervalMin, { intervalLabel(it) }) { m ->
            update { it.copy(funIntervalMin = m) }
        }

        Toggle(stringResource(R.string.fun_anim_easter_egg), settings.funEasterEgg, info = stringResource(R.string.fun_anim_easter_egg_hint)) { enabled ->
            update { it.copy(funEasterEgg = enabled) }
        }
        if (settings.funEasterEgg) {
            Label(stringResource(R.string.fun_anim_taps, settings.funTapCount))
            Slider(
                value = settings.funTapCount.toFloat(),
                onValueChange = { v -> update { it.copy(funTapCount = v.roundToInt()) } },
                valueRange = WidgetSettings.MIN_FUN_TAPS.toFloat()..WidgetSettings.MAX_FUN_TAPS.toFloat(),
                steps = WidgetSettings.MAX_FUN_TAPS - WidgetSettings.MIN_FUN_TAPS - 1,
            )
            FunDiagnosticsText()
        }

        TextButton(onClick = {
            onPreview(FunPreviewMode.FULL)
            HomeWidgets.playFunNow(context)
        }) {
            Text(stringResource(R.string.fun_anim_play))
        }
    }
}

/** Diagnostika easter eggu: posledný ťuk na widget a výsledok posledného spustenia. */
@Composable
private fun FunDiagnosticsText() {
    val context = LocalContext.current
    var diag by remember { mutableStateOf(FunDiagnostics.read(context)) }
    LifecycleResumeEffect(Unit) {
        diag = FunDiagnostics.read(context)
        onPauseOrDispose { }
    }
    val fmt = remember { DateTimeFormatter.ofPattern("d.M. HH:mm:ss") }
    fun time(ms: Long) = fmt.format(Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()))
    val tap = if (diag.lastTapMs == 0L) stringResource(R.string.fun_diag_no_tap)
    else stringResource(R.string.fun_diag_tap, time(diag.lastTapMs), diag.tapInSeries, diag.tapTarget)
    val result = diag.result?.let { r ->
        val at = time(diag.lastResultMs)
        when (r) {
            FunDiagnostics.Result.SHOWN -> stringResource(R.string.fun_diag_shown, at)
            FunDiagnostics.Result.FALLBACK_STATIC -> stringResource(R.string.fun_diag_fallback, at, diag.detail.orEmpty())
            FunDiagnostics.Result.DISABLED -> stringResource(R.string.fun_diag_disabled, at)
            FunDiagnostics.Result.NO_FRAMES -> stringResource(R.string.fun_diag_no_frames, at)
        }
    }
    val live = if (diag.liveFrames < 0) null
    else stringResource(R.string.fun_diag_live, time(diag.liveAtMs), diag.liveFrames)
    Text(listOfNotNull(tap, result, live).joinToString("\n"), color = HintColor)
}

@Composable
private fun intervalLabel(minutes: Int): String =
    if (minutes < 60) stringResource(R.string.fun_anim_every_min, minutes)
    else stringResource(R.string.fun_anim_every_hours, minutes / 60)

private fun FunPosition.labelRes(): Int = when (this) {
    FunPosition.BOTTOM_END -> R.string.fun_pos_bottom_end
    FunPosition.BOTTOM_CENTER -> R.string.fun_pos_bottom_center
    FunPosition.BOTTOM_START -> R.string.fun_pos_bottom_start
    FunPosition.TOP_END -> R.string.fun_pos_top_end
}

/**
 * Fullscreen animácia pri odomknutí: prepínač, povolenie „Zobrazovať cez iné aplikácie",
 * tip pre Xiaomi/HyperOS a prehranie ľubovoľnej scény priamo v aplikácii.
 */
@Composable
internal fun UnlockAnimationSection(
    settings: WidgetSettings,
    update: ((WidgetSettings) -> WidgetSettings) -> Unit,
    currentScene: OverlayScene,
    onPreview: (OverlayScene) -> Unit,
) {
    val context = LocalContext.current
    var overlayGranted by remember { mutableStateOf(UnlockOverlay.canDrawOverlays(context)) }
    // Po návrate zo systémových nastavení skontroluje povolenie znova.
    LifecycleResumeEffect(Unit) {
        overlayGranted = UnlockOverlay.canDrawOverlays(context)
        onPauseOrDispose { }
    }
    // Aplikácia je v popredí → smie spustiť / zastaviť foreground službu.
    LaunchedEffect(settings.unlockAnimation, overlayGranted) {
        UnlockOverlay.sync(context, settings.unlockAnimation)
    }
    // Notifikácia služby je tichá; bez povolenia sa len nezobrazí (služba beží aj tak).
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    ToggleSection(
        stringResource(R.string.settings_unlock),
        checked = settings.unlockAnimation,
        onChange = { enabled ->
            update { it.copy(unlockAnimation = enabled) }
            if (enabled) {
                if (!UnlockOverlay.canDrawOverlays(context)) {
                    context.startActivity(UnlockOverlay.permissionIntent(context))
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) {
                    notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        },
        info = stringResource(R.string.unlock_hint),
    ) {
        if (!overlayGranted) {
            Text(stringResource(R.string.unlock_permission_missing), color = WarningColor)
            TextButton(onClick = { context.startActivity(UnlockOverlay.permissionIntent(context)) }) {
                Text(stringResource(R.string.unlock_grant))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { runCatching { context.startActivity(UnlockOverlay.batterySettingsIntent()) } }) {
                Text(stringResource(R.string.unlock_battery))
            }
            InfoDot(stringResource(R.string.unlock_battery), stringResource(R.string.unlock_battery_hint))
        }
        Label(stringResource(R.string.unlock_try))
        ChipRow(
            OverlayScene.entries,
            selected = currentScene,
            label = { stringResource(it.labelRes()) },
            onSelect = onPreview,
        )
    }
}

internal fun OverlayScene.labelRes(): Int = when (this) {
    OverlayScene.SUN -> R.string.scene_sun
    OverlayScene.MOON -> R.string.scene_moon
    OverlayScene.CLOUDS -> R.string.scene_clouds
    OverlayScene.FOG -> R.string.scene_fog
    OverlayScene.DRIZZLE -> R.string.scene_drizzle
    OverlayScene.RAIN -> R.string.scene_rain
    OverlayScene.STORM -> R.string.scene_storm
    OverlayScene.SNOW -> R.string.scene_snow
}
