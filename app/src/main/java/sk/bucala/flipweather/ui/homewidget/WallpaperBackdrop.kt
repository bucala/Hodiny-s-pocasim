package sk.bucala.flipweather.ui.homewidget

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/*
 * Farby widgetu podľa tapety za ním (ako hodiny na zamknutej obrazovke): tmavé texty na svetlej
 * oblohe, svetlé na tmavom kameni, farby hodín s dostatočným kontrastom. Čisté funkcie bez
 * Androidu – testujú sa na JVM; obrázok tapety a polohu widgetu dodá homewidget/WallpaperSource.
 */

/** Priemerná farba tapety za časťou widgetu. */
data class Backdrop(
    /** Relatívny jas podľa WCAG (0 = čierna, 1 = biela). */
    val luminance: Float,
    /** Priemerná farba (nepriehľadná ARGB). */
    val color: Int,
) {
    /** Svetlé pozadie: tmavé písmo je čitateľnejšie než biele. */
    val light: Boolean get() = Ink.on(this).dark

    /** Pozadie pod polopriehľadnou doskou [panel] (ARGB s priehľadnosťou). */
    fun under(panel: Int): Backdrop = of(ColorMath.over(panel, color))

    companion object {
        fun of(color: Int): Backdrop {
            val opaque = color or OPAQUE
            return Backdrop(ColorMath.luminance(opaque), opaque)
        }

        /** Neznáme pozadie (bez tapety, šetrič obrazovky): tmavé → biele texty s tieňom ako doteraz. */
        val UNKNOWN = of(0xFF262B33.toInt())
    }
}

private const val OPAQUE = 0xFF000000.toInt()

/** Obdĺžnik vo widgete v pomere k jeho rozmerom (0..1). */
data class Area(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    companion object {
        val WHOLE = Area(0f, 0f, 1f, 1f)
    }
}

/** Kde sú vo widgete hodiny a kde doplnky (počasie, predpoveď, údaje). */
data class WidgetAreas(val clock: Area, val extras: Area?)

/** Oblasti jednoduchého dizajnu podľa jeho rozmerov (obsah je zvisle vycentrovaný). */
fun SimpleHomeSpec.areas(widthPx: Float, heightPx: Float): WidgetAreas {
    val w = widthPx.coerceAtLeast(1f)
    val h = heightPx.coerceAtLeast(1f)
    val edge = HomeWidgetSpecs.EDGE_FRACTION
    fun y(px: Float) = (px / h).coerceIn(0f, 1f)
    fun x(px: Float) = (px / w).coerceIn(0f, 1f)
    val hasExtras = extrasHeightPx > 0f && !content.clockOnly
    return if (arrangement == WidgetArrangement.ROW && hasExtras) {
        val clockLeft = w * edge
        val clockRight = clockLeft + clockColumnPx
        WidgetAreas(
            clock = Area(x(clockLeft), y((h - clockHeightPx) / 2), x(clockRight), y((h + clockHeightPx) / 2)),
            extras = Area(x(clockRight + columnGapPx), y((h - extrasHeightPx) / 2), 1f - edge, y((h + extrasHeightPx) / 2)),
        )
    } else {
        val top = (h - totalHeightPx) / 2
        WidgetAreas(
            clock = Area(edge, y(top), 1f - edge, y(top + clockHeightPx)),
            extras = if (hasExtras) Area(edge, y(top + clockHeightPx), 1f - edge, y(top + totalHeightPx)) else null,
        )
    }
}

/**
 * Oblasti preklápacích kariet: [WidgetAreas.clock] = sklenená doska (karty, mesto, dátum),
 * [WidgetAreas.extras] = dock s predpoveďou. Obsah je zvisle vycentrovaný, na tablete aj vodorovne.
 */
