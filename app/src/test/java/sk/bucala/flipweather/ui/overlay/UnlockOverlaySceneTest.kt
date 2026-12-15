package sk.bucala.flipweather.ui.overlay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import sk.bucala.flipweather.data.model.WeatherCondition

class UnlockOverlaySceneTest {

    @Test
    fun `every condition has a scene, day and night`() {
        assertEquals(OverlayScene.SUN, OverlayScene.of(WeatherCondition.CLEAR, isDay = true))
        assertEquals(OverlayScene.MOON, OverlayScene.of(WeatherCondition.CLEAR, isDay = false))
        assertEquals(OverlayScene.CLOUDS, OverlayScene.of(WeatherCondition.PARTLY_CLOUDY, isDay = false))
        assertEquals(OverlayScene.FOG, OverlayScene.of(WeatherCondition.FOG, isDay = true))
        assertEquals(OverlayScene.RAIN, OverlayScene.of(WeatherCondition.RAIN, isDay = false))
        assertEquals(OverlayScene.STORM, OverlayScene.of(WeatherCondition.THUNDERSTORM, isDay = true))
        assertEquals(OverlayScene.SNOW, OverlayScene.of(WeatherCondition.SNOW, isDay = true))
        // Každá scéna je dosiahnuteľná z nejakého počasia.
        val reachable = WeatherCondition.entries.flatMap { c -> listOf(true, false).map { OverlayScene.of(c, it) } }.toSet()
        assertEquals(OverlayScene.entries.toSet(), reachable)
    }

    @Test
    fun `animation lasts 2,5 to 4 seconds and fades in and out`() {
        val d = UnlockOverlayTiming.DURATION_S
        assertTrue(d in 2.5f..4f)
        assertEquals(0f, UnlockOverlayTiming.envelope(0f), 0f)
        assertEquals(0f, UnlockOverlayTiming.envelope(d), 0f)
        assertEquals(1f, UnlockOverlayTiming.envelope(d / 2f), 1e-4f)
        // Fade-out je plynulý a monotónny.
        var previous = 1f
        var t = d - UnlockOverlayTiming.FADE_OUT_S
        while (t < d) {
            val e = UnlockOverlayTiming.envelope(t)
            assertTrue(e <= previous + 1e-6f)
            previous = e
            t += 0.02f
        }
    }

    @Test
    fun `storm has one or two lightning strikes inside the animation`() {
        assertTrue(stormStrikeTimes.size in 1..2)
        assertTrue(stormStrikeTimes.all { it > 0f && it < UnlockOverlayTiming.DURATION_S - UnlockOverlayTiming.FADE_OUT_S })
    }

    @Test
    fun `first tap fades the animation out within 0,4 s`() {
        assertEquals(0.4f, UnlockOverlayTiming.TAP_FADE_S, 0f)
        assertEquals(1f, UnlockOverlayTiming.tapFade(0f), 0f)
        assertEquals(0f, UnlockOverlayTiming.tapFade(UnlockOverlayTiming.TAP_FADE_S), 0f)
        var previous = 1f
        var t = 0f
        while (t <= UnlockOverlayTiming.TAP_FADE_S) {
            val f = UnlockOverlayTiming.tapFade(t)
            assertTrue(f <= previous + 1e-6f)
            previous = f
            t += 0.02f
        }
    }
}
