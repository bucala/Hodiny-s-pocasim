package sk.bucala.flipweather

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import sk.bucala.flipweather.homewidget.HomeWidgets
import sk.bucala.flipweather.homewidget.LiveIconWidgetProvider
import sk.bucala.flipweather.wear.WearSync
import sk.bucala.flipweather.work.RefreshScheduler

class FlipWeatherApp : Application() {

    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // Interval z nastavení; pri zmene sa periodická práca preplánuje (policy UPDATE).
        appScope.launch {
            container.settingsStore.settings
                .map { it.refreshIntervalMinutes }
                .distinctUntilChanged()
                .collect { RefreshScheduler.schedulePeriodic(this@FlipWeatherApp, it.toLong()) }
        }
        // Widget na ploche sleduje nastavenia aj počasie (debounce – posuvníky menia hodnoty rýchlo).
        appScope.launch {
            combine(
                container.settingsStore.settings,
                container.settingsStore.perWidget,
                container.repository.snapshot,
            ) { s, own, w -> Triple(s, own, w) }
                .distinctUntilChanged()
                .collectLatest {
                    delay(WIDGET_UPDATE_DEBOUNCE_MS)
                    HomeWidgets.updateAll(this@FlipWeatherApp)
                    LiveIconWidgetProvider.updateAll(this@FlipWeatherApp)
                }
        }
        // Hodinky (Wear OS): pri zmene počasia alebo vzhľadu im pošle nové údaje.
        appScope.launch {
            combine(container.settingsStore.settings, container.repository.snapshot) { s, w -> s to w }
                .distinctUntilChanged()
                .collectLatest { (s, w) ->
                    delay(WIDGET_UPDATE_DEBOUNCE_MS * 5)
                    WearSync.push(this@FlipWeatherApp, s, w)
                }
        }
    }

    private companion object {
        const val WIDGET_UPDATE_DEBOUNCE_MS = 400L
    }
}
