package sk.bucala.flipweather.ui.homewidget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TapCounterTest {

    @Test
    fun quickTapsTriggerAtTarget() {
        for (target in 2..6) {
            val c = TapCounter(800)
            val results = (0 until target).map { c.tap(1_000L + it * 150, target) }
            assertEquals(List(target - 1) { false } + true, results)
        }
    }

    @Test
    fun pauseResetsSeries() {
        val c = TapCounter(800)
        repeat(2) { c.tap(1_000L + it * 150, 3) }
        // Dlhá pauza → začína sa odznova, 2 ďalšie ťuky ešte nestačia.
        val after = (0 until 2).map { c.tap(5_000L + it * 150, 3) }
        assertFalse(after.any { it })
        assertTrue(c.tap(5_000L + 2 * 150, 3))
    }

    @Test
    fun startsOverAfterTrigger() {
        val c = TapCounter(800)
        repeat(3) { c.tap(1_000L + it * 100, 3) }
        val next = (0 until 2).map { c.tap(1_400L + it * 100, 3) }
        assertFalse(next.any { it })
    }
}
