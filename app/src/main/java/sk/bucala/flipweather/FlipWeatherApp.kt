package sk.bucala.flipweather

import android.app.Application
import sk.bucala.flipweather.work.RefreshScheduler

class FlipWeatherApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        RefreshScheduler.schedulePeriodic(this)
    }
}
