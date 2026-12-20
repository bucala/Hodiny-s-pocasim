package sk.bucala.flipweather.homewidget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import sk.bucala.flipweather.settings.WidgetSettings

/** Widget „Hodiny a počasie" na domovskej obrazovke (Compact 4×2 / Standard 4×3 / Max 4×4). */
class ClockWeatherWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ClockTicker.ACTION_TICK -> HomeWidgets.tickAsync(context, goAsync())
            FunScheduler.ACTION_START ->
                if (FunScheduler.missed(intent)) HomeWidgets.funMissedAsync(context, goAsync())
                else HomeWidgets.funAsync(context, goAsync(), start = true)
            FunScheduler.ACTION_END -> HomeWidgets.funAsync(context, goAsync(), start = false)
            HomeWidgets.ACTION_CLOCK_TAP -> HomeWidgets.clockTapAsync(
                context,
                goAsync(),
                intent.getIntExtra(HomeWidgets.EXTRA_TAPS, WidgetSettings.MAX_FUN_TAPS)
                    .coerceIn(WidgetSettings.MIN_FUN_TAPS, WidgetSettings.MAX_FUN_TAPS),
                egg = intent.getBooleanExtra(HomeWidgets.EXTRA_EGG, true),
                appWidgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID),
                // Obdĺžnik ťuknutého widgetu na obrazovke (doplní ho systém) → poloha widgetu na ploche.
                bounds = intent.sourceBounds,
            )

            HomeWidgets.ACTION_REFRESH,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_LOCALE_CHANGED,
            -> HomeWidgets.updateAsync(context, goAsync())

            else -> super.onReceive(context, intent)
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        HomeWidgets.updateAsync(context, goAsync(), appWidgetIds)
    }

    /** Zmena veľkosti → iné rozloženie (Compact / Standard / Max). */
    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        HomeWidgets.updateAsync(context, goAsync(), intArrayOf(appWidgetId))
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        HomeWidgets.deletedAsync(context, goAsync(), appWidgetIds)
    }

    override fun onDisabled(context: Context) {
        // Posledný widget odstránený → zruší aj polnočný a minútový budík.
        HomeWidgets.updateAsync(context, goAsync())
    }
}
