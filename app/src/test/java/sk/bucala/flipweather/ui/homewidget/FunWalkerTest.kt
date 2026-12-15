package sk.bucala.flipweather.ui.homewidget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FunWalkerTest {

    @Test
    fun `enters from the edge, performs in place, then walks off shrinking and fading`() {
        val start = FunWalker.pose(0f)
        assertTrue(start.x < 0f) // prichádza spoza okraja
        assertEquals(1f, start.alpha, 1e-6f)

        val show = (30..65).map { FunWalker.pose(it / 100f) }
        assertTrue(show.all { it.x == 0.4f && it.walk.isNaN() })
        assertTrue(show.maxOf { it.snap } > 0.95f)
        assertTrue(show.maxOf { it.spark } > 0.95f)
        assertTrue(show.maxOf { it.hat } > 0.95f)
        assertTrue(show.maxOf { it.lift } > 0.2f)

        val end = FunWalker.pose(1f)
        assertTrue(end.scale < 0.35f)
        assertEquals(0f, end.alpha, 1e-6f)
        assertTrue(end.x > 0.85f)
    }

    @Test
    fun `gestures do not overlap the walk`() {
        for (i in 0..100) {
            val p = FunWalker.pose(i / 100f)
            if (!p.walk.isNaN()) {
                assertEquals(0f, p.snap, 1e-6f)
                assertEquals(0f, p.hat, 1e-6f)
            }
        }
    }

    @Test
    fun `band uses the free space below the content, with a minimum`() {
        // Widget 400 px, obsah 200 px → dole 100 px voľného miesta.
        val roomy = FunWalker.band(400f, 200f, minPx = 60f)
        assertEquals(400f, roomy.bottom, 1e-3f)
        assertEquals(92f, roomy.height, 1e-3f)
        // Plný widget → aspoň minimum.
        assertEquals(60f, FunWalker.band(400f, 400f, minPx = 60f).height, 1e-3f)
        // Nikdy viac ako maxFraction výšky.
        assertEquals(180f, FunWalker.band(400f, 0f, minPx = 60f).height, 1e-3f)
    }

    @Test
    fun `timing`() {
        assertEquals((FunWalker.DURATION_S * 1000 / FunWalker.FRAMES).toInt(), FunWalker.frameMs())
        assertTrue(FunWalker.totalMs() > FunWalker.DURATION_S * 1000 + 2000)
    }
}
