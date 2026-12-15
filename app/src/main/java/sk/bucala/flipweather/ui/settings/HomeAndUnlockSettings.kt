package sk.bucala.flipweather.ui.settings

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import sk.bucala.flipweather.R
import sk.bucala.flipweather.homewidget.HomeWidgets
import sk.bucala.flipweather.overlay.UnlockOverlay
import sk.bucala.flipweather.settings.WidgetSettings
import sk.bucala.flipweather.ui.overlay.OverlayScene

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
    Section(stringResource(R.string.settings_home_widget)) {
        Text(stringResource(R.string.home_widget_hint), color = HintColor)
        Toggle(stringResource(R.string.home_animation_toggle), settings.homeAnimation) { enabled ->
            update { it.copy(homeAnimation = enabled) }
        }
        Text(stringResource(R.string.home_animation_hint), color = HintColor)
        Toggle(stringResource(R.string.fun_walker_toggle), settings.funWalker) { enabled ->
            update { it.copy(funWalker = enabled) }
        }
        Text(stringResource(R.string.fun_walker_hint), color = HintColor)
        if (settings.funWalker) {
            TextButton(onClick = { HomeWidgets.playFunNow(context) }) {
                Text(stringResource(R.string.fun_walker_play))
            }
        }
        if (manager.isRequestPinAppWidgetSupported) {
            TextButton(onClick = { manager.requestPinAppWidget(HomeWidgets.component(context), null, null) }) {
                Text(stringResource(R.string.home_widget_add))
            }
        }
    }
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

    Section(stringResource(R.string.settings_unlock)) {
        Toggle(stringResource(R.string.unlock_toggle), settings.unlockAnimation) { enabled ->
            update { it.copy(unlockAnimation = enabled) }
            if (!enabled) return@Toggle
            if (!UnlockOverlay.canDrawOverlays(context)) {
                context.startActivity(UnlockOverlay.permissionIntent(context))
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (settings.unlockAnimation && !overlayGranted) {
            Text(stringResource(R.string.unlock_permission_missing), color = WarningColor)
            TextButton(onClick = { context.startActivity(UnlockOverlay.permissionIntent(context)) }) {
                Text(stringResource(R.string.unlock_grant))
            }
        }
        Text(stringResource(R.string.unlock_hint), color = HintColor)
        if (settings.unlockAnimation) {
            Text(stringResource(R.string.unlock_battery_hint), color = HintColor)
            TextButton(onClick = { runCatching { context.startActivity(UnlockOverlay.batterySettingsIntent()) } }) {
                Text(stringResource(R.string.unlock_battery))
            }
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
