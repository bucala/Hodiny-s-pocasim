package sk.bucala.flipweather.ui.homewidget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TapCounterTest {

    @Test
    fun sixQuickTapsTrigger() {
        val c = TapCounter(6, 800)
        val results = (0 until 6).map { c.tap(1_000L + it * 150) }
        assertEquals(listOf(false, false, false, false, false, true), results)
    }

    @Test
    fun pauseResetsSeries() {
        val c = TapCounter(6, 800)
        repeat(4) { c.tap(1_000L + it * 150) }
        // Dlhá pauza → začína sa odznova, 5 ďalších ťukov ešte nestačí.
        val after = (0 until 5).map { c.tap(5_000L + it * 150) }
        assertFalse(after.any { it })
        assertTrue(c.tap(5_000L + 5 * 150))
    }

    @Test
    fun startsOverAfterTrigger() {
        val c = TapCounter(6, 800)
        repeat(6) { c.tap(1_000L + it * 100) }
        val next = (0 until 5).map { c.tap(2_000L + it * 100) }
        assertFalse(next.any { it })
    }
}
