package sk.bucala.flipweather.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import sk.bucala.flipweather.data.model.CurrentWeather
import sk.bucala.flipweather.data.model.DailyForecast
import sk.bucala.flipweather.data.model.GeoLocation
import sk.bucala.flipweather.data.model.WeatherCondition
import sk.bucala.flipweather.data.model.WeatherSnapshot
import java.time.LocalDate
import java.util.Locale

/** Primárny zdroj: Open-Meteo (bez API kľúča). */
class OpenMeteoClient(
    private val http: HttpFetcher = UrlConnectionFetcher,
    private val now: () -> Long = System::currentTimeMillis,
) : WeatherSource {

    override val id: String = ID

    override suspend fun fetch(location: GeoLocation): WeatherSnapshot {
        val body = http.get(buildUrl(location.latitude, location.longitude))
        return LenientJson.decodeFromString<OpenMeteoResponse>(body).toSnapshot(location, now())
    }

    internal fun buildUrl(latitude: Double, longitude: Double): String =
        "https://api.open-meteo.com/v1/forecast" +
            "?latitude=${"%.4f".format(Locale.US, latitude)}" +
            "&longitude=${"%.4f".format(Locale.US, longitude)}" +
            "&current=temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,wind_speed_10m,is_day" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min" +
            "&timezone=auto&forecast_days=4"

    companion object {
        const val ID = "open-meteo"
    }
}

@Serializable
internal data class OpenMeteoResponse(
    val current: CurrentDto,
    val daily: DailyDto,
)

@Serializable
internal data class CurrentDto(
    @SerialName("temperature_2m") val temperature: Double,
    @SerialName("apparent_temperature") val apparentTemperature: Double,
    @SerialName("relative_humidity_2m") val humidity: Int,
    @SerialName("weather_code") val weatherCode: Int,
    @SerialName("wind_speed_10m") val windSpeed: Double,
    @SerialName("is_day") val isDay: Int,
)

@Serializable
internal data class DailyDto(
    val time: List<String>,
    @SerialName("weather_code") val weatherCode: List<Int>,
    @SerialName("temperature_2m_max") val max: List<Double>,
    @SerialName("temperature_2m_min") val min: List<Double>,
)

internal fun OpenMeteoResponse.toSnapshot(location: GeoLocation, fetchedAtMs: Long): WeatherSnapshot =
    WeatherSnapshot(
        location = location,
        current = CurrentWeather(
            temperatureC = current.temperature,
            apparentTemperatureC = current.apparentTemperature,
            humidityPercent = current.humidity,
            windSpeedKmh = current.windSpeed,
            condition = WeatherCondition.fromWmoCode(current.weatherCode),
            isDay = current.isDay == 1,
        ),
        // Index 0 je dnešok (v časovej zóne miesta – timezone=auto) – dock zobrazuje nasledujúce 3 dni.
        forecast = daily.time.indices.drop(1).take(3).map { i ->
            DailyForecast(
                date = LocalDate.parse(daily.time[i]),
                condition = WeatherCondition.fromWmoCode(daily.weatherCode[i]),
                minC = daily.min[i],
                maxC = daily.max[i],
            )
        },
        fetchedAtEpochMs = fetchedAtMs,
        source = OpenMeteoClient.ID,
    )
