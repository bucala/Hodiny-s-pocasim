package sk.bucala.flipweather.ui.settings

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import sk.bucala.flipweather.R
import sk.bucala.flipweather.WeatherDetailActivity
import sk.bucala.flipweather.homewidget.LiveIconWidgetProvider
import sk.bucala.flipweather.settings.WidgetSettings

private val Hint = Color(0x99FFFFFF)

/** Hotové kombinácie pozadia a textu okna s počasím; CUSTOM = vlastné farby. */
private enum class DetailPreset(val background: Long, val text: Long, val opacity: Float?, val blur: Float?) {
    BLACK(0xFF000000, 0xFFFFFFFF, 1f, 0f),
    GLASS(0xFF000000, 0xFFFFFFFF, 0.45f, 0.6f),
    GRAPHITE(0xFF2B2E33, 0xFFF2F2F2, null, null),
    NIGHT_BLUE(0xFF0E1A33, 0xFFE6EEFF, null, null),
    LIGHT(0xFFF4F4F4, 0xFF1A1A1A, null, null),
    CUSTOM(0, 0, null, null),
}

private fun DetailPreset.labelRes(): Int = when (this) {
    DetailPreset.BLACK -> R.string.detail_preset_black
    DetailPreset.GLASS -> R.string.detail_preset_glass
    DetailPreset.GRAPHITE -> R.string.detail_preset_graphite
    DetailPreset.NIGHT_BLUE -> R.string.detail_preset_blue
    DetailPreset.LIGHT -> R.string.detail_preset_light
    DetailPreset.CUSTOM -> R.string.detail_preset_custom
}

private fun presetOf(s: WidgetSettings): DetailPreset =
    DetailPreset.entries.firstOrNull { p ->
        p != DetailPreset.CUSTOM && p.background == s.detailBackground && p.text == s.detailText &&
            (p.opacity == null || p.opacity == s.detailOpacity) && (p.blur == null || p.blur == s.detailBlur)
    } ?: DetailPreset.CUSTOM

/** Okno s počasím: farby, priehľadnosť a rozmazanie plochy za ním. */
@Composable
fun DetailWindowSection(settings: WidgetSettings, update: ((WidgetSettings) -> WidgetSettings) -> Unit) {
    val context = LocalContext.current
    Section(stringResource(R.string.detail_window_title)) {
        ChipRow(
            DetailPreset.entries,
            selected = presetOf(settings),
            label = { stringResource(it.labelRes()) },
            onSelect = { p ->
                if (p != DetailPreset.CUSTOM) {
                    update {
                        it.copy(
                            detailBackground = p.background,
                            detailText = p.text,
                            detailOpacity = p.opacity ?: it.detailOpacity,
                            detailBlur = p.blur ?: it.detailBlur,
                        )
                    }
                }
            },
        )
        ColorPicker(stringResource(R.string.detail_window_background), settings.detailBackground, { c -> update { it.copy(detailBackground = c) } })
        ColorPicker(stringResource(R.string.detail_window_text), settings.detailText, { c -> update { it.copy(detailText = c) } })

        Label(stringResource(R.string.detail_window_opacity, (settings.detailOpacity * 100).toInt()))
        Slider(
            value = settings.detailOpacity,
            onValueChange = { v -> update { it.copy(detailOpacity = (v * 20).toInt() / 20f) } },
            valueRange = WidgetSettings.MIN_DETAIL_OPACITY..1f,
        )
        Label(stringResource(R.string.detail_window_blur, (settings.detailBlur * 100).toInt()))
        Slider(
            value = settings.detailBlur,
            onValueChange = { v -> update { it.copy(detailBlur = (v * 20).toInt() / 20f) } },
            valueRange = 0f..1f,
            enabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
        )
        Text(stringResource(R.string.detail_window_blur_hint), color = Hint, style = MaterialTheme.typography.bodySmall)
        OutlinedButton(onClick = {
            context.startActivity(Intent(context, WeatherDetailActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }) { Text(stringResource(R.string.detail_window_try)) }
    }
}

/** Živá ikona (widget 1×1 so skutočným časom): popis a pripnutie na plochu. */
@Composable
fun LiveIconSection() {
    val context = LocalContext.current
    val manager = remember { AppWidgetManager.getInstance(context) }
    Section(stringResource(R.string.live_icon_name)) {
        Text(stringResource(R.string.live_icon_hint), color = Hint, style = MaterialTheme.typography.bodySmall)
        if (manager.isRequestPinAppWidgetSupported) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    manager.requestPinAppWidget(ComponentName(context, LiveIconWidgetProvider::class.java), null, null)
                }) { Text(stringResource(R.string.live_icon_add)) }
            }
        }
    }
}
