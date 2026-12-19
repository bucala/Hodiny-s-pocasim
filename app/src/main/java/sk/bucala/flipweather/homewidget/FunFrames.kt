package sk.bucala.flipweather.homewidget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import sk.bucala.flipweather.R

/**
 * Snímky hodinového prekvapenia z res/drawable-nodpi (tools/import_fun_gif.py).
 * Načítajú sa raz a zmenšia na požadovanú výšku; tie isté objekty Bitmap sa použijú vo všetkých
 * krokoch ViewFlipperu, takže RemoteViews ich prenesie (a započíta do limitu) iba raz.
 */
internal object FunFrames {

    private var cacheKey = -1
    private var cache: List<Bitmap> = emptyList()

    fun count(context: Context): Int = ids(context).size

    fun frameMs(context: Context): Int = context.resources.getInteger(R.integer.fun_frame_ms)

    /** Šírka / výška snímok (všetky majú rovnaký rozmer). */
    fun aspect(context: Context): Float {
        val first = ids(context).firstOrNull() ?: return 1f
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true; inScaled = false }
        BitmapFactory.decodeResource(context.resources, first, o)
        return if (o.outHeight > 0) o.outWidth.toFloat() / o.outHeight else 1f
    }

    @Synchronized
    fun load(context: Context, heightPx: Int): List<Bitmap> {
        val h = heightPx.coerceAtLeast(1)
        if (h == cacheKey && cache.isNotEmpty()) return cache
        val o = BitmapFactory.Options().apply { inScaled = false }
        cache = ids(context).mapNotNull { id ->
            val src = BitmapFactory.decodeResource(context.resources, id, o) ?: return@mapNotNull null
            if (src.height == h) {
                src
            } else {
                val w = (src.width * h / src.height.toFloat()).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(src, w, h, true).also { if (it !== src) src.recycle() }
            }
        }
        cacheKey = h
        return cache
    }

    /**
     * Po prehraní uvoľniť – snímky GIF-u zaberajú niekoľko MB a ďalšie prehranie príde najskôr
     * o desiatky minút (nové dekódovanie trvá zlomok sekundy). Bitmapy sa nerecyklujú:
     * môžu ich ešte držať RemoteViews.
     */
    @Synchronized
    fun release() {
        cache = emptyList()
        cacheKey = -1
    }

    fun ids(context: Context): List<Int> {
        val array = context.resources.obtainTypedArray(R.array.fun_frames)
        return try {
            (0 until array.length()).map { array.getResourceId(it, 0) }.filter { it != 0 }
        } finally {
            array.recycle()
        }
    }
}
