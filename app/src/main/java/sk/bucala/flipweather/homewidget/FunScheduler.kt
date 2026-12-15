package sk.bucala.flipweather.homewidget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager

/**
 * Budíky hodinového prekvapenia (postavička Ferko na widgete).
 *
 * - štart: nepresný budík RTC (nebudí zariadenie) na začiatok každej hodiny; ak displej
 *   nesvieti, vystúpenie sa vynechá a naplánuje sa ďalšia hodina,
 * - koniec: krátko po dohraní snímok sa widget prekreslí bez nich (žiadna slučka navyše).
 */
object FunScheduler {

    const val ACTION_START = "sk.bucala.flipweather.action.FUN_START"
    const val ACTION_END = "sk.bucala.flipweather.action.FUN_END"

    /** Začiatok nasledujúcej celej hodiny (epoch ms). */
    fun nextHour(nowMs: Long): Long = (nowMs / HOUR_MS + 1) * HOUR_MS

    fun scheduleNextHour(context: Context, nowMs: Long = System.currentTimeMillis()) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        // Časové pásmo môže mať posun o pol hodiny → zarovnanie podľa miestneho času.
        val offset = java.util.TimeZone.getDefault().getOffset(nowMs).toLong()
        val at = nextHour(nowMs + offset) - offset
        alarms.setWindow(AlarmManager.RTC, at, 60_000L, intent(context, ACTION_START, REQUEST_START))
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

    private const val HOUR_MS = 3_600_000L
    private const val REQUEST_START = 8
    private const val REQUEST_END = 9
}