fun FlipHomeSpec.areas(widthPx: Float, heightPx: Float): WidgetAreas {
    val w = widthPx.coerceAtLeast(1f)
    val h = heightPx.coerceAtLeast(1f)
    fun y(px: Float) = (px / h).coerceIn(0f, 1f)
    fun x(px: Float) = (px / w).coerceIn(0f, 1f)
    val dock = dockVisible
    return if (dockRows) {
        val rowH = if (dock) maxOf(glassH, dockH) else glassH
        val top = (h - rowH) / 2f
        val glassTop = top + (rowH - glassH) / 2f
        val dockTopPx = top + (rowH - dockH) / 2f
        WidgetAreas(
            clock = Area(x(glassLeft), y(glassTop), x(glassLeft + glassW), y(glassTop + glassH)),
            extras = if (dock) Area(x(dockLeft), y(dockTopPx), x(dockLeft + dockW), y(dockTopPx + dockH)) else null,
        )
    } else {
        val top = (h - totalHeightPx) / 2f
        val dockLeftPx = (w - dockW) / 2f
        WidgetAreas(
            clock = Area(x(glassLeft), y(top), x(glassLeft + glassW), y(top + glassH)),
            extras = if (dock) Area(x(dockLeftPx), y(top + dockTop), x(dockLeftPx + dockW), y(top + dockTop + dockH)) else null,
        )
    }
}

/** Farby drobných textov (počasie, predpoveď, údaje, dátum). */
data class Ink(val text: Int, val secondary: Int, val dark: Boolean) {
    companion object {
        /** Biele s tmavým tieňom – pôvodný vzhľad. */
        val LIGHT = Ink(0xFFFFFFFF.toInt(), 0xEEFFFFFF.toInt(), dark = false)

        /** Takmer čierne so svetlým „halo" – na svetlej oblohe, snehu, pláži. */
        val DARK = Ink(0xFF1B1E23.toInt(), 0xE61B1E23.toInt(), dark = true)

        /**
         * Biele texty majú tieň, ktorý ich drží čitateľné aj na stredne svetlom pozadí – tmavé
         * sa preto vyberú, až keď sú zreteľne kontrastnejšie ([DARK_BIAS]).
         */
        fun on(backdrop: Backdrop): Ink {
            val white = ColorMath.contrast(1f, backdrop.luminance)
            val dark = ColorMath.contrast(ColorMath.luminance(DARK.text), backdrop.luminance)
            return if (dark > white * DARK_BIAS) DARK else LIGHT
        }

        const val DARK_BIAS = 1.4f
    }
}

/** Farby hodín čitateľné na tapete za nimi. */
object ClockTones {

    /** WCAG AA pre veľký text. */
    const val MIN_CONTRAST = 3f

    /** Najtmavšia a najsvetlejšia svetlosť (HSL), aby „čierna" ani „biela" neboli úplne ploché. */
    private const val DARKEST = 0.1f
    private const val LIGHTEST = 0.97f

    /**
     * [color] s dostatočným kontrastom k [backdrop]. Ak ho nemá, zrkadlí sa jej svetlosť a odtieň
     * ostáva: biela → takmer čierna, broskyňová → tmavá oranžová. Ak ani to nestačí, ďalej tmavne
     * (svetlie), kým nedosiahne [min]. Smer ([towardDark]) je rovnaký ako pri textoch ([Ink.on]) –
     * hodiny a texty pod nimi sú vždy obe svetlé, alebo obe tmavé.
     */
    fun readable(color: Int, backdrop: Backdrop, min: Float = MIN_CONTRAST, towardDark: Boolean = backdrop.light): Int {
        if (ColorMath.contrast(ColorMath.luminance(color), backdrop.luminance) >= min) return color
        val alpha = color ushr 24
        val (h, s, l) = ColorMath.toHsl(color)
        var lightness = if (towardDark) min(l, 1f - l).coerceAtLeast(DARKEST) else max(l, 1f - l).coerceAtMost(LIGHTEST)
        var out = ColorMath.fromHsl(h, s, lightness, alpha)
        while (ColorMath.contrast(ColorMath.luminance(out), backdrop.luminance) < min) {
            val next = if (towardDark) lightness - 0.03f else lightness + 0.03f
            if (next < DARKEST || next > LIGHTEST) break
            lightness = next
            out = ColorMath.fromHsl(h, s, lightness, alpha)
        }
        return out
    }

    /** Tieň čísel: tmavý pod svetlou farbou, svetlé „halo" pod tmavou. */
    fun shadowFor(color: Int): Int = if (ColorMath.luminance(color) < DARK_COLOR) LIGHT_SHADOW else DARK_SHADOW

