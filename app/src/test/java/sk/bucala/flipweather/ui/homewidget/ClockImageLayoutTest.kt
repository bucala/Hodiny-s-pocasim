package sk.bucala.flipweather.ui.homewidget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import sk.bucala.flipweather.settings.ClockAlignment
import sk.bucala.flipweather.ui.widget.WidgetLayout

class ClockImageLayoutTest {

    private val anton = FontMetricsEm(
        pairWidth = 0.98f,
        separatorWidth = 0.25f,
        capHeight = 0.871f,
        ascent = 1.177f,
        descent = 0.329f,
        dateColumnWidth = 2.6f,
    )

    private fun spec(alignment: ClockAlignment, separator: Boolean = false) = HomeWidgetSpecs.simple(
        widthPx = 1000f,
        heightPx = 760f,
        layout = WidgetLayout.STANDARD,
        alignment = alignment,
        showSeparator = separator,
        widthScale = 0.58f,
        metrics = anton,
        canCrop = true,
    )

    private fun widths(spec: SimpleHomeSpec) = ClockTextWidths(
        hours = spec.fontPx * 0.49f * spec.widthScale * 2,
        separator = spec.fontPx * 0.25f * spec.widthScale,
        minutes = spec.fontPx * 0.49f * spec.widthScale * 2,
        date = spec.dateLinePx * 2.4f * spec.widthScale,
    )

    @Test
    fun `cas s datumom - dva riadky datumu presne vo vyske cislic`() {
        val spec = spec(ClockAlignment.START_WITH_DATE)
        assertTrue(spec.dateVisible)
        val w = widths(spec)
        val l = ClockImageLayout.of(spec, anton.capHeight, w, showSeparator = false, center = false)

        assertEquals(spec.clockHeightPx, l.contentHeight, 0.01f)
        assertEquals(l.padTop + spec.timeHeightPx, l.hoursBaseline, 0.01f)
        assertEquals(l.hoursX + w.hours, l.minutesX, 0.01f)
        assertEquals(l.hoursBaseline, l.minutesBaseline, 0.01f)
        assertNull(l.separatorX)
        // Dátum vpravo od minút, spodný riadok na účiarí času, horný končí vrcholom číslic.
        assertEquals(l.minutesX + w.minutes + spec.dateGapPx, l.dateX, 0.01f)
        assertEquals(l.hoursBaseline, l.dateBaseline, 0.01f)
        assertEquals(l.padTop + spec.dateLinePx * anton.capHeight, l.dayBaseline, 0.01f)
        assertEquals(w.hours + w.minutes + spec.dateGapPx + w.date, l.contentWidth, 0.01f)
        assertEquals(l.padStart + l.contentWidth + l.padEnd, l.width, 0.01f)
        assertEquals(l.padTop + l.contentHeight + l.padBottom, l.height, 0.01f)
        // Miesto pre mäkčeň nad verzálkami dňa (ŠTVRTOK).
        assertTrue(l.padTop >= spec.dateLinePx * ClockImageLayout.ACCENT_PAD)
    }

    @Test
    fun `dvojbodka medzi hodinami a minutami`() {
        val spec = spec(ClockAlignment.START, separator = true)
        val w = widths(spec)
        val l = ClockImageLayout.of(spec, anton.capHeight, w, showSeparator = true, center = false)
        assertEquals(l.hoursX + w.hours, l.separatorX!!, 0.01f)
        assertEquals(l.separatorX!! + w.separator, l.minutesX, 0.01f)
        assertEquals(ClockImageLayout.SHADOW_PAD, l.padTop, 0.01f)
    }

    @Test
    fun `pod sebou na stred - minuty pod hodinami bez dvojbodky`() {
        val spec = spec(ClockAlignment.STACKED, separator = true)
        assertTrue(spec.stacked)
        val w = widths(spec).copy(minutes = widths(spec).hours * 1.2f)
        val l = ClockImageLayout.of(spec, anton.capHeight, w, showSeparator = true, center = true)
        assertNull(l.separatorX)
        assertEquals(l.hoursBaseline + spec.stackGapPx + spec.timeHeightPx, l.minutesBaseline, 0.01f)
        assertEquals(spec.clockHeightPx, l.contentHeight, 0.01f)
        // Širší riadok (minúty) začína na okraji, užší je vycentrovaný.
        assertEquals(l.padStart, l.minutesX, 0.01f)
        assertEquals(l.padStart + (w.minutes - w.hours) / 2f, l.hoursX, 0.01f)
    }

    @Test
    fun `teplota orezana na vysku cislic s rezervou pre tien`() {
        val t = TextImageLayout.of(textWidth = 120f, fontPx = 100f, capHeightEm = 0.8f, pad = 5f)
        assertEquals(130f, t.width, 0.01f)
        assertEquals(90f, t.height, 0.01f)
        assertEquals(85f, t.baseline, 0.01f)
    }
}
