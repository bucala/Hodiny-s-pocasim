package sk.bucala.flipweather.ui.homewidget

import androidx.compose.ui.geometry.Rect
import sk.bucala.flipweather.settings.FunPosition
import kotlin.math.ceil

/**
 * Hodinové prekvapenie na widgete: animácia zo snímok (res/drawable-nodpi/fun_frame_*,
 * generuje tools/import_fun_gif.py). Za `fadeMs` sa objaví z priehľadnej, odohrá `cycles`
 * cyklov a za `fadeMs` zmizne. ViewFlipper prepína snímky pevným intervalom, preto je celý
 * priebeh vopred rozpísaný na kroky (snímka + priehľadnosť).
 */
object FunAnimation {

    /** Prázdne kroky na konci – ak by koncová aktualizácia meškala, slučka sa hneď nezopakuje. */
    const val TAIL_STEPS = 20

    /** Jeden krok ViewFlipperu: index snímky a priehľadnosť 0..255. */
    data class Step(val frame: Int, val alpha: Int)

    fun steps(frameCount: Int, frameMs: Int, fadeMs: Int = 2000, cycles: Int = 6): List<Step> {
        if (frameCount <= 0 || frameMs <= 0) return emptyList()
        val fadeIn = ceil(fadeMs / frameMs.toDouble()).toInt().coerceAtLeast(1)
        val fadeOut = fadeIn
        val full = frameCount * cycles.coerceAtLeast(1)
        var frame = 0
        val out = ArrayList<Step>(fadeIn + full + fadeOut)
        // Snímky bežia plynule cez celé objavenie, 6 cyklov aj miznutie.
        for (i in 0 until fadeIn) out += Step(frame++ % frameCount, (255 * (i + 1) / fadeIn))
        repeat(full) { out += Step(frame++ % frameCount, 255) }
        for (i in 0 until fadeOut) out += Step(frame++ % frameCount, (255 * (fadeOut - 1 - i) / fadeOut))
        return out
    }

    /** Trvanie celého vystúpenia (bez prázdneho chvosta) v ms. */
    fun durationMs(frameCount: Int, frameMs: Int, fadeMs: Int = 2000, cycles: Int = 6): Long =
        steps(frameCount, frameMs, fadeMs, cycles).size.toLong() * frameMs

    /**
     * Obdĺžnik animácie vo widgete (px). Výška = [size] × výška widgetu, šírka podľa pomeru
     * snímok; nikdy nepresiahne widget. [edgePx] = odstup od okraja (ako obsah widgetu).
     */
    fun placement(
        widgetW: Float,
        widgetH: Float,
        aspect: Float,
        position: FunPosition,
        size: Float,
        edgePx: Float,
    ): Rect {
        var h = (widgetH * size).coerceAtMost(widgetH)
        var w = h * aspect
        val maxW = (widgetW - 2 * edgePx).coerceAtLeast(1f)
        if (w > maxW) {
            w = maxW
            h = w / aspect
        }
        val left = when (position) {
            FunPosition.BOTTOM_END, FunPosition.TOP_END -> widgetW - edgePx - w
            FunPosition.BOTTOM_CENTER -> (widgetW - w) / 2f
            FunPosition.BOTTOM_START -> edgePx
        }
        val top = if (position == FunPosition.TOP_END) 0f else widgetH - h
        return Rect(left, top, left + w, top + h)
    }

    /** Ďalší čas prehrania: násobok [intervalMin] od miestnej polnoci (epoch ms). */
    fun nextSlot(nowMs: Long, offsetMs: Long, intervalMin: Int): Long {
        val step = intervalMin.coerceAtLeast(1) * 60_000L
        val local = nowMs + offsetMs
        val day = Math.floorDiv(local, 86_400_000L) * 86_400_000L
        val next = day + (Math.floorDiv(local - day, step) + 1) * step
        return next - offsetMs
    }
}
