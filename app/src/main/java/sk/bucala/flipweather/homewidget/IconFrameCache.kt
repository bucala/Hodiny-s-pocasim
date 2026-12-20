package sk.bucala.flipweather.homewidget

import android.graphics.Bitmap
import sk.bucala.flipweather.data.model.WeatherCondition

/**
 * Posledné snímky animovanej ikony počasia (36 kreslení zložitej scény). Rovnaké snímky treba
 * pri každom celom prekreslení widgetu (koniec GIF-u, nové počasie, zmena nastavení) aj pri
 * náhľade v nastaveniach, ktorý sa prekresľuje každú minútu – stav počasia sa pritom mení
 * zriedka. Bitmapy sa po vytvorení nemenia, takže ich môže zdieľať viac RemoteViews.
 */
internal object IconFrameCache {

    private data class Key(
        val condition: WeatherCondition,
        val isDay: Boolean,
        val sizePx: Int,
        val scale: Float,
        val frames: Int,
        val densityDpi: Int,
    )

    /** Widget na ploche + náhľad v nastaveniach (iná veľkosť) – viac netreba držať v pamäti. */
    private const val MAX_ENTRIES = 2

    private val entries = object : LinkedHashMap<Key, List<Bitmap>>(MAX_ENTRIES + 1, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, List<Bitmap>>): Boolean = size > MAX_ENTRIES
    }

    @Synchronized
    fun frames(
        condition: WeatherCondition,
        isDay: Boolean,
        sizePx: Float,
        scale: Float,
        frames: Int,
        densityDpi: Int,
        create: () -> List<Bitmap>,
    ): List<Bitmap> = entries.getOrPut(Key(condition, isDay, Math.round(sizePx), scale, frames, densityDpi), create)

    @Synchronized
    fun release() = entries.clear()
}
