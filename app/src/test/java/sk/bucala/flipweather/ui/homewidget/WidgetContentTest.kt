package sk.bucala.flipweather.ui.homewidget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import sk.bucala.flipweather.settings.ClockAlignment
import sk.bucala.flipweather.settings.DeviceMode
import sk.bucala.flipweather.settings.ExtraVisibility
import sk.bucala.flipweather.settings.WidgetSettings
import sk.bucala.flipweather.ui.widget.WidgetLayout

class WidgetContentTest {

    private val anton = FontMetricsEm(
        pairWidth = 0.98f,
        separatorWidth = 0.25f,
        capHeight = 0.871f,
        ascent = 1.177f,
        descent = 0.329f,
        dateColumnWidth = 2.6f,
    )
    private val flipDigits = FontMetricsEm(pairWidth = 0.96f, separatorWidth = 0.22f, capHeight = 0.711f, ascent = 0.928f, descent = 0.244f)
    private val d = 2.75f

    @Test
    fun `auto content follows the widget size`() {
        val s = WidgetSettings()
        assertEquals(WidgetContent(weather = true, forecast = false, details = false), s.contentFor(WidgetLayout.COMPACT))
        assertEquals(WidgetContent(weather = true, forecast = true, details = false), s.contentFor(WidgetLayout.STANDARD))
        assertEquals(WidgetContent(weather = true, forecast = true, details = true), s.contentFor(WidgetLayout.MAX_AREA))
    }

    @Test
    fun `explicit show and hide override auto in any layout`() {
        val s = WidgetSettings(showWeather = ExtraVisibility.HIDE, showForecast = ExtraVisibility.SHOW, showDetails = ExtraVisibility.SHOW)
        for (layout in WidgetLayout.entries) {
            val c = s.contentFor(layout)
            assertFalse(c.weather)
            assertTrue(c.forecast)
            assertTrue(c.details)
        }
    }

    @Test
    fun `clock only hides every extra`() {
        val s = WidgetSettings(clockOnly = true, showForecast = ExtraVisibility.SHOW)
        for (layout in WidgetLayout.entries) assertTrue(s.contentFor(layout).clockOnly)
    }

    @Test
    fun `tablet mode and wide arrangement`() {
        assertTrue(isTablet(DeviceMode.AUTO, 600))
        assertFalse(isTablet(DeviceMode.AUTO, 411))
        assertTrue(isTablet(DeviceMode.TABLET, 360))
        assertFalse(isTablet(DeviceMode.PHONE, 800))
        val content = WidgetContent.auto(WidgetLayout.STANDARD)
        assertEquals(WidgetArrangement.ROW, arrangementFor(tablet = true, widthDp = 560f, heightDp = 340f, content = content))
        assertEquals(WidgetArrangement.COLUMN, arrangementFor(tablet = false, widthDp = 560f, heightDp = 340f, content = content))
        assertEquals(WidgetArrangement.COLUMN, arrangementFor(tablet = true, widthDp = 560f, heightDp = 340f, content = WidgetContent.CLOCK_ONLY))
        assertTrue(minTextDp(tablet = true) > minTextDp(tablet = false))
    }

    @Test
    fun `clock only fills the widget and clock size scales only the clock`() {
        val (w, h) = 340f * d to 203f * d
        val full = HomeWidgetSpecs.simple(w, h, WidgetLayout.STANDARD, ClockAlignment.START, false, 0.58f, anton, canCrop = true, minTextPx = 11f * d)
        val only = HomeWidgetSpecs.simple(w, h, WidgetLayout.STANDARD, ClockAlignment.START, false, 0.58f, anton, canCrop = true, minTextPx = 11f * d, content = WidgetContent.CLOCK_ONLY)
        assertTrue("clock-only time ${only.timeHeightPx} > ${full.timeHeightPx}", only.timeHeightPx > full.timeHeightPx * 1.3f)
        assertTrue(only.totalHeightPx <= h)
        val small = HomeWidgetSpecs.simple(w, h, WidgetLayout.STANDARD, ClockAlignment.START, false, 0.58f, anton, canCrop = true, minTextPx = 11f * d, clockSize = 0.5f)
        // Plná veľkosť sa ešte zmenšuje, aby sa zmestili doplnky; 50 % je polovica „najväčších" hodín.
        assertTrue(small.timeHeightPx < full.timeHeightPx * 0.8f)
        assertTrue(small.timeHeightPx > full.timeHeightPx * 0.4f)
        // Doplnky sa so zmenšením hodín nezmenšia.
        assertTrue(small.labelPx >= full.labelPx - 0.01f)
    }

