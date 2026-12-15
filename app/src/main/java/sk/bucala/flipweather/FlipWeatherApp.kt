package sk.bucala.flipweather

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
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
    }
}
