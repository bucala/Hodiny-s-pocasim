package sk.bucala.flipweather.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import sk.bucala.flipweather.data.BRATISLAVA
import sk.bucala.flipweather.data.model.WeatherCondition
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset

class OpenWeatherMapTest {

    private val offset = ZoneOffset.ofHours(1)
    private fun at(day: Int, hour: Int) = LocalDateTime.of(2026, 12, day, hour, 0).toEpochSecond(offset)

    @Test
    fun `aggregates 3-hour forecast into local days`() {
        val now = LocalDateTime.of(2026, 12, 14, 9, 0).toInstant(offset).toEpochMilli()
        val items = buildList {
            add(OwmForecastItem(at(14, 21), OwmMain(5.0), listOf(OwmWeather(500)))) // dnes – vynechať
            for (day in 15..18) for (hour in listOf(0, 3, 6, 9, 12, 15, 18, 21)) {
                val id = when {
                    day == 15 && hour == 12 -> 501 // dážď na poludnie
                    day == 16 && hour == 12 -> 801
                    day == 17 && hour == 12 -> 600
                    else -> 804
                }
                add(OwmForecastItem(at(day, hour), OwmMain(temp = day + hour / 10.0), listOf(OwmWeather(id))))
            }
        }
        val snap = mapOpenWeatherMap(
            current = OwmCurrent(listOf(OwmWeather(803, "04n")), OwmMain(7.0, feelsLike = 4.0, humidity = 70), OwmWind(5.0), 3600),
            forecast = OwmForecast(items, OwmCity(3600)),
            location = BRATISLAVA,
            fetchedAtMs = now,
        )

        assertEquals(listOf(15, 16, 17).map { LocalDate.of(2026, 12, it) }, snap.forecast.map { it.date })
        assertEquals(
            listOf(WeatherCondition.RAIN, WeatherCondition.PARTLY_CLOUDY, WeatherCondition.SNOW),
            snap.forecast.map { it.condition },
        )
        assertEquals(15.0, snap.forecast[0].minC, 1e-9)
        assertEquals(17.1, snap.forecast[0].maxC, 1e-9)
        assertEquals(18.0, snap.current.windSpeedKmh, 1e-9) // 5 m/s
        assertEquals(WeatherCondition.CLOUDY, snap.current.condition)
        assertFalse(snap.current.isDay)
        val details = snap.details!!
        // Detailné dni začínajú dneškom (14.), widget dostane len 3 nasledujúce.
        assertEquals(LocalDate.of(2026, 12, 14), details.days.first().date)
        assertEquals(5, details.days.size)
        assertEquals(LocalDateTime.of(2026, 12, 14, 21, 0), details.hourly.first().time)
    }

    @Test
    fun `owm condition ids`() {
        assertEquals(WeatherCondition.THUNDERSTORM, OpenWeatherMapClient.conditionFromOwmId(211))
        assertEquals(WeatherCondition.DRIZZLE, OpenWeatherMapClient.conditionFromOwmId(301))
        assertEquals(WeatherCondition.SNOW, OpenWeatherMapClient.conditionFromOwmId(611))
        assertEquals(WeatherCondition.FOG, OpenWeatherMapClient.conditionFromOwmId(741))
        assertEquals(WeatherCondition.CLEAR, OpenWeatherMapClient.conditionFromOwmId(800))
        assertEquals(WeatherCondition.CLOUDY, OpenWeatherMapClient.conditionFromOwmId(804))
    }
}