    const val DARK_SHADOW = 0x99000000.toInt()
    const val LIGHT_SHADOW = 0x8CFFFFFF.toInt()

    /** Pod touto svetlosťou je farba „tmavá" (tieň sa otočí). */
    private const val DARK_COLOR = 0.18f
}

/** Farebná matematika (sRGB, WCAG). */
object ColorMath {

    fun linear(channel: Int): Float {
        val c = channel / 255f
        return if (c <= 0.04045f) c / 12.92f else ((c + 0.055f) / 1.055f).pow(2.4f)
    }

    fun srgb(linear: Float): Int {
        val c = linear.coerceIn(0f, 1f)
        val v = if (c <= 0.0031308f) c * 12.92f else 1.055f * c.pow(1f / 2.4f) - 0.055f
        return (v * 255f).roundToInt().coerceIn(0, 255)
    }

    /** Relatívny jas farby (priehľadnosť sa ignoruje). */
    fun luminance(argb: Int): Float =
        0.2126f * linear(argb shr 16 and 0xFF) + 0.7152f * linear(argb shr 8 and 0xFF) + 0.0722f * linear(argb and 0xFF)

    /** Kontrastný pomer dvoch jasov (1–21). */
    fun contrast(l1: Float, l2: Float): Float = (max(l1, l2) + 0.05f) / (min(l1, l2) + 0.05f)

    /** [over] (s priehľadnosťou) nakreslená cez nepriehľadnú [under]. */
    fun over(over: Int, under: Int): Int {
        val a = (over ushr 24) / 255f
        fun mix(shift: Int): Int {
            val o = over shr shift and 0xFF
            val u = under shr shift and 0xFF
            return (o * a + u * (1f - a)).roundToInt().coerceIn(0, 255)
        }
        return OPAQUE or (mix(16) shl 16) or (mix(8) shl 8) or mix(0)
    }

    /** Priemer farieb s priehľadnosťou (napr. prechod skla dosky → jedna farba). */
    fun mix(colors: List<Int>): Int {
        if (colors.isEmpty()) return 0
        fun avg(shift: Int) = (colors.sumOf { it ushr shift and 0xFF }.toFloat() / colors.size).roundToInt().coerceIn(0, 255)
        return (avg(24) shl 24) or (avg(16) shl 16) or (avg(8) shl 8) or avg(0)
    }

