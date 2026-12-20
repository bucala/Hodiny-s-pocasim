package sk.bucala.flipweather.homewidget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import sk.bucala.flipweather.ui.homewidget.ClockImageLayout
import sk.bucala.flipweather.ui.homewidget.ClockTones
import sk.bucala.flipweather.ui.homewidget.ClockTextWidths
import sk.bucala.flipweather.ui.homewidget.SimpleHomeSpec
import sk.bucala.flipweather.ui.homewidget.TextImageLayout
import kotlin.math.ceil

/**
 * Čas a teplota jednoduchého dizajnu ako bitmapy vo zvolenom fonte.
 *
 * Launcher by TextClock/TextView s fontom z aplikácie vykreslil systémovým písmom
 * (RemoteViews sa nafukujú v obmedzenom kontexte, ktorý fonty z resources nenačíta).
 */
internal object ClockImages {

    /** Tmavý tieň pod svetlými číslicami (pod tmavými sa použije svetlé „halo" – [ClockTones.shadowFor]). */
    private const val SHADOW_COLOR = 0x99000000.toInt()
    private const val SHADOW_RADIUS = 10f
    private const val SHADOW_DY = 3f

    /** Texty času v jednom okamihu. */
    data class ClockTexts(
        val hours: String,
        val minutes: String,
        val amPm: String?,
        val day: String,
        val date: String,
    )

    class Rendered(val clock: Bitmap, val separator: Bitmap?, val layout: ClockImageLayout)

    fun clock(
        spec: SimpleHomeSpec,
        typeface: Typeface,
        capHeightEm: Float,
        texts: ClockTexts,
        hourColor: Int,
        minuteColor: Int,
        showSeparator: Boolean,
        center: Boolean,
        shadow: Int = SHADOW_COLOR,
    ): Rendered {
        val time = paint(typeface, spec.fontPx, spec.widthScale, shadow)
        val amPm = paint(typeface, spec.fontPx * 0.22f, 1f, shadow)
        val dates = paint(typeface, spec.dateLinePx.coerceAtLeast(1f), spec.widthScale, shadow)
        val widths = ClockTextWidths(
            hours = time.measureText(texts.hours),
            separator = time.measureText(":"),
            minutes = time.measureText(texts.minutes),
            amPm = texts.amPm?.let { amPm.measureText(it) + spec.fontPx * 0.04f } ?: 0f,
            date = if (spec.dateVisible) maxOf(dates.measureText(texts.day), dates.measureText(texts.date)) else 0f,
        )
        val layout = ClockImageLayout.of(spec, capHeightEm, widths, showSeparator, center)
        val bitmap = bitmap(layout.width, layout.height)
        Canvas(bitmap).apply {
            draw(texts.hours, layout.hoursX, layout.hoursBaseline, time, hourColor)
            draw(texts.minutes, layout.minutesX, layout.minutesBaseline, time, minuteColor)
            texts.amPm?.let { draw(it, layout.amPmX + spec.fontPx * 0.04f, layout.hoursBaseline, amPm, minuteColor) }
            if (spec.dateVisible) {
                draw(texts.day, layout.dateX, layout.dayBaseline, dates, hourColor)
                draw(texts.date, layout.dateX, layout.dateBaseline, dates, hourColor)
            }
        }
        // Dvojbodka zvlášť: vo ViewFlipperi môže blikať bez prekresľovania času.
        val separator = layout.separatorX?.let {
            bitmap(widths.separator + 2 * ClockImageLayout.SHADOW_PAD, layout.height).also { b ->
                Canvas(b).draw(":", ClockImageLayout.SHADOW_PAD, layout.hoursBaseline, time, hourColor)
            }
        }
        return Rendered(bitmap, separator, layout)
    }

    /** Teplota: jeden riadok orezaný na výšku číslic. */
    fun text(
        text: String,
        typeface: Typeface,
        fontPx: Float,
        scaleX: Float,
        capHeightEm: Float,
        color: Int,
        shadow: Int = SHADOW_COLOR,
    ): Pair<Bitmap, TextImageLayout> {
        val paint = paint(typeface, fontPx, scaleX, shadow)
        val layout = TextImageLayout.of(paint.measureText(text), fontPx, capHeightEm)
        val bitmap = bitmap(layout.width, layout.height)
        Canvas(bitmap).draw(text, layout.pad, layout.baseline, paint, color)
        return bitmap to layout
    }

    private fun paint(typeface: Typeface, sizePx: Float, scaleX: Float, shadow: Int) = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        this.typeface = typeface
        textSize = sizePx
        textScaleX = scaleX
        // Svetlé halo pod tmavými číslicami je jemnejšie (menší posun) – inak by pôsobilo ako druhý obrys.
        val light = shadow != SHADOW_COLOR && (shadow ushr 16 and 0xFF) > 0x80
        setShadowLayer(if (light) SHADOW_RADIUS * 0.8f else SHADOW_RADIUS, 0f, if (light) SHADOW_DY / 3f else SHADOW_DY, shadow)
    }

    private fun bitmap(width: Float, height: Float): Bitmap =
        Bitmap.createBitmap(ceil(width).toInt().coerceAtLeast(1), ceil(height).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)

    private fun Canvas.draw(text: String, x: Float, baseline: Float, paint: Paint, color: Int) {
        paint.color = color
        drawText(text, x, baseline, paint)
    }
}
