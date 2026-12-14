package sk.bucala.flipweather.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import sk.bucala.flipweather.data.model.CurrentWeather
import sk.bucala.flipweather.data.model.DailyForecast
import sk.bucala.flipweather.data.model.WeatherCondition
import sk.bucala.flipweather.data.model.WeatherSnapshot
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.util.Locale

/**
 * Minimalistický klient pre Open-Meteo (bez API kľúča).
 * Zámerne bez Retrofitu/Ktoru – jedna požiadavka každých 15–30 min nepotrebuje ťažkú knižnicu.
 */
class OpenMeteoClient(
    private val json: Json = Json { ignoreUnknownKeys = true },
) {

    suspend fun fetch(latitude: Double, longitude: Double, locationName: String): WeatherSnapshot =
        withContext(Dispatchers.IO) {
            val url = URL(buildUrl(latitude, longitude))
            val connection = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 10_000
                requestMethod = "GET"
            }
            try {
                val code = connection.responseCode
                if (code !in 200..299) error("Open-Meteo HTTP $code")
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                json.decodeFromString<OpenMeteoResponse>(body).toSnapshot(locationName)
            } finally {
                connection.disconnect()
            }
        }

    internal fun buildUrl(latitude: Double, longitude: Double): String =
        "https://api.open-meteo.com/v1/forecast" +
            "?latitude=${"%.4f".format(Locale.US, latitude)}" +
            "&longitude=${"%.4f".format(Locale.US, longitude)}" +
            "&current=temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,wind_speed_10m,is_day" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min" +
            "&timezone=auto&forecast_days=4"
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

internal fun OpenMeteoResponse.toSnapshot(locationName: String): WeatherSnapshot =
    WeatherSnapshot(
        locationName = locationName,
        current = CurrentWeather(
            temperatureC = current.temperature,
            apparentTemperatureC = current.apparentTemperature,
            humidityPercent = current.humidity,
            windSpeedKmh = current.windSpeed,
            condition = WeatherCondition.fromWmoCode(current.weatherCode),
            isDay = current.isDay == 1,
        ),
        // Index 0 je dnešok – dock zobrazuje nasledujúce 3 dni.
        forecast = daily.time.indices.drop(1).take(3).map { i ->
            DailyForecast(
                date = LocalDate.parse(daily.time[i]),
                condition = WeatherCondition.fromWmoCode(daily.weatherCode[i]),
                minC = daily.min[i],
                maxC = daily.max[i],
            )
        },
        fetchedAtEpochMs = System.currentTimeMillis(),
    )