    /** HSL: odtieň 0–360, sýtosť a svetlosť 0–1. */
    fun toHsl(argb: Int): Triple<Float, Float, Float> {
        val r = (argb shr 16 and 0xFF) / 255f
        val g = (argb shr 8 and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        val mx = max(r, max(g, b))
        val mn = min(r, min(g, b))
        val l = (mx + mn) / 2f
        val d = mx - mn
        if (d < 1e-6f) return Triple(0f, 0f, l)
        val s = d / (1f - abs(2f * l - 1f))
        val h = when (mx) {
            r -> 60f * (((g - b) / d) % 6f)
            g -> 60f * ((b - r) / d + 2f)
            else -> 60f * ((r - g) / d + 4f)
        }
        return Triple((h + 360f) % 360f, s.coerceIn(0f, 1f), l)
    }

    fun fromHsl(h: Float, s: Float, l: Float, alpha: Int = 0xFF): Int {
        val c = (1f - abs(2f * l - 1f)) * s
        val x = c * (1f - abs((h / 60f) % 2f - 1f))
        val m = l - c / 2f
        val (r, g, b) = when ((h / 60f).toInt().coerceIn(0, 5)) {
            0 -> Triple(c, x, 0f)
            1 -> Triple(x, c, 0f)
            2 -> Triple(0f, c, x)
            3 -> Triple(0f, x, c)
            4 -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        fun ch(v: Float) = ((v + m) * 255f).roundToInt().coerceIn(0, 255)
        return (alpha.coerceIn(0, 255) shl 24) or (ch(r) shl 16) or (ch(g) shl 8) or ch(b)
    }
}

/** Vzorkovanie tapety pod widgetom. */
object WallpaperSampling {

    /**
     * Obdĺžnik na obrazovke [screenW]×[screenH] → obdĺžnik v obrázku tapety [wallW]×[wallH].
     * Systém kreslí tapetu ako „center crop" (vyplní displej, prebytok oreže z oboch strán) –
     * preto po otočení displeja pod widgetom leží iná časť tapety.
     */
    fun screenToWallpaper(
        left: Float, top: Float, right: Float, bottom: Float,
        screenW: Float, screenH: Float, wallW: Float, wallH: Float,
    ): FloatArray {
        val scale = max(screenW / wallW, screenH / wallH)
        val offsetX = (wallW * scale - screenW) / 2f
        val offsetY = (wallH * scale - screenH) / 2f
        fun wx(px: Float) = ((px + offsetX) / scale).coerceIn(0f, wallW)
        fun wy(px: Float) = ((px + offsetY) / scale).coerceIn(0f, wallH)
        return floatArrayOf(wx(left), wy(top), wx(right), wy(bottom))
    }

    /**
     * Priemerná farba pixelov obrázka [width]×[height] v obdĺžniku (priemer v lineárnom
     * priestore, každý [step]-tý pixel – na odhad jasu to stačí a je to rýchle).
     */
    fun average(pixels: IntArray, width: Int, height: Int, left: Int, top: Int, right: Int, bottom: Int, step: Int = 1): Backdrop {
        val l = left.coerceIn(0, width - 1)
        val t = top.coerceIn(0, height - 1)
        val r = right.coerceIn(l + 1, width)
        val b = bottom.coerceIn(t + 1, height)
        var sr = 0.0
        var sg = 0.0
        var sb = 0.0
        var n = 0
        val s = step.coerceAtLeast(1)
        var y = t
        while (y < b) {
            var x = l
            val row = y * width
            while (x < r) {
                val p = pixels[row + x]
                sr += LINEAR[p shr 16 and 0xFF]
                sg += LINEAR[p shr 8 and 0xFF]
                sb += LINEAR[p and 0xFF]
                n++
                x += s
            }
            y += s
        }
        if (n == 0) return Backdrop.UNKNOWN
        val color = OPAQUE or
            (ColorMath.srgb((sr / n).toFloat()) shl 16) or
            (ColorMath.srgb((sg / n).toFloat()) shl 8) or
            ColorMath.srgb((sb / n).toFloat())
        val luminance = (0.2126 * sr / n + 0.7152 * sg / n + 0.0722 * sb / n).toFloat()
        return Backdrop(luminance, color)
    }

    /** Krok vzorkovania, aby sa prešlo najviac ~[budget] pixelov. */
    fun stepFor(width: Int, height: Int, budget: Int = 6_000): Int {
        val area = width.toLong() * height
        if (area <= budget) return 1
        return kotlin.math.sqrt(area.toDouble() / budget).toInt().coerceAtLeast(1)
    }

    /**
     * Priemer tapety (obrázok [width]×[height]) pod časťou [area] widgetu, ktorý na obrazovke
     * [screenW]×[screenH] zaberá [widget].
     */
    fun sample(
        pixels: IntArray, width: Int, height: Int,
        widget: ScreenRect, screenW: Float, screenH: Float, area: Area,
    ): Backdrop {
        val (l, t, r, b) = region(widget, screenW, screenH, width, height, area)
        return average(pixels, width, height, l, t, r, b, stepFor(r - l, b - t))
    }

    /**
     * Pixely obrázka tapety [width]×[height] (vľavo, hore, vpravo, dole – aspoň 1×1) pod časťou
     * [area] widgetu [widget] na obrazovke [screenW]×[screenH].
     */
    fun region(widget: ScreenRect, screenW: Float, screenH: Float, width: Int, height: Int, area: Area): IntArray {
        val part = widget.part(area)
        val r = screenToWallpaper(part.left, part.top, part.right, part.bottom, screenW, screenH, width.toFloat(), height.toFloat())
        val l = r[0].toInt().coerceIn(0, width - 1)
        val t = r[1].toInt().coerceIn(0, height - 1)
        val rr = kotlin.math.ceil(r[2]).toInt().coerceIn(l + 1, width)
        val b = kotlin.math.ceil(r[3]).toInt().coerceIn(t + 1, height)
        return intArrayOf(l, t, rr, b)
    }

    private val LINEAR = FloatArray(256) { ColorMath.linear(it) }
}

/** Obdĺžnik na obrazovke v px. */
data class ScreenRect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top

    /** Časť [area] tohto obdĺžnika (zlomky jeho rozmerov). */
    fun part(area: Area) = ScreenRect(
        left + width * area.left,
        top + height * area.top,
        left + width * area.right,
        top + height * area.bottom,
    )
}

/**
 * Kde na obrazovke widget leží. Launcher to widgetu nepovie – presnú polohu prezradí až ťuk
 * (systém k nemu pridá obdĺžnik ťuknutého widgetu). Dovtedy odhad.
 */
object WidgetPlacementMath {

