package sk.bucala.flipweather.homewidget

import android.content.Context
import android.graphics.Point
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.util.SizeF
import android.view.Display
import sk.bucala.flipweather.ui.homewidget.Area
import sk.bucala.flipweather.ui.homewidget.Backdrop
import sk.bucala.flipweather.ui.homewidget.ScreenRect
import sk.bucala.flipweather.ui.homewidget.WallpaperSampling
import sk.bucala.flipweather.ui.homewidget.WidgetPlacementMath
import kotlin.math.max
import kotlin.math.min

/**
 * Kde na ploche widget leží – pre každú orientáciu displeja zvlášť (na tablete po otočení leží
 * pod widgetom iná časť tapety).
 *
 * Launcher polohu widgetu aplikácii nehlási. Pri ťuku však systém k intentu pridá obdĺžnik
 * ťuknutého widgetu v súradniciach obrazovky ([Intent.getSourceBounds]) – ten sa tu zapamätá.
 * Kým widget v danej orientácii nikto neťukol, poloha sa odvodí z druhej orientácie alebo odhadne.
 */
internal object WidgetPlacement {

    private const val PREFS = "widget_placement"

    /** Celý displej v jednej orientácii (tapeta aj súradnice ťuku sa vzťahujú na celý displej). */
    data class Screen(val width: Int, val height: Int) {
        val landscape: Boolean get() = width > height
        val key: String get() = "${width}x$height"
        val rotated: Screen get() = Screen(height, width)
    }

    /** Displej v aktuálnej orientácii. */
    fun screen(context: Context): Screen {
        val point = Point()
        val display = runCatching {
            context.getSystemService(DisplayManager::class.java)?.getDisplay(Display.DEFAULT_DISPLAY)
        }.getOrNull()
        @Suppress("DEPRECATION")
        display?.getRealSize(point)
        if (point.x > 0 && point.y > 0) return Screen(point.x, point.y)
        val dm = context.resources.displayMetrics
        return Screen(dm.widthPixels, dm.heightPixels)
    }

