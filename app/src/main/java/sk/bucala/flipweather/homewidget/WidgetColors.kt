package sk.bucala.flipweather.homewidget

import android.content.Context
import android.os.Build
import sk.bucala.flipweather.settings.WidgetSettings

/** Farby hodín a minút: z nastavení, alebo pri Material You z palety tapety (Android 12+). */
object WidgetColors {

    /**
     * Nastavenia s farbami z tapety, ak je zapnuté Material You. Systém pri zmene tapety
     * zmení zdroje aplikácie, takže najbližšie prekreslenie (najneskôr o minútu) ich prevezme.
     */
    fun resolve(context: Context, settings: WidgetSettings): WidgetSettings {
        if (!settings.materialYou || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return settings
        return settings.copy(
            hourColor = context.getColor(android.R.color.system_accent1_100).toLong() and 0xFFFFFFFFL,
            minuteColor = context.getColor(android.R.color.system_accent1_300).toLong() and 0xFFFFFFFFL,
        )
    }

    /**
     * Material You na svetlej tapete za hodinami: tmavšie tóny tej istej palety (hodiny, minúty).
     * Null, ak Material You nie je zapnuté – vtedy sa farby z nastavení iba doladia na kontrast.
     */
    fun lightBackdropTones(context: Context, settings: WidgetSettings): Pair<Int, Int>? {
        if (!settings.materialYou || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
        return context.getColor(android.R.color.system_accent1_700) to context.getColor(android.R.color.system_accent1_500)
    }

    /** Material You je k dispozícii (Android 12+). */
    val available: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
}