    /** Odhad bez ťuku: hodiny bývajú hore na ploche, vodorovne na stred. */
    const val GUESS_TOP = 0.08f

    fun guess(screenW: Float, screenH: Float, widgetW: Float, widgetH: Float): ScreenRect {
        val w = widgetW.coerceAtMost(screenW)
        val h = widgetH.coerceAtMost(screenH)
        val left = (screenW - w) / 2f
        val top = (screenH * GUESS_TOP).coerceAtMost(screenH - h).coerceAtLeast(0f)
        return ScreenRect(left, top, left + w, top + h)
    }

    /**
     * Poloha naučená v druhej orientácii ([other] na obrazovke [otherW]×[otherH]) prenesená po
     * otočení: mriežka plochy sa otočí s displejom, takže stred widgetu ostáva v rovnakom pomere.
     */
    fun rotated(other: ScreenRect, otherW: Float, otherH: Float, screenW: Float, screenH: Float, widgetW: Float, widgetH: Float): ScreenRect {
        val cx = (other.left + other.right) / 2f / otherW.coerceAtLeast(1f) * screenW
        val cy = (other.top + other.bottom) / 2f / otherH.coerceAtLeast(1f) * screenH
        return centered(cx, cy, screenW, screenH, widgetW, widgetH)
    }

    /**
     * Naučená poloha pre aktuálnu veľkosť widgetu: po zmene veľkosti launcher widget rozťahuje
     * od ľavého horného rohu, preto roh ostáva a rozmer sa vezme nový.
     */
    fun resized(learned: ScreenRect, screenW: Float, screenH: Float, widgetW: Float, widgetH: Float): ScreenRect {
        val close = kotlin.math.abs(learned.width - widgetW) <= widgetW * SIZE_TOLERANCE &&
            kotlin.math.abs(learned.height - widgetH) <= widgetH * SIZE_TOLERANCE
        if (close) return learned
        val w = widgetW.coerceAtMost(screenW)
        val h = widgetH.coerceAtMost(screenH)
        val left = learned.left.coerceIn(0f, screenW - w)
        val top = learned.top.coerceIn(0f, screenH - h)
        return ScreenRect(left, top, left + w, top + h)
    }

    /** Nové ťuknutie je inde (posunutý widget) – treba prekresliť farby. */
    fun moved(old: ScreenRect?, new: ScreenRect, screenW: Float, screenH: Float): Boolean {
        if (old == null) return true
        val tol = minOf(screenW, screenH) * MOVE_TOLERANCE
        return kotlin.math.abs(old.left - new.left) > tol || kotlin.math.abs(old.top - new.top) > tol ||
            kotlin.math.abs(old.right - new.right) > tol || kotlin.math.abs(old.bottom - new.bottom) > tol
    }

    private fun centered(cx: Float, cy: Float, screenW: Float, screenH: Float, widgetW: Float, widgetH: Float): ScreenRect {
        val w = widgetW.coerceAtMost(screenW)
        val h = widgetH.coerceAtMost(screenH)
        val left = (cx - w / 2f).coerceIn(0f, screenW - w)
        val top = (cy - h / 2f).coerceIn(0f, screenH - h)
        return ScreenRect(left, top, left + w, top + h)
    }

    private const val SIZE_TOLERANCE = 0.2f
    private const val MOVE_TOLERANCE = 0.02f
}
