package sk.bucala.flipweather

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import sk.bucala.flipweather.settings.IconSet
import sk.bucala.flipweather.settings.WidgetSettings
import sk.bucala.flipweather.ui.detail.DetailStyle
import kotlin.math.roundToInt
import sk.bucala.flipweather.ui.detail.DetailLabels
import sk.bucala.flipweather.ui.radar.RadarLabels
import sk.bucala.flipweather.ui.radar.RadarView
import sk.bucala.flipweather.ui.detail.WeatherDetailScreen
import sk.bucala.flipweather.ui.weather.LocalAnimationsActive
import sk.bucala.flipweather.ui.widget.labelRes

/**
 * Vyskakovacie okno s kompletným počasím (75 % výšky) – otvára ho ťuk na počasie vo widgete.
 * Číta len cache; ak je staršia ako 30 min, na pozadí ju obnoví (rovnako ako aplikácia).
 */
class WeatherDetailActivity : ComponentActivity() {

    private fun crossWindowBlurEnabled(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && windowManager.isCrossWindowBlurEnabled

    /**
     * Rozmazanie plochy za oknom (Android 12+): systém rozmaže všetko pod oknom jedným
     * prechodom kompozítora (GPU), aplikácia nič neprekresľuje.
     */
    private fun applyWindowBlur(amount: Float) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val radius = (amount * WidgetSettings.MAX_DETAIL_BLUR_PX).roundToInt()
        if (radius > 0) {
            window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
        }
        window.attributes = window.attributes.apply { blurBehindRadius = radius }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as FlipWeatherApp).container
        val repository = container.repository
        setContent {
            val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
            val snapshot by repository.snapshot.collectAsState(initial = null)
            val settings by container.settingsStore.settings.collectAsState(initial = null)
            var blurSupported by remember { mutableStateOf(crossWindowBlurEnabled()) }
            DisposableEffect(Unit) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    // Systém môže rozmazanie vypnúť (šetrič batérie, výkon) – vtedy len priehľadnosť.
                    val listener = java.util.function.Consumer<Boolean> { blurSupported = it }
                    windowManager.addCrossWindowBlurEnabledListener(listener)
                    onDispose { windowManager.removeCrossWindowBlurEnabledListener(listener) }
                } else {
                    onDispose { }
                }
            }
            LaunchedEffect(Unit) {
                runCatching { repository.refresh(force = false, foreground = true) }
            }
            var shown by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { shown = true }
            val labels = DetailLabels(
                tabToday = stringResource(R.string.detail_tab_today),
                tabTomorrow = stringResource(R.string.detail_tab_tomorrow),
                tabWeek = stringResource(R.string.detail_tab_week),
                feelsLike = stringResource(R.string.detail_feels_like),
                dayNight = stringResource(R.string.detail_day_night),
                wind = stringResource(R.string.detail_label_wind),
                gusts = stringResource(R.string.detail_label_gusts),
                humidity = stringResource(R.string.detail_label_humidity),
                pressure = stringResource(R.string.detail_label_pressure),
                uv = stringResource(R.string.detail_label_uv),
                precipitation = stringResource(R.string.detail_label_precipitation),
                precipitationSum = stringResource(R.string.detail_label_precipitation_sum),
                sunrise = stringResource(R.string.detail_label_sunrise),
                sunset = stringResource(R.string.detail_label_sunset),
                hourly = stringResource(R.string.detail_section_hourly),
                details = stringResource(R.string.detail_section_details),
                noHourly = stringResource(R.string.detail_no_hourly),
                noWeather = stringResource(R.string.widget_no_weather),
                close = stringResource(R.string.detail_close),
                compass = stringArrayResource(R.array.detail_compass).toList(),
                today = stringResource(R.string.detail_tab_today),
                tabRadar = stringResource(R.string.detail_tab_radar),
            )
            val radarLabels = RadarLabels(
                loading = stringResource(R.string.radar_loading),
                failed = stringResource(R.string.radar_failed),
                forecast = stringResource(R.string.radar_forecast),
                past = stringResource(R.string.radar_past),
                attribution = stringResource(R.string.radar_attribution),
                hint = stringResource(R.string.radar_paused),
            )
            val place = snapshot?.locationName?.takeIf { it.isNotBlank() } ?: stringResource(R.string.current_location)
            val minutes = snapshot?.let { ((System.currentTimeMillis() - it.fetchedAtEpochMs) / 60_000).coerceAtLeast(0) }
            val updated = when {
                minutes == null -> null
                minutes < 1 -> stringResource(R.string.detail_updated_now)
                else -> stringResource(R.string.detail_updated_ago, minutes.toInt())
            }
            val style = settings?.let {
                DetailStyle(
                    background = Color(it.detailBackground.toInt()),
                    ink = Color(it.detailText.toInt()),
                    opacity = it.detailOpacity.coerceIn(WidgetSettings.MIN_DETAIL_OPACITY, 1f),
                    blur = if (blurSupported) it.detailBlur.coerceIn(0f, 1f) else 0f,
                )
            } ?: DetailStyle()
            val blur = style.blur
            LaunchedEffect(blur) { applyWindowBlur(blur) }
            val conditionNames = sk.bucala.flipweather.data.model.WeatherCondition.entries.associateWith { stringResource(it.labelRes()) }
            CompositionLocalProvider(LocalAnimationsActive provides lifecycleState.isAtLeast(Lifecycle.State.STARTED)) {
                MaterialTheme(colorScheme = darkColorScheme()) {
                    AnimatedVisibility(
                        visible = shown,
                        enter = fadeIn(tween(220)) + slideInVertically(tween(320)) { it / 3 },
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        WeatherDetailScreen(
                            snapshot = snapshot,
                            placeName = place,
                            labels = labels,
                            conditionLabel = { conditionNames.getValue(it) },
                            onClose = { finish() },
                            locale = resources.configuration.locales[0],
                            updatedText = updated,
                            iconSet = settings?.iconSet ?: IconSet.CURRENT,
                            radar = { s -> RadarView(s.location.latitude, s.location.longitude, radarLabels) },
                            style = style,
                        )
                    }
                }
            }
        }
    }
}
