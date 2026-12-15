package sk.bucala.flipweather.ui.homewidget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeAnimationTest {

    private val budget = (1080L * 2400 * 4 * 1.5 * 0.7).toLong() / 4

    @Test
    fun `full loop fits the bitmap budget of a typical phone`() {
        val frames = HomeAnimation.framesFor(64f * 2.75f, budget)
        assertEquals(HomeAnimation.FRAMES, frames)
        assertEquals(333, HomeAnimation.frameMs(frames))
        // Väčšia ikona sa renderuje v obmedzenom rozlíšení.
        assertTrue(HomeAnimation.frameScale(300f) * 300f <= HomeAnimation.MAX_FRAME_PX + 0.01f)
    }

    @Test
    fun `tiny budget falls back to a static icon`() {
        assertEquals(0, HomeAnimation.framesFor(128f, budgetBytes = 100_000))
        val few = HomeAnimation.framesFor(128f, budgetBytes = (128L * 128 * 4 * 10 / HomeAnimation.BUDGET_SHARE).toLong() + 1)
        assertEquals(10, few)
        assertEquals((HomeAnimation.LOOP_S * 1000 / 10).toInt(), HomeAnimation.frameMs(few))
    }
}
