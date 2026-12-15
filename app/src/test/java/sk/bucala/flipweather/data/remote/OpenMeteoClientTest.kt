package sk.bucala.flipweather.data.remote

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import sk.bucala.flipweather.data.BRATISLAVA
import sk.bucala.flipweather.data.model.WeatherCondition
import java.time.LocalDate

class OpenMeteoClientTest {

    private val body = """
        {
          "latitude": 48.14, "longitude": 17.1, "timezone": "Europe/Bratislava",
          "current": {"time": "2026-12-14T09:30", "temperature_2m": 8.6, "apparent_temperature": 5.9,
                      "relative_humidity_2m": 81, "weather_code": 3, "wind_speed_10m": 13.7, "is_day": 1},
          "daily": {
            "time": ["2026-12-14", "2026-12-15", "2026-12-16", "2026-12-17"],
            "weather_code": [3, 61, 2, 73],
            "temperature_2m_max": [9.4, 8.1, 7.0, 1.2],
            "temperature_2m_min": [3.0, 4.2, 1.9, -3.1]
          }
        }
    """.trimIndent()

    @Test
    fun `maps current weather and next three days`() = runTest {
        var requested = ""
        val client = OpenMeteoClient(http = { url -> requested = url; body }, now = { 42L })
        val s = client.fetch(BRATISLAVA)

        assertTrue(requested.startsWith("https://api.open-meteo.com/v1/forecast?latitude=48.1486&longitude=17.1077"))
        assertTrue(requested.contains("forecast_days=4"))
        assertEquals(8.6, s.current.temperatureC, 1e-9)
        assertEquals(81, s.current.humidityPercent)
        assertEquals(WeatherCondition.CLOUDY, s.current.condition)
        assertTrue(s.current.isDay)
        assertEquals(listOf(LocalDate.of(2026, 12, 15), LocalDate.of(2026, 12, 16), LocalDate.of(2026, 12, 17)), s.forecast.map { it.date })
        assertEquals(listOf(WeatherCondition.RAIN, WeatherCondition.PARTLY_CLOUDY, WeatherCondition.SNOW), s.forecast.map { it.condition })
        assertEquals(-3.1, s.forecast.last().minC, 1e-9)
        assertEquals(BRATISLAVA, s.location)
        assertEquals(42L, s.fetchedAtEpochMs)
        assertEquals(OpenMeteoClient.ID, s.source)
    }

    @Test
    fun `url uses dot decimal separator regardless of locale`() {
        val default = java.util.Locale.getDefault()
        try {
            java.util.Locale.setDefault(java.util.Locale.forLanguageTag("sk"))
            val url = OpenMeteoClient(http = { "" }).buildUrl(48.1486, 17.1077)
            assertFalse(url.contains("48,1486"))
        } finally {
            java.util.Locale.setDefault(default)
        }
    }
}
