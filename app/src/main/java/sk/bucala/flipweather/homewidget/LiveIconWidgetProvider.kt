package sk.bucala.flipweather.homewidget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.widget.RemoteViews
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import sk.bucala.flipweather.FlipWeatherApp
import sk.bucala.flipweather.MainActivity
import sk.bucala.flipweather.R
import sk.bucala.flipweather.settings.WidgetSettings

/**
 * Živá ikona aplikácie (widget 1×1): zaoblený štvorec v štýle ikony so skutočným časom.
 *
 * Android ikonu v zozname aplikácií meniť nedovolí (živé ikony majú len systémové hodiny
 * a kalendár), preto je to widget. Energeticky: čas kreslia dva `TextClock` v procese
 * launchera, iba keď je plocha na displeji; aplikácia nemá žiadny budík ani službu.
 * Prekreslí sa iba pri zmene farieb / formátu času alebo veľkosti.
 */
class LiveIconWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        updateAsync(context, ids)
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) {
        updateAsync(context, intArrayOf(id))
    }

    private fun updateAsync(context: Context, ids: IntArray) {
        val pending = goAsync()
        scope.launch {
            try {
                update(context.applicationContext, ids)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

        fun widgetIds(context: Context): IntArray =
            AppWidgetManager.getInstance(context)
                .getAppWidgetIds(ComponentName(context, LiveIconWidgetProvider::class.java))

        /** Prekreslí všetky živé ikony (volá sa pri zmene nastavení). */
        suspend fun updateAll(context: Context) {
            val ids = widgetIds(context)
            if (ids.isNotEmpty()) update(context, ids)
        }

        private suspend fun update(context: Context, ids: IntArray) {
            val settings = (context.applicationContext as FlipWeatherApp).container.settingsStore.settings.first()
            val manager = AppWidgetManager.getInstance(context)
            for (id in ids) {
                manager.updateAppWidget(id, build(context, settings, manager.getAppWidgetOptions(id)))
            }
        }

        fun build(context: Context, settings: WidgetSettings, options: Bundle?): RemoteViews {
            val colors = WidgetColors.resolve(context, settings)
            val rv = RemoteViews(context.packageName, R.layout.widget_live_icon)
            val hourPattern = if (settings.use24h) "HH" else "hh"
            rv.setCharSequence(R.id.live_icon_hours, "setFormat12Hour", hourPattern)
            rv.setCharSequence(R.id.live_icon_hours, "setFormat24Hour", hourPattern)
            rv.setTextColor(R.id.live_icon_hours, colors.hourColor.toInt())
            rv.setTextColor(R.id.live_icon_minutes, colors.minuteColor.toInt())

            // Štvorec ako ikony v launcheri: 80 % kratšej strany bunky (Android 12+ vie nastaviť veľkosť).
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && options != null) {
                val w = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
                val h = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
                    .takeIf { it > 0 } ?: options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
                if (w > 0 && h > 0) {
                    val side = (minOf(w, h) * 0.8f)
                    rv.setViewLayoutWidth(R.id.live_icon, side, TypedValue.COMPLEX_UNIT_DIP)
                    rv.setViewLayoutHeight(R.id.live_icon, side, TypedValue.COMPLEX_UNIT_DIP)
                    rv.setViewLayoutMargin(R.id.live_icon, RemoteViews.MARGIN_START, 0f, TypedValue.COMPLEX_UNIT_DIP)
                    rv.setViewLayoutMargin(R.id.live_icon, RemoteViews.MARGIN_END, 0f, TypedValue.COMPLEX_UNIT_DIP)
                    rv.setViewLayoutMargin(R.id.live_icon, RemoteViews.MARGIN_TOP, 0f, TypedValue.COMPLEX_UNIT_DIP)
                    rv.setViewLayoutMargin(R.id.live_icon, RemoteViews.MARGIN_BOTTOM, 0f, TypedValue.COMPLEX_UNIT_DIP)
                }
            }

            val open = PendingIntent.getActivity(
                context,
                REQUEST_OPEN,
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            rv.setOnClickPendingIntent(R.id.live_icon_root, open)
            return rv
        }

        private const val REQUEST_OPEN = 7301
    }
}
