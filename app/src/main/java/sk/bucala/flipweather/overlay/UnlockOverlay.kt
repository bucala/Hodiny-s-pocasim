package sk.bucala.flipweather.overlay

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.util.Log
import kotlinx.coroutines.flow.first
import sk.bucala.flipweather.FlipWeatherApp
import sk.bucala.flipweather.homewidget.HomeWidgets

/** Zapnutie / vypnutie služby (animácia pri odomknutí, okamžitý čas) podľa nastavení a povolení. */
object UnlockOverlay {

    fun canDrawOverlays(context: Context): Boolean = Settings.canDrawOverlays(context)

    /** Obrazovka systému „Zobrazovať cez iné aplikácie" priamo pre túto aplikáciu. */
    fun permissionIntent(context: Context): Intent =
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** Zoznam výnimiek z optimalizácie batérie (na Xiaomi/HyperOS inak systém službu ukončí). */
    fun batterySettingsIntent(): Intent =
        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** Má služba bežať? Animácia pri odomknutí (s povolením) alebo okamžitý čas widgetu. */
    suspend fun needed(context: Context): Boolean {
        val settings = (context.applicationContext as FlipWeatherApp).container.settingsStore.settings.first()
        return (settings.unlockAnimation && canDrawOverlays(context)) || HomeWidgets.needsLiveClock(context)
    }

    /**
     * Spustí alebo zastaví službu podľa uložených nastavení. Foreground službu smie spustiť iba
     * aplikácia v popredí, po štarte zariadenia, po aktualizácii alebo s viditeľným oknom.
     */
    suspend fun sync(context: Context) {
        val intent = Intent(context, UnlockOverlayService::class.java)
        if (needed(context)) {
            try {
                context.startForegroundService(intent)
            } catch (e: IllegalStateException) {
                // ForegroundServiceStartNotAllowedException (API 31+) – skúsi sa pri ďalšom otvorení aplikácie.
                Log.w("UnlockOverlay", "Službu teraz nie je možné spustiť", e)
            }
        } else {
            context.stopService(intent)
        }
    }

    suspend fun stopIfUnneeded(context: Context) {
        if (!needed(context)) context.stopService(Intent(context, UnlockOverlayService::class.java))
    }
}
