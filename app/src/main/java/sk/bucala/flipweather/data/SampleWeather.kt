package sk.bucala.flipweather.data

import sk.bucala.flipweather.data.model.CurrentWeather
import sk.bucala.flipweather.data.model.DailyForecast
import sk.bucala.flipweather.data.model.GeoLocation
import sk.bucala.flipweather.data.model.WeatherCondition
import sk.bucala.flipweather.data.model.WeatherSnapshot
import java.time.LocalDate

/** Ukážkové dáta pre náhľady a demo obrazovku (bez siete). */
object SampleWeather {
    fun bratislava(
        condition: WeatherCondition = WeatherCondition.CLOUDY,
        isDay: Boolean = true,
        today: LocalDate = LocalDate.now(),
    ) = WeatherSnapshot(
        location = BRATISLAVA,
        current = CurrentWeather(
            temperatureC = 9.0,
            apparentTemperatureC = 6.0,
            humidityPercent = 78,
            windSpeedKmh = 14.0,
            condition = condition,
            isDay = isDay,
        ),
        forecast = listOf(
            DailyForecast(today.plusDays(1), WeatherCondition.RAIN, 4.0, 8.0),
            DailyForecast(today.plusDays(2), WeatherCondition.PARTLY_CLOUDY, 2.0, 7.0),
            DailyForecast(today.plusDays(3), WeatherCondition.SNOW, -3.0, 1.0),
        ),
        fetchedAtEpochMs = 0L,
        source = "sample",
    )

    val BRATISLAVA = GeoLocation("Bratislava", 48.1486, 17.1077, "Slovensko", "Bratislavský kraj")
}
