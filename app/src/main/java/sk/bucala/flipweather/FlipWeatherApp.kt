package sk.bucala.flipweather

import android.app.Application
import android.app.WallpaperManager
import android.content.ComponentCallbacks2
import android.content.res.Configuration
import android.os.Build
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import sk.bucala.flipweather.homewidget.HomeWidgets
import sk.bucala.flipweather.homewidget.IconFrameCache
import sk.bucala.flipweather.homewidget.WallpaperSource
import sk.bucala.flipweather.wear.WearSync
import sk.bucala.flipweather.work.RefreshScheduler

class FlipWeatherApp : Application() {

    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        orientation = resources.configuration.orientation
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
                    HomeWidgets.updateIfChanged(this@FlipWeatherApp)
                }
        }
        ScreenWatcher.register(this)
        watchWallpaper()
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

    private var wallpaperJob: Job? = null

    /**
     * Nová tapeta plochy → widgety s farbami podľa tapety prekresliť. Kým proces nežije, zmenu
     * zachytí minútový tik jednoduchého dizajnu (iné id tapety) alebo najbližšie prekreslenie.
     */
    private fun watchWallpaper() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) return
        runCatching {
            WallpaperManager.getInstance(this).addOnColorsChangedListener({ _, which ->
                if (which and WallpaperManager.FLAG_SYSTEM == 0) return@addOnColorsChangedListener
                WallpaperSource.invalidate()
                wallpaperJob?.cancel()
                wallpaperJob = appScope.launch {
                    delay(WALLPAPER_DEBOUNCE_MS)
                    HomeWidgets.updateAll(this@FlipWeatherApp)
                }
            }, Handler(Looper.getMainLooper()))
        }
    }

    private var orientation = Configuration.ORIENTATION_UNDEFINED

    /** Otočenie displeja: jednoduchý dizajn hneď v novej orientácii (iná veľkosť aj iná tapeta pod ním). */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (orientation != Configuration.ORIENTATION_UNDEFINED && newConfig.orientation != orientation) {
            HomeWidgets.tickNow(this)
        }
        orientation = newConfig.orientation
    }

    /** Pri nedostatku pamäte v pozadí uvoľniť zapamätané snímky (pri ďalšom kreslení sa vytvoria znova). */
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) {
            IconFrameCache.release()
            WallpaperSource.invalidate()
        }
    }

    private companion object {
        const val WIDGET_UPDATE_DEBOUNCE_MS = 400L
        const val WALLPAPER_DEBOUNCE_MS = 1_500L
    }
}
