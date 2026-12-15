package sk.bucala.flipweather.homewidget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import sk.bucala.flipweather.FlipWeatherApp
import java.time.LocalDate
import java.time.ZoneId

/**
 * Aktualizácia widgetov na ploche.
 *
 * Čas si TextClock prekresľuje sám, takže widget treba prekresliť iba keď sa zmení počasie,
 * nastavenia, veľkosť widgetu, jazyk/časové pásmo alebo dátum (polnoc → posun predpovede).
 */
object HomeWidgets {

    const val ACTION_REFRESH = "sk.bucala.flipweather.action.REFRESH_WIDGETS"
    private const val TAG = "HomeWidgets"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun component(context: Context) = ComponentName(context, ClockWeatherWidgetProvider::class.java)

    fun widgetIds(context: Context): IntArray =
        AppWidgetManager.getInstance(context).getAppWidgetIds(component(context))

    /** Prekreslí všetky widgety (z aplikácie, Workera alebo receivera). */
    suspend fun updateAll(context: Context) {
        val ids = widgetIds(context)
        if (ids.isEmpty()) {
            cancelMidnight(context)
            return
        }
        update(context, ids)
    }

    suspend fun update(context: Context, ids: IntArray) {
        val app = context.applicationContext as FlipWeatherApp
        val settings = app.container.settingsStore.settings.first()
        val snapshot = app.container.repository.snapshot.first()
        val manager = AppWidgetManager.getInstance(context)
        val today = LocalDate.now(ZoneId.systemDefault())
        withContext(Dispatchers.Default) {
            for (id in ids) {
                runCatching {
                    manager.updateAppWidget(id, HomeWidgetRenderer.build(context, manager, id, settings, snapshot, today))
                }.recoverCatching { error ->
                    // Snímky animácie môžu prekročiť limit launchera/Binderu → aspoň statický widget.
                    if (!settings.homeAnimation) throw error
                    Log.w(TAG, "Widget $id s animáciou sa nezmestil, kreslím statický", error)
                    val still = settings.copy(homeAnimation = false)
                    manager.updateAppWidget(id, HomeWidgetRenderer.build(context, manager, id, still, snapshot, today))
                }.onFailure { Log.w(TAG, "Widget $id sa nepodarilo vykresliť", it) }
            }
        }
        scheduleMidnight(context)
    }

    /** Pre BroadcastReceiver: prácu dokončí na pozadí a potom uvoľní [pending]. */
    fun updateAsync(context: Context, pending: BroadcastReceiver.PendingResult, ids: IntArray? = null) {
        val appContext = context.applicationContext
        scope.launch {
            try {
                if (ids == null) updateAll(appContext) else update(appContext, ids)
            } finally {
                pending.finish()
            }
        }
    }

    /** Nepresný budík krátko po polnoci (bez povolenia na presné budíky). */
    private fun scheduleMidnight(context: Context) {
        val zone = ZoneId.systemDefault()
        val at = LocalDate.now(zone).plusDays(1).atStartOfDay(zone).plusMinutes(1).toInstant().toEpochMilli()
        context.getSystemService(AlarmManager::class.java)?.set(AlarmManager.RTC, at, midnightIntent(context))
    }

    private fun cancelMidnight(context: Context) {
        context.getSystemService(AlarmManager::class.java)?.cancel(midnightIntent(context))
    }

    private fun midnightIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, ClockWeatherWidgetProvider::class.java).setAction(ACTION_REFRESH),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}
