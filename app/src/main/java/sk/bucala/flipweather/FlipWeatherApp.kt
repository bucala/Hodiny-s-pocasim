package sk.bucala.flipweather

import android.app.Application
import android.content.ComponentCallbacks2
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
import sk.bucala.flipweather.homewidget.IconFrameCache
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
        // Nastavenia, ktoré widget nepoužíva (okno s počasím, frekvencia…), ho neprekreslia.
        appScope.launch {
            combine(
                container.settingsStore.settings,
                container.settingsStore.perWidget,
                container.repository.snapshot,
            ) { s, own, w -> Triple(s.widgetRelevant(), own.mapValues { it.value.widgetRelevant() }, w) }
                .distinctUntilChanged()
                .collectLatest {
                    delay(WIDGET_UPDATE_DEBOUNCE_MS)
                    HomeWidgets.updateAll(this@FlipWeatherApp)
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

    /** Pri nedostatku pamäte v pozadí uvoľniť zapamätané snímky (pri ďalšom kreslení sa vytvoria znova). */
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) IconFrameCache.release()
    }

    private companion object {
        const val WIDGET_UPDATE_DEBOUNCE_MS = 400L
    }
}
