package sk.bucala.flipweather.overlay

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import sk.bucala.flipweather.FlipWeatherApp

/** Po reštarte zariadenia alebo aktualizácii aplikácie znovu spustí službu (ak je zapnutá). */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val pending = goAsync()
        val app = context.applicationContext as FlipWeatherApp
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val settings = app.container.settingsStore.settings.first()
                UnlockOverlay.sync(app, settings.unlockAnimation)
            } finally {
                pending.finish()
            }
        }
    }
}
