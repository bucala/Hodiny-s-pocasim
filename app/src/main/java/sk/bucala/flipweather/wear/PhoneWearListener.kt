package sk.bucala.flipweather.wear

import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import sk.bucala.flipweather.FlipWeatherApp

/** Hodinky si po pridaní dlaždice vyžiadajú aktuálne počasie. */
class PhoneWearListener : WearableListenerService() {
    override fun onMessageReceived(event: MessageEvent) {
        if (event.path != WearSync.REQUEST_PATH) return
        val app = applicationContext as FlipWeatherApp
        // Služba beží na pozadí na vlastnom vlákne – krátke blokovanie je v poriadku.
        runBlocking {
            WearSync.push(app, app.container.settingsStore.settings.first(), app.container.repository.snapshot.first())
        }
    }
}
