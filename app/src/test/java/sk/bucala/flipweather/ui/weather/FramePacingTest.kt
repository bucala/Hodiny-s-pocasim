package sk.bucala.flipweather.ui.weather

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FramePacingTest {

    private val tv = listOf(60f, 30f, 24f, 25f)
    private val tablet = listOf(60f, 90f)
    private val phone = listOf(60f, 90f, 120f)

    @Test
    fun `choices follow the display`() {
        assertEquals(listOf(0, 30, 60), FramePacing.choices(tv))
        assertEquals(listOf(0, 30, 60, 90), FramePacing.choices(tablet))
        assertEquals(listOf(0, 30, 60, 90, 120), FramePacing.choices(phone))
        // Rozkolísané hodnoty z displeja (59.94, 119.88) sa zaokrúhlia.
        assertEquals(listOf(0, 30, 60, 120), FramePacing.choices(listOf(59.94f, 119.88f)))
        // Neznámy displej: aspoň Auto, 30 a 60.
        assertEquals(listOf(0, 30, 60), FramePacing.choices(emptyList()))
        // Displej iba 30 Hz: 60 nemá zmysel.
        assertEquals(listOf(0, 30), FramePacing.choices(listOf(30f)))
    }

    @Test
    fun `unsupported stored value falls back to auto`() {
        assertEquals(120, FramePacing.sanitize(120, phone))
        assertEquals(FramePacing.AUTO, FramePacing.sanitize(120, tablet))
        assertEquals(FramePacing.AUTO, FramePacing.sanitize(90, tv))
        assertEquals(30, FramePacing.sanitize(30, tv))
        assertEquals(FramePacing.AUTO, FramePacing.sanitize(-5, phone))
    }

    @Test
    fun `auto caps ambient animations and leaves the window to the system`() {
        val auto = FramePacing.of(FramePacing.AUTO)
        assertEquals(FramePacing.DEFAULT, auto)
        assertEquals(60f, auto.ambientFps)
        assertTrue(auto.effectFps >= 120f)
        assertEquals(0f, auto.windowHz)
        val fixed = FramePacing.of(90)
        assertEquals(FramePacing(90f, 90f, 90f), fixed)
    }

    /** Koľko snímok gate pustí za 1 s pri vsync [displayHz] a cieli [fps] (s jemným chvením vsync). */
    private fun drawnPerSecond(displayHz: Float, fps: Float): Int {
        val gate = FrameGate(fps)
        val period = 1_000_000_000.0 / displayHz
        var drawn = 0
        for (i in 0 until displayHz.toInt()) {
            val jitter = if (i % 2 == 0) 300_000L else -300_000L
            if (gate.shouldDraw(1_000_000_000L + (i * period).toLong() + jitter)) drawn++
        }
        return drawn
    }

    @Test
    fun `gate draws a divisor of the display rate`() {
        assertEquals(60, drawnPerSecond(120f, 60f))
        assertEquals(45, drawnPerSecond(90f, 60f))
        assertEquals(60, drawnPerSecond(60f, 60f))
        assertEquals(30, drawnPerSecond(60f, 30f))
        assertEquals(30, drawnPerSecond(120f, 30f))
        assertEquals(30, drawnPerSecond(30f, 60f))
        assertEquals(90, drawnPerSecond(90f, 90f))
        // Bez obmedzenia sa kreslí každý vsync.
        assertEquals(120, drawnPerSecond(120f, FramePacing.UNLIMITED_FPS))
    }

    @Test
    fun `gate sleeps only after a drawn frame at low rates`() {
        val slow = FrameGate(30f)
        assertTrue(slow.shouldDraw(0L))
        assertEquals(21L, slow.sleepMs())
        // Vynechaný vsync: čakať na ďalší hneď, nie spať.
        assertTrue(!slow.shouldDraw(8_000_000L))
        assertEquals(0L, slow.sleepMs())
        val fast = FrameGate(60f)
        assertTrue(fast.shouldDraw(0L))
        assertEquals(0L, fast.sleepMs())
    }

    @Test
    fun `gate restarts when the clock jumps back`() {
        val gate = FrameGate(30f)
        assertTrue(gate.shouldDraw(5_000_000_000L))
        assertTrue(gate.shouldDraw(1_000_000_000L))
    }
}
