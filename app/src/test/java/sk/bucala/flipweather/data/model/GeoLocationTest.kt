package sk.bucala.flipweather.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import sk.bucala.flipweather.data.BRATISLAVA
import sk.bucala.flipweather.data.KOSICE

class GeoLocationTest {

    @Test
    fun `haversine distance Bratislava to Kosice`() {
        assertEquals(312.0, BRATISLAVA.distanceKmTo(KOSICE), 5.0)
        assertEquals(0.0, BRATISLAVA.distanceKmTo(BRATISLAVA), 1e-9)
    }

    @Test
    fun `recent list deduplicates and is capped`() {
        var s = LocationSettings()
        repeat(10) { i -> s = s.withRecent(GeoLocation("City $i", 40.0 + i, 10.0)) }
        s = s.withRecent(GeoLocation("City 3 again", 43.0, 10.0))

        assertEquals(8, s.recent.size)
        assertEquals("City 3 again", s.recent.first().name)
        assertTrue(s.recent.drop(1).none { it.latitude == 43.0 })
    }

    @Test
    fun `wmo codes map to conditions`() {
        assertEquals(WeatherCondition.CLEAR, WeatherCondition.fromWmoCode(0))
        assertEquals(WeatherCondition.PARTLY_CLOUDY, WeatherCondition.fromWmoCode(2))
        assertEquals(WeatherCondition.CLOUDY, WeatherCondition.fromWmoCode(3))
        assertEquals(WeatherCondition.FOG, WeatherCondition.fromWmoCode(48))
        assertEquals(WeatherCondition.DRIZZLE, WeatherCondition.fromWmoCode(55))
        assertEquals(WeatherCondition.RAIN, WeatherCondition.fromWmoCode(81))
        assertEquals(WeatherCondition.SNOW, WeatherCondition.fromWmoCode(86))
        assertEquals(WeatherCondition.THUNDERSTORM, WeatherCondition.fromWmoCode(99))
        assertEquals(WeatherCondition.CLOUDY, WeatherCondition.fromWmoCode(1234))
    }
}