    /** Displej v orientácii [landscape] (aj keď je práve otočený inak). */
    fun screen(context: Context, landscape: Boolean): Screen {
        val now = screen(context)
        val long = max(now.width, now.height)
        val short = min(now.width, now.height)
        return if (landscape) Screen(long, short) else Screen(short, long)
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun key(id: Int, screen: Screen) = "$id@${screen.key}"

    fun learned(context: Context, id: Int, screen: Screen): ScreenRect? {
        val parts = prefs(context).getString(key(id, screen), null)?.split(',')?.mapNotNull { it.toFloatOrNull() } ?: return null
        if (parts.size != 4 || parts[2] <= parts[0] || parts[3] <= parts[1]) return null
        return ScreenRect(parts[0], parts[1], parts[2], parts[3])
    }

    /**
     * Ťuk na widget [id]: [bounds] = obdĺžnik widgetu na obrazovke. Vráti true, ak je poloha
     * nová alebo iná ako zapamätaná (widget treba prekresliť s farbami podľa novej polohy).
     */
    fun record(context: Context, id: Int, bounds: Rect): Boolean {
        if (bounds.width() <= 0 || bounds.height() <= 0) return false
        val screen = screen(context)
        val rect = ScreenRect(bounds.left.toFloat(), bounds.top.toFloat(), bounds.right.toFloat(), bounds.bottom.toFloat())
        val old = learned(context, id, screen)
        if (!WidgetPlacementMath.moved(old, rect, screen.width.toFloat(), screen.height.toFloat())) return false
        prefs(context).edit().putString(key(id, screen), "${bounds.left},${bounds.top},${bounds.right},${bounds.bottom}").apply()
        return true
    }

    /** Poloha widgetu [id] veľkosti [widthPx]×[heightPx] na [screen]: naučená, z druhej orientácie, alebo odhad. */
    fun place(context: Context, id: Int?, screen: Screen, widthPx: Float, heightPx: Float): ScreenRect {
        val w = screen.width.toFloat()
        val h = screen.height.toFloat()
        if (id != null) {
            learned(context, id, screen)?.let { return WidgetPlacementMath.resized(it, w, h, widthPx, heightPx) }
            val other = screen.rotated
            learned(context, id, other)?.let {
                return WidgetPlacementMath.rotated(it, other.width.toFloat(), other.height.toFloat(), w, h, widthPx, heightPx)
            }
        }
        return WidgetPlacementMath.guess(w, h, widthPx, heightPx)
    }

    /** Je poloha v tejto orientácii naučená ťukom (inak len odhad). */
    fun known(context: Context, id: Int, landscape: Boolean): Boolean = learned(context, id, screen(context, landscape)) != null

    /** Z čoho sa počítali farby widgetu (tapeta, prístup, poloha v oboch orientáciách) – zmena = prekresliť celý. */
    fun signature(context: Context, id: Int): String {
        val screen = screen(context)
        val p = prefs(context)
        val here = p.getString(key(id, screen), null) ?: "-"
        val rotated = p.getString(key(id, screen.rotated), null) ?: "-"
        return "${WallpaperSource.id(context)}|${WallpaperSource.access(context)}|${WallpaperSource.isLive(context)}|$here|$rotated"
    }

    fun renderedSignature(context: Context, id: Int): String? = prefs(context).getString("sig_$id", null)

    fun rememberSignature(context: Context, id: Int, signature: String?) {
        prefs(context).edit().apply { if (signature == null) remove("sig_$id") else putString("sig_$id", signature) }.apply()
    }

    /** Widgety odstránené z plochy. */
    fun forget(context: Context, ids: IntArray) {
        val p = prefs(context)
        val drop = p.all.keys.filter { key -> ids.any { key.startsWith("$it@") || key == "sig_$it" } }
        if (drop.isNotEmpty()) p.edit().apply { drop.forEach(::remove) }.apply()
    }
}

/**
 * Čo je za widgetom: vzorky tapety v jeho oblastiach. Bez obrázka tapety (bez povolenia)
 * celkový tón tapety – rovnaký pre celý widget.
 */
internal class BackdropSampler(
    private val thumb: WallpaperSource.Thumb?,
    private val overall: Backdrop?,
    /** Widget na obrazovke. */
    val rect: ScreenRect,
    val screen: WidgetPlacement.Screen,
) {
    /** Vzorky z obrázka tapety (inak iba celkový tón). */
    val exact: Boolean get() = thumb != null

    fun at(area: Area): Backdrop {
        val t = thumb ?: return overall ?: Backdrop.UNKNOWN
        val (l, top, r, b) = WallpaperSampling.region(rect, screen.width.toFloat(), screen.height.toFloat(), t.width, t.height, area)
        val w = r - l
        val h = b - top
        val pixels = IntArray(w * h)
        t.bitmap.getPixels(pixels, 0, w, l, top, w, h)
        return WallpaperSampling.average(pixels, w, h, 0, 0, w, h, WallpaperSampling.stepFor(w, h))
    }

    /** Obrázok tapety a jeho časť presne za widgetom (pozadie náhľadu), alebo null bez obrázka. */
    fun crop(): Pair<android.graphics.Bitmap, Rect>? {
        val t = thumb ?: return null
        val (l, top, r, b) = WallpaperSampling.region(rect, screen.width.toFloat(), screen.height.toFloat(), t.width, t.height, Area.WHOLE)
        return t.bitmap to Rect(l, top, r, b)
    }

    companion object {
        /**
         * Pre widget [id] (null = náhľad: poloha prvého widgetu na ploche alebo odhad) vo veľkosti
         * [sizeDp] v orientácii [landscape]. Null = tapetu nepoznáme (Android 8.0 bez povolenia,
         * chyba) – farby ostanú, ako ich nastavil používateľ.
         */
        fun of(context: Context, id: Int?, sizeDp: SizeF, landscape: Boolean): BackdropSampler? {
            val thumb = WallpaperSource.thumb(context)
            val overall = if (thumb == null) WallpaperSource.overall(context) else null
            if (thumb == null && overall == null) return null
            val screen = WidgetPlacement.screen(context, landscape)
            val density = context.resources.displayMetrics.density
            val rect = WidgetPlacement.place(context, id, screen, sizeDp.width * density, sizeDp.height * density)
            return BackdropSampler(thumb, overall, rect, screen)
        }
    }
}
