package sk.bucala.flipweather.ui.homewidget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import sk.bucala.flipweather.settings.ClockAlignment
import sk.bucala.flipweather.ui.widget.WidgetLayout

class HomeWidgetSpecsTest {

    /** Približné metriky Anton (zmerané z TTF) a Roboto Condensed Bold. */
    private val anton = FontMetricsEm(
        pairWidth = 0.98f,
        separatorWidth = 0.25f,
        capHeight = 0.871f,
        ascent = 1.177f,
        descent = 0.329f,
        dateColumnWidth = 2.6f,
    )
    private val condensed = FontMetricsEm(
        pairWidth = 0.96f,
        separatorWidth = 0.22f,
        capHeight = 0.711f,
        ascent = 0.928f,
        descent = 0.244f,
    )

    /** Typické veľkosti v px pri hustote 2.75 (Pixel launcher: 4×2, 4×3, 4×4; HyperOS má väčšie bunky). */
    private val sizes = listOf(
        Triple(340f, 130f, WidgetLayout.COMPACT),
        Triple(340f, 203f, WidgetLayout.STANDARD),
        Triple(340f, 276f, WidgetLayout.MAX_AREA),
        Triple(390f, 180f, WidgetLayout.STANDARD),
        Triple(520f, 276f, WidgetLayout.MAX_AREA),
    ).map { (w, h, l) -> Triple(w * 2.75f, h * 2.75f, l) }

    @Test
    fun `layout follows the number of home screen rows`() {
        assertEquals(WidgetLayout.COMPACT, widgetLayoutForHeight(130f))
        assertEquals(WidgetLayout.STANDARD, widgetLayoutForHeight(203f))
        assertEquals(WidgetLayout.MAX_AREA, widgetLayoutForHeight(276f))
    }

    @Test
    fun `simple design always fits the widget`() {
        for ((w, h, layout) in sizes) for (alignment in ClockAlignment.entries) for (canCrop in listOf(true, false)) {
            val spec = HomeWidgetSpecs.simple(w, h, layout, alignment, showSeparator = alignment == ClockAlignment.CENTER, widthScale = 0.58f, metrics = anton, canCrop = canCrop, minTextPx = 11f * 2.75f)
            val ctx = "$w×$h $layout $alignment crop=$canCrop"
            assertTrue("height $ctx: ${spec.totalHeightPx} > $h", spec.totalHeightPx <= h * (1f - 2 * HomeWidgetSpecs.EDGE_FRACTION) + 0.5f)
            val timeWidth = spec.fontPx * (anton.pairWidth * 2 + if (alignment == ClockAlignment.CENTER) anton.separatorWidth else 0f) * 0.58f
            val dateWidth = if (spec.dateVisible) spec.dateGapPx + spec.dateLinePx * anton.dateColumnWidth * 0.58f else 0f
            assertTrue("width $ctx", timeWidth + dateWidth <= w * (1f - 2 * HomeWidgetSpecs.EDGE_FRACTION) + 0.5f)
            assertTrue("time must stay readable $ctx", spec.timeHeightPx > h * 0.25f)
            assertTrue("small text readable $ctx", spec.labelPx >= 11f * 2.75f && spec.forecastTextPx >= 11f * 2.75f * 0.95f)
            if (canCrop) {
                // Oreže presne prázdne miesto nad číslicami a pod účiarím.
                assertEquals(-(anton.ascent - anton.capHeight) * spec.fontPx, spec.cropTopPx, 0.01f)
                assertEquals(spec.fontPx * anton.capHeight, spec.timeHeightPx, 0.01f)
            } else {
                assertEquals(0f, spec.cropTopPx, 0f)
            }
        }
    }

    @Test
    fun `day and date column is as tall as the time`() {
        val (w, h, layout) = sizes[1]
        val spec = HomeWidgetSpecs.simple(w, h, layout, ClockAlignment.START_WITH_DATE, false, 0.58f, anton, canCrop = true)
        assertTrue(spec.dateVisible)
        assertEquals(spec.timeHeightPx, 2 * spec.dateLinePx * anton.capHeight + spec.dateLineGapPx, 0.5f)
    }

    @Test
    fun `no date column for the other alignments`() {
        val (w, h, layout) = sizes[1]
        assertFalse(HomeWidgetSpecs.simple(w, h, layout, ClockAlignment.START, false, 0.58f, anton, true).dateVisible)
        assertFalse(HomeWidgetSpecs.simple(w, h, layout, ClockAlignment.CENTER, true, 0.58f, anton, true).dateVisible)
    }

    @Test
    fun `flip design fits and digits sit on the split`() {
        for ((w, h, layout) in sizes) {
            val spec = HomeWidgetSpecs.flip(w, h, layout, condensed)
            val ctx = "$w×$h $layout"
            assertTrue("height $ctx: ${spec.totalHeightPx} > $h", spec.totalHeightPx <= h + 0.5f)
            assertTrue("width $ctx", spec.cardsLeft >= spec.pad - 0.5f)
            assertTrue("dock only from 3 rows $ctx", (layout == WidgetLayout.COMPACT) == (spec.dockH == 0f))
            assertTrue("padding $ctx", spec.digitPaddingTop >= 0f)
            // Stred číslic (účiaria − polovica výšky číslic) leží na štrbine v strede karty.
            val baseline = spec.digitPaddingTop + condensed.ascent * spec.digitFontPx
            val digitCenter = baseline - condensed.capHeight * spec.digitFontPx / 2f
            assertEquals("centre $ctx", spec.cardH / 2f, digitCenter, 0.5f)
            // Hero ikona prekrýva spodnú tretinu kariet a zmestí sa na sklenenú dosku.
            assertTrue(spec.heroTop < spec.pad + spec.cardH * 0.67f)
            assertTrue(spec.heroTop + spec.heroSize <= spec.glassH)
        }
    }

    @Test
    fun `flip cards use the available room on a 4x2 widget`() {
        val spec = HomeWidgetSpecs.flip(340f * 2.75f, 130f * 2.75f, WidgetLayout.COMPACT, condensed)
        // Karty nesmú byť drobné: aspoň ~65 dp vysoké.
        assertTrue(spec.cardH / 2.75f > 65f)
    }
}
