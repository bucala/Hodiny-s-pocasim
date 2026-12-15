package sk.bucala.flipweather.homewidget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import sk.bucala.flipweather.ui.homewidget.ClockImageLayout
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
    ): Rendered {
        val time = paint(typeface, spec.fontPx, spec.widthScale)
        val amPm = paint(typeface, spec.fontPx * 0.22f, 1f)
        val dates = paint(typeface, spec.dateLinePx.coerceAtLeast(1f), spec.widthScale)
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
    fun text(text: String, typeface: Typeface, fontPx: Float, scaleX: Float, capHeightEm: Float, color: Int): Pair<Bitmap, TextImageLayout> {
        val paint = paint(typeface, fontPx, scaleX)
        val layout = TextImageLayout.of(paint.measureText(text), fontPx, capHeightEm)
        val bitmap = bitmap(layout.width, layout.height)
        Canvas(bitmap).draw(text, layout.pad, layout.baseline, paint, color)
        return bitmap to layout
    }

    private fun paint(typeface: Typeface, sizePx: Float, scaleX: Float) = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        this.typeface = typeface
        textSize = sizePx
        textScaleX = scaleX
        setShadowLayer(SHADOW_RADIUS, 0f, SHADOW_DY, SHADOW_COLOR)
    }

    private fun bitmap(width: Float, height: Float): Bitmap =
        Bitmap.createBitmap(ceil(width).toInt().coerceAtLeast(1), ceil(height).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)

    private fun Canvas.draw(text: String, x: Float, baseline: Float, paint: Paint, color: Int) {
        paint.color = color
        drawText(text, x, baseline, paint)
    }
}
