package sk.bucala.flipweather.data.remote

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import sk.bucala.flipweather.data.BRATISLAVA
import sk.bucala.flipweather.data.model.WeatherCondition
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class OpenMeteoClientTest {

    private val body = """
        {
          "latitude": 48.14, "longitude": 17.1, "timezone": "Europe/Bratislava",
          "current": {"time": "2026-12-14T09:30", "temperature_2m": 8.6, "apparent_temperature": 5.9,
                      "relative_humidity_2m": 81, "weather_code": 3, "wind_speed_10m": 13.7, "is_day": 1,
                      "pressure_msl": 1018.2, "wind_direction_10m": 225, "wind_gusts_10m": 30.1},
          "hourly": {
            "time": ["2026-12-14T08:00", "2026-12-14T09:00", "2026-12-14T10:00"],
            "temperature_2m": [8.0, 8.5, null],
            "weather_code": [3, 61, 61],
            "precipitation_probability": [10, 60, 70],
            "is_day": [1, 1, 1]
          },
          "daily": {
            "time": ["2026-12-14", "2026-12-15", "2026-12-16", "2026-12-17"],
            "weather_code": [3, 61, 2, 73],
            "temperature_2m_max": [9.4, 8.1, 7.0, 1.2],
            "temperature_2m_min": [3.0, 4.2, 1.9, -3.1],
            "sunrise": ["2026-12-14T07:31", "2026-12-15T07:32", "2026-12-16T07:33", "2026-12-17T07:33"],
            "sunset": ["2026-12-14T15:57", "2026-12-15T15:57", "2026-12-16T15:58", "2026-12-17T15:58"],
            "uv_index_max": [0.9, 1.1, null, 0.5],
            "precipitation_probability_max": [20, 80, 10, 60],
            "precipitation_sum": [0.0, 6.4, 0.0, 2.1]
          }
        }
    """.trimIndent()

    @Test
    fun `maps current weather and next three days`() = runTest {
        var requested = ""
        val client = OpenMeteoClient(http = { url -> requested = url; body }, now = { 42L })
        val s = client.fetch(BRATISLAVA)

        assertTrue(requested.startsWith("https://api.open-meteo.com/v1/forecast?latitude=48.1486&longitude=17.1077"))
        assertTrue(requested.contains("forecast_days=7"))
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
    fun `maps detail data for the weather popup`() = runTest {
        val d = OpenMeteoClient(http = { body }).fetch(BRATISLAVA).details!!
        assertEquals(1018.2, d.pressureHpa!!, 1e-9)
        assertEquals(225, d.windDirectionDeg)
        // Hodiny pred aktuálnou (09:30 → od 09:00) a bez teploty sa vynechajú.
        assertEquals(listOf(LocalDateTime.of(2026, 12, 14, 9, 0)), d.hourly.map { it.time })
        assertEquals(60, d.hourly.single().precipitationProbability)
        assertEquals(WeatherCondition.RAIN, d.hourly.single().condition)
        // Detailné dni začínajú dneškom.
        assertEquals(LocalDate.of(2026, 12, 14), d.days.first().date)
        assertEquals(4, d.days.size)
        assertEquals(LocalTime.of(7, 31), d.days.first().sunrise)
        assertEquals(LocalTime.of(15, 57), d.days.first().sunset)
        assertEquals(80, d.days[1].precipitationProbability)
        assertNull(d.days[2].uvIndexMax)
    }

    @Test
    fun `older responses without detail fields still parse`() = runTest {
        val minimal = body.replace(Regex(",\\s*\"hourly\": \\{[^}]*\\}"), "")
        val s = OpenMeteoClient(http = { minimal }).fetch(BRATISLAVA)
        assertTrue(s.details!!.hourly.isEmpty())
        assertEquals(3, s.forecast.size)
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
