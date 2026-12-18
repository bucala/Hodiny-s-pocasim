package sk.bucala.flipweather.homewidget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import sk.bucala.flipweather.ui.homewidget.FunAnimation

/**
 * Budíky hodinového prekvapenia (animácia zo snímok na widgete).
 *
 * - štart: nepresný budík RTC (nebudí zariadenie) podľa zvoleného intervalu; ak displej
 *   nesvieti, prehranie sa vynechá a naplánuje sa ďalšie,
 * - koniec: krátko po dohraní snímok sa widget prekreslí bez nich (žiadna slučka navyše).
 */
object FunScheduler {

    const val ACTION_START = "sk.bucala.flipweather.action.FUN_START"
    const val ACTION_END = "sk.bucala.flipweather.action.FUN_END"

    /** Ďalšie prehranie: násobok [intervalMin] od miestnej polnoci (napr. každú celú hodinu). */
    fun scheduleNext(context: Context, intervalMin: Int, nowMs: Long = System.currentTimeMillis()) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        val offset = java.util.TimeZone.getDefault().getOffset(nowMs).toLong()
        val at = FunAnimation.nextSlot(nowMs, offset, intervalMin)
        val start = PendingIntent.getBroadcast(
            context,
            REQUEST_START,
            Intent(context, ClockWeatherWidgetProvider::class.java).setAction(ACTION_START).putExtra(EXTRA_SLOT_MS, at),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        alarms.setWindow(AlarmManager.RTC, at, WINDOW_MS, start)
    }

    /**
     * Budík RTC počas spánku čaká a systém ho doručí až po rozsvietení displeja – zmeškané
     * prehranie by tak hralo pri (skoro) každom odomknutí. Také sa vynechá.
     */
    fun missed(intent: Intent, nowMs: Long = System.currentTimeMillis()): Boolean {
        val slot = intent.getLongExtra(EXTRA_SLOT_MS, 0L)
        return slot > 0L && nowMs - slot > WINDOW_MS + MAX_LATE_MS
    }

    fun scheduleEnd(context: Context, atMs: Long) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        val pending = intent(context, ACTION_END, REQUEST_END)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()) {
            alarms.setExact(AlarmManager.RTC, atMs, pending)
        } else {
            alarms.setWindow(AlarmManager.RTC, atMs, 2_000L, pending)
        }
    }

    fun cancel(context: Context) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        alarms.cancel(intent(context, ACTION_START, REQUEST_START))
    }

    fun screenOn(context: Context): Boolean =
        context.getSystemService(PowerManager::class.java)?.isInteractive ?: false

    private fun intent(context: Context, action: String, request: Int): PendingIntent = PendingIntent.getBroadcast(
        context,
        request,
        Intent(context, ClockWeatherWidgetProvider::class.java).setAction(action),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private const val EXTRA_SLOT_MS = "slot_ms"
    private const val WINDOW_MS = 60_000L
    private const val MAX_LATE_MS = 60_000L

    private const val REQUEST_START = 8
    private const val REQUEST_END = 9
}
