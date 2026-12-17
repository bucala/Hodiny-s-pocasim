package sk.bucala.flipweather.ui.homewidget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import sk.bucala.flipweather.data.model.WeatherCondition
import sk.bucala.flipweather.settings.NightMode
import sk.bucala.flipweather.settings.WidgetSettings
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset

class WidgetAppearanceTest {
    private val sun = WidgetAppearance.SunTimes(LocalTime.of(7, 0), LocalTime.of(16, 0))
    private val zone = ZoneOffset.UTC

    private fun ms(h: Int, m: Int) = LocalDateTime.of(2026, 12, 17, h, m).toInstant(zone).toEpochMilli()

    @Test
    fun `night is between sunset and sunrise`() {
        assertTrue(WidgetAppearance.isNight(LocalTime.of(5, 0), sun))
        assertFalse(WidgetAppearance.isNight(LocalTime.of(12, 0), sun))
        assertTrue(WidgetAppearance.isNight(LocalTime.of(16, 0), sun))
        assertFalse(WidgetAppearance.nightActive(WidgetSettings(), LocalTime.of(23, 0), sun))
        assertTrue(WidgetAppearance.nightActive(WidgetSettings(nightMode = NightMode.RED), LocalTime.of(23, 0), sun))
    }

    @Test
    fun `sky is stable at noon and midnight and changes at dusk`() {
        val noon = WidgetAppearance.skyColors(null, LocalTime.of(11, 30), sun)
        assertEquals(noon, WidgetAppearance.skyColors(null, LocalTime.of(12, 30), sun))
        val midnight = WidgetAppearance.skyColors(null, LocalTime.of(0, 0), sun)
        assertEquals(midnight, WidgetAppearance.skyColors(null, LocalTime.of(22, 0), sun))
        assertNotEquals(noon, midnight)
        val dusk = WidgetAppearance.skyColors(null, LocalTime.of(16, 0), sun)
        assertNotEquals(noon, dusk)
        assertNotEquals(midnight, dusk)
    }

    @Test
    fun `rain greys the sky`() {
        val clear = WidgetAppearance.skyColors(WeatherCondition.CLEAR, LocalTime.NOON, sun)[0]
        val rain = WidgetAppearance.skyColors(WeatherCondition.RAIN, LocalTime.NOON, sun)[0]
        assertTrue(rain.blue < clear.blue)
    }

    @Test
    fun `no schedule without sky or night mode`() {
        assertNull(WidgetAppearance.nextChangeMs(WidgetSettings(), ms(12, 0), zone, sun))
    }

    @Test
    fun `night mode wakes at sunset then sunrise`() {
        val s = WidgetSettings(nightMode = NightMode.DIM)
        assertEquals(ms(16, 0), WidgetAppearance.nextChangeMs(s, ms(12, 0), zone, sun))
        assertEquals(ms(7, 0) + 86_400_000, WidgetAppearance.nextChangeMs(s, ms(17, 0), zone, sun))
    }

    @Test
    fun `sky background steps every 15 minutes in twilight`() {
        val s = WidgetSettings(skyBackground = true)
        // Mimo prechodu: najbližšie je začiatok súmraku (16:00 − 75 min = 14:45).
        assertEquals(ms(14, 45), WidgetAppearance.nextChangeMs(s, ms(12, 0), zone, sun))
        assertEquals(ms(15, 15), WidgetAppearance.nextChangeMs(s, ms(15, 0), zone, sun))
    }

    @Test
    fun `red tint keeps alpha and removes blue`() {
        val tinted = WidgetAppearance.redTint(0x80FFFFFF.toInt())
        assertEquals(0x80, tinted ushr 24 and 0xFF)
        assertEquals(255, tinted shr 16 and 0xFF)
        assertTrue((tinted and 0xFF) < 30)
    }
}