    @Test
    fun `stacked clock fits every size`() {
        for (layout in WidgetLayout.entries) for (tablet in listOf(false, true)) {
            val cell = previewCellDp(layout, tablet)
            val (w, h) = cell.width * d to cell.height * d
            for (content in listOf(WidgetContent.auto(layout), WidgetContent.CLOCK_ONLY)) {
                val spec = HomeWidgetSpecs.simple(w, h, layout, ClockAlignment.STACKED, false, 0.58f, anton, canCrop = true, minTextPx = minTextDp(tablet) * d, content = content)
                assertTrue(spec.stacked)
                assertTrue("$layout tablet=$tablet ${spec.totalHeightPx} > $h", spec.totalHeightPx <= h * (1f - 2 * HomeWidgetSpecs.EDGE_FRACTION) + 0.5f)
            }
        }
    }

    @Test
    fun `tablet row puts the extras next to the clock`() {
        for (layout in WidgetLayout.entries) {
            val cell = previewCellDp(layout, tablet = true)
            val (w, h) = cell.width * d to cell.height * d
            val spec = HomeWidgetSpecs.simple(
                w, h, layout, ClockAlignment.START, false, 0.58f, anton, canCrop = true, minTextPx = 12f * d,
                content = WidgetContent.auto(layout), arrangement = WidgetArrangement.ROW,
            )
            assertEquals(WidgetArrangement.ROW, spec.arrangement)
            assertTrue(spec.clockColumnPx + spec.columnGapPx + spec.extrasColumnPx <= w)
            assertTrue(spec.totalHeightPx <= h)
            assertTrue(spec.labelPx >= 12f * d * 0.99f)
        }
    }

    @Test
    fun `flip without weather has no hero and a docked forecast on tablets`() {
        val noWeather = WidgetContent(weather = false, forecast = true, details = false)
        val col = HomeWidgetSpecs.flip(340f * d, 203f * d, WidgetLayout.STANDARD, flipDigits, noWeather)
        assertFalse(col.heroVisible)
        assertTrue(col.dockVisible)
        val row = HomeWidgetSpecs.flip(560f * d, 340f * d, WidgetLayout.STANDARD, flipDigits, noWeather, WidgetArrangement.ROW)
        assertTrue(row.dockRows)
        assertTrue(row.dockLeft >= row.glassW)
        assertTrue(row.dockLeft + row.dockW <= 560f * d + 0.5f)
        val only = HomeWidgetSpecs.flip(340f * d, 203f * d, WidgetLayout.STANDARD, flipDigits, WidgetContent.CLOCK_ONLY)
        assertFalse(only.dockVisible)
        assertTrue(only.cardH > col.cardH)
    }

    @Test
    fun `extra rows make the extras bigger and everything still fits`() {
        val w = 340f * d
        val available = { h: Float -> h * (1f - 2 * HomeWidgetSpecs.EDGE_FRACTION) }
        val inner = w * (1f - 2 * HomeWidgetSpecs.EDGE_FRACTION)
        fun spec(hDp: Float, clockSize: Float = 1f, tablet: Boolean = false, width: Float = w) = HomeWidgetSpecs.simple(
            width, hDp * d, widgetLayoutForHeight(hDp), ClockAlignment.START, false, 0.58f, anton, canCrop = true,
            minTextPx = minTextDp(tablet) * d, clockSize = clockSize, tablet = tablet,
        )
        val normal = spec(276f)
        var previous = normal
        // 4×4 → 4×5 → 4×6 (o 2 riadky viac): doplnky rastú, nikdy sa nezmenšia.
        for (hDp in listOf(349f, 422f)) {
            val tall = spec(hDp)
            assertTrue("$hDp: ${tall.totalHeightPx} > ${available(hDp * d)}", tall.totalHeightPx <= available(hDp * d) + 0.5f)
            assertTrue("$hDp icon ${tall.iconPx} vs ${previous.iconPx}", tall.iconPx >= previous.iconPx - 0.01f)
            assertTrue("$hDp forecast", tall.forecastTextPx >= previous.forecastTextPx - 0.01f)
            // Riadok počasia (ikona + text) sa zmestí na šírku.
            assertTrue("$hDp width", tall.iconPx * 1.12f + tall.labelPx * 0.56f * 20f <= inner * 1.02f)
            previous = tall
        }
        assertTrue("4×6 weather is clearly bigger", previous.iconPx > normal.iconPx * 1.2f)
        // Menšie hodiny doplnky nezväčšia (zostanú rovnaké ako pri plnej veľkosti hodín).
        assertEquals(previous.iconPx, spec(422f, clockSize = 0.6f).iconPx, 0.5f)
        // Vysoký tablet: väčšie než bežný tablet a stále sa zmestí.
        val tw = 600f * d
        val tabletTall = spec(700f, tablet = true, width = tw)
        assertTrue(tabletTall.totalHeightPx <= available(700f * d) + 0.5f)
        assertTrue(tabletTall.iconPx > spec(450f, tablet = true, width = tw).iconPx)
    }
}
