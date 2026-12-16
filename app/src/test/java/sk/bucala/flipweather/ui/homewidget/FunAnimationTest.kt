package sk.bucala.flipweather.ui.homewidget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import sk.bucala.flipweather.settings.FunPosition

class FunAnimationTest {

    @Test
    fun `fades in over 2 s, plays 6 full cycles, fades out over 2 s`() {
        val steps = FunAnimation.steps(frameCount = 40, frameMs = 100)
        assertEquals(20 + 6 * 40 + 20, steps.size)
        val fadeIn = steps.take(20)
        assertTrue(fadeIn.zipWithNext().all { (a, b) -> b.alpha > a.alpha })
        assertTrue(fadeIn.first().alpha < 20)
        assertEquals(255, fadeIn.last().alpha)
        assertTrue(steps.subList(20, 260).all { it.alpha == 255 })
        val fadeOut = steps.takeLast(20)
        assertTrue(fadeOut.zipWithNext().all { (a, b) -> b.alpha < a.alpha })
        assertEquals(0, fadeOut.last().alpha)
        // Snímky idú plynule za sebou cez všetky fázy.
        assertEquals((0 until steps.size).map { it % 40 }, steps.map { it.frame })
        assertEquals(28_000L, FunAnimation.durationMs(40, 100))
    }

    @Test
    fun `no frames means no animation`() {
        assertTrue(FunAnimation.steps(0, 100).isEmpty())
    }

    @Test
    fun `custom fade and cycle count`() {
        val steps = FunAnimation.steps(frameCount = 10, frameMs = 100, fadeMs = 500, cycles = 2)
        assertEquals(5 + 20 + 5, steps.size)
        assertEquals(3_000L, FunAnimation.durationMs(10, 100, 500, 2))
    }

    @Test
    fun `placement puts the animation in the chosen corner`() {
        // Widget 1000×400, snímky 1:1, veľkosť 55 % → 220×220, okraj 20.
        val br = FunAnimation.placement(1000f, 400f, 1f, FunPosition.BOTTOM_END, 0.55f, 20f)
        assertEquals(760f, br.left, 1e-3f)
        assertEquals(180f, br.top, 1e-3f)
        assertEquals(400f, br.bottom, 1e-3f)
        assertEquals(20f, FunAnimation.placement(1000f, 400f, 1f, FunPosition.BOTTOM_START, 0.55f, 20f).left, 1e-3f)
        assertEquals(390f, FunAnimation.placement(1000f, 400f, 1f, FunPosition.BOTTOM_CENTER, 0.55f, 20f).left, 1e-3f)
        assertEquals(0f, FunAnimation.placement(1000f, 400f, 1f, FunPosition.TOP_END, 0.55f, 20f).top, 1e-3f)
        // Úzky widget: šírka sa zmestí medzi okraje, výška sa zmenší podľa pomeru.
        val narrow = FunAnimation.placement(200f, 400f, 1f, FunPosition.BOTTOM_END, 1f, 20f)
        assertEquals(160f, narrow.width, 1e-3f)
        assertEquals(160f, narrow.height, 1e-3f)
    }

    @Test
    fun `next slot is aligned to the interval from local midnight`() {
        val offset = 3_600_000L // UTC+1
        // 10:20 miestneho času → 11:00 (hodinovo), 10:30 (polhodinovo), 12:00 (2 h).
        val now = (10 * 60 + 20) * 60_000L - offset
        assertEquals((11 * 60) * 60_000L - offset, FunAnimation.nextSlot(now, offset, 60))
        assertEquals((10 * 60 + 30) * 60_000L - offset, FunAnimation.nextSlot(now, offset, 30))
        assertEquals((12 * 60) * 60_000L - offset, FunAnimation.nextSlot(now, offset, 120))
        // Presne na hranici → až ďalší slot.
        assertEquals((12 * 60) * 60_000L - offset, FunAnimation.nextSlot((11 * 60) * 60_000L - offset, offset, 60))
    }
}
