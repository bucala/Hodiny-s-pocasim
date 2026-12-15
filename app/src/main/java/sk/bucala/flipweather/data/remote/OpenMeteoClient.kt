package sk.bucala.flipweather.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import sk.bucala.flipweather.data.model.CurrentWeather
import sk.bucala.flipweather.data.model.DailyForecast
import sk.bucala.flipweather.data.model.DayDetail
import sk.bucala.flipweather.data.model.GeoLocation
import sk.bucala.flipweather.data.model.HourlyForecast
import sk.bucala.flipweather.data.model.WeatherCondition
import sk.bucala.flipweather.data.model.WeatherDetails
import sk.bucala.flipweather.data.model.WeatherSnapshot
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit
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
            "&current=temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,wind_speed_10m,is_day," +
            "pressure_msl,wind_direction_10m,wind_gusts_10m" +
            "&hourly=temperature_2m,weather_code,precipitation_probability,is_day" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min," +
            "sunrise,sunset,uv_index_max,precipitation_probability_max,precipitation_sum" +
            "&timezone=auto&forecast_days=7"

    companion object {
        const val ID = "open-meteo"
    }
}

@Serializable
internal data class OpenMeteoResponse(
    val current: CurrentDto,
    val daily: DailyDto,
    val hourly: HourlyDto? = null,
)

@Serializable
internal data class CurrentDto(
    @SerialName("temperature_2m") val temperature: Double,
    @SerialName("apparent_temperature") val apparentTemperature: Double,
    @SerialName("relative_humidity_2m") val humidity: Int,
    @SerialName("weather_code") val weatherCode: Int,
    @SerialName("wind_speed_10m") val windSpeed: Double,
    @SerialName("is_day") val isDay: Int,
    val time: String? = null,
    @SerialName("pressure_msl") val pressure: Double? = null,
    @SerialName("wind_direction_10m") val windDirection: Double? = null,
    @SerialName("wind_gusts_10m") val windGusts: Double? = null,
)

@Serializable
internal data class HourlyDto(
    val time: List<String> = emptyList(),
    @SerialName("temperature_2m") val temperature: List<Double?> = emptyList(),
    @SerialName("weather_code") val weatherCode: List<Int?> = emptyList(),
    @SerialName("precipitation_probability") val precipitationProbability: List<Int?> = emptyList(),
    @SerialName("is_day") val isDay: List<Int?> = emptyList(),
)

@Serializable
internal data class DailyDto(
    val time: List<String>,
    @SerialName("weather_code") val weatherCode: List<Int>,
    @SerialName("temperature_2m_max") val max: List<Double>,
    @SerialName("temperature_2m_min") val min: List<Double>,
    val sunrise: List<String?> = emptyList(),
    val sunset: List<String?> = emptyList(),
    @SerialName("uv_index_max") val uvIndexMax: List<Double?> = emptyList(),
    @SerialName("precipitation_probability_max") val precipitationProbabilityMax: List<Int?> = emptyList(),
    @SerialName("precipitation_sum") val precipitationSum: List<Double?> = emptyList(),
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
        details = WeatherDetails(
            pressureHpa = current.pressure,
            windDirectionDeg = current.windDirection?.toInt(),
            windGustsKmh = current.windGusts,
            hourly = hourlyFrom(current.time),
            days = daily.time.indices.take(7).map { i ->
                DayDetail(
                    date = LocalDate.parse(daily.time[i]),
                    condition = WeatherCondition.fromWmoCode(daily.weatherCode[i]),
                    minC = daily.min[i],
                    maxC = daily.max[i],
                    precipitationProbability = daily.precipitationProbabilityMax.getOrNull(i),
                    precipitationMm = daily.precipitationSum.getOrNull(i),
                    sunrise = daily.sunrise.getOrNull(i)?.let(::timeOf),
                    sunset = daily.sunset.getOrNull(i)?.let(::timeOf),
                    uvIndexMax = daily.uvIndexMax.getOrNull(i),
                )
            },
        ),
    )

/** 48 hodín od aktuálnej hodiny (dnes + zajtra) (časy sú v miestnom čase miesta). */
private fun OpenMeteoResponse.hourlyFrom(currentTime: String?): List<HourlyForecast> {
    val h = hourly ?: return emptyList()
    val start = currentTime?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }
        ?.truncatedTo(ChronoUnit.HOURS)
    return h.time.indices.mapNotNull { i ->
        val time = runCatching { LocalDateTime.parse(h.time[i]) }.getOrNull() ?: return@mapNotNull null
        val temp = h.temperature.getOrNull(i) ?: return@mapNotNull null
        if (start != null && time.isBefore(start)) return@mapNotNull null
        HourlyForecast(
            time = time,
            condition = WeatherCondition.fromWmoCode(h.weatherCode.getOrNull(i) ?: 3),
            temperatureC = temp,
            precipitationProbability = h.precipitationProbability.getOrNull(i),
            isDay = (h.isDay.getOrNull(i) ?: 1) == 1,
        )
    }.take(48)
}

private fun timeOf(iso: String): LocalTime? =
    runCatching { LocalDateTime.parse(iso).toLocalTime() }.getOrNull()
