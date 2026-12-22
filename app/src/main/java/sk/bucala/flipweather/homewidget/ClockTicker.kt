package sk.bucala.flipweather.homewidget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build

/**
 * Budík na začiatok každej minúty pre čas jednoduchého dizajnu (bitmapa vo zvolenom fonte).
 *
 * Šetrí batériu: budík je typu RTC (nie RTC_WAKEUP), takže zariadenie kvôli nemu nezobudí.
 * Kým displej nesvieti a zariadenie spí, budík čaká a doručí sa hneď po prebudení
 * (rozsvietení displeja) – widget sa vtedy obnoví a až potom sa naplánuje ďalšia minúta.
 */
object ClockTicker {

    const val ACTION_TICK = "sk.bucala.flipweather.action.CLOCK_TICK"

    /** Malá rezerva za hranicou minúty, aby sa neprekreslil ešte starý čas. */
    private const val LATE_MS = 20L

    fun scheduleNext(context: Context, nowMs: Long = System.currentTimeMillis()) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        val at = nextMinute(nowMs) + LATE_MS
        val intent = tickIntent(context)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()) {
            alarms.setExact(AlarmManager.RTC, at, intent)
        } else {
            // Bez povolenia na presné budíky systém doručí budík s oneskorením.
            alarms.setWindow(AlarmManager.RTC, at, 60_000L, intent)
        }
    }

    fun cancel(context: Context) {
        context.getSystemService(AlarmManager::class.java)?.cancel(tickIntent(context))
    }

    /** Začiatok nasledujúcej minúty (epoch ms). */
    fun nextMinute(nowMs: Long): Long = (nowMs / 60_000L + 1) * 60_000L

    private fun tickIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context,
        REQUEST_TICK,
        // Popredný rad broadcastov: po prebudení nečaká za úlohami ostatných aplikácií.
        Intent(context, ClockWeatherWidgetProvider::class.java).setAction(ACTION_TICK).addFlags(Intent.FLAG_RECEIVER_FOREGROUND),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private const val REQUEST_TICK = 7
}
