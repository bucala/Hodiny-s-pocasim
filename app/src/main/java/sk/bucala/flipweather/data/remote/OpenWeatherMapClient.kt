package sk.bucala.flipweather.data.remote

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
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
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.Locale
import kotlin.math.abs

/**
 * Voliteľný fallback: OpenWeatherMap (bezplatné API 2.5).
 * Používa sa len ak je nastavený kľúč (`owm.apiKey` v local.properties).
 * Predpoveď 2.5 je po 3 hodinách → agregujeme na dni v časovej zóne miesta.
 */
class OpenWeatherMapClient(
    private val apiKey: String,
    private val http: HttpFetcher = UrlConnectionFetcher,
    private val now: () -> Long = System::currentTimeMillis,
) : WeatherSource {

    override val id: String = ID

    override suspend fun fetch(location: GeoLocation): WeatherSnapshot = coroutineScope {
        val current = async { http.get(url("weather", location)) }
        val forecast = async { http.get(url("forecast", location)) }
        mapOpenWeatherMap(
            current = LenientJson.decodeFromString(current.await()),
            forecast = LenientJson.decodeFromString(forecast.await()),
            location = location,
            fetchedAtMs = now(),
        )
    }

    private fun url(endpoint: String, location: GeoLocation) =
        "https://api.openweathermap.org/data/2.5/$endpoint" +
            "?lat=${"%.4f".format(Locale.US, location.latitude)}" +
            "&lon=${"%.4f".format(Locale.US, location.longitude)}" +
            "&units=metric&appid=$apiKey"

    companion object {
        const val ID = "openweathermap"

        /** https://openweathermap.org/weather-conditions */
        fun conditionFromOwmId(id: Int): WeatherCondition = when (id) {
            in 200..299 -> WeatherCondition.THUNDERSTORM
            in 300..399 -> WeatherCondition.DRIZZLE
            511 -> WeatherCondition.RAIN
            in 500..599 -> WeatherCondition.RAIN
            in 600..699 -> WeatherCondition.SNOW
            in 700..799 -> WeatherCondition.FOG
            800 -> WeatherCondition.CLEAR
            801, 802 -> WeatherCondition.PARTLY_CLOUDY
            else -> WeatherCondition.CLOUDY
        }
    }
}

@Serializable
internal data class OwmCurrent(
    val weather: List<OwmWeather>,
    val main: OwmMain,
    val wind: OwmWind = OwmWind(),
    val timezone: Int = 0,
    val sys: OwmSys = OwmSys(),
)

@Serializable
internal data class OwmSys(val sunrise: Long = 0, val sunset: Long = 0)

@Serializable
internal data class OwmForecast(
    val list: List<OwmForecastItem>,
    val city: OwmCity = OwmCity(),
)

@Serializable
internal data class OwmForecastItem(
    val dt: Long,
    val main: OwmMain,
    val weather: List<OwmWeather>,
    /** Pravdepodobnosť zrážok 0..1. */
    val pop: Double? = null,
)

@Serializable
internal data class OwmWeather(val id: Int, val icon: String = "01d")

@Serializable
internal data class OwmMain(
    val temp: Double,
    @SerialName("feels_like") val feelsLike: Double = temp,
    @SerialName("temp_min") val tempMin: Double = temp,
    @SerialName("temp_max") val tempMax: Double = temp,
    val humidity: Int = 0,
    val pressure: Double? = null,
)

@Serializable
internal data class OwmWind(val speed: Double = 0.0, val deg: Double? = null, val gust: Double? = null)

@Serializable
internal data class OwmCity(val timezone: Int = 0)

internal fun mapOpenWeatherMap(
    current: OwmCurrent,
    forecast: OwmForecast,
    location: GeoLocation,
    fetchedAtMs: Long,
): WeatherSnapshot {
    val weather = current.weather.firstOrNull()
    val offset = ZoneOffset.ofTotalSeconds(forecast.city.timezone.takeIf { it != 0 } ?: current.timezone)
    val today = Instant.ofEpochMilli(fetchedAtMs).atOffset(offset).toLocalDate()

    val timed = forecast.list.map { LocalDateTime.ofEpochSecond(it.dt, 0, offset) to it }
    val allDays = timed
        .groupBy { it.first.toLocalDate() }
        .filterKeys { !it.isBefore(today) }
        .toSortedMap()

    val dayDetails = allDays.entries.take(7).map { (date, items) ->
        // Stav dňa = 3-hodinový záznam najbližšie k poludniu.
        val midday = items.minBy { abs(it.first.hour - 12) }.second
        val pops = items.mapNotNull { it.second.pop }
        DayDetail(
            date = date,
            condition = OpenWeatherMapClient.conditionFromOwmId(midday.weather.firstOrNull()?.id ?: 804),
            minC = items.minOf { it.second.main.tempMin },
            maxC = items.maxOf { it.second.main.tempMax },
            precipitationProbability = pops.maxOrNull()?.let { (it * 100).toInt() },
        )
    }
    val days = dayDetails.filter { it.date.isAfter(today) }.take(3)
        .map { DailyForecast(it.date, it.condition, it.minC, it.maxC) }

    fun localTime(epochS: Long) = epochS.takeIf { it > 0 }?.let { LocalDateTime.ofEpochSecond(it, 0, offset).toLocalTime() }
    val todayDetails = dayDetails.firstOrNull { it.date == today }
        ?.copy(sunrise = localTime(current.sys.sunrise), sunset = localTime(current.sys.sunset))
    val nowLocal = Instant.ofEpochMilli(fetchedAtMs).atOffset(offset).toLocalDateTime()
    val hourly = timed.filter { it.first.isAfter(nowLocal.minusHours(3)) }.take(16).map { (time, item) ->
        val icon = item.weather.firstOrNull()
        HourlyForecast(
            time = time,
            condition = OpenWeatherMapClient.conditionFromOwmId(icon?.id ?: 804),
            temperatureC = item.main.temp,
            precipitationProbability = item.pop?.let { (it * 100).toInt() },
            isDay = icon?.icon?.endsWith("d") ?: true,
        )
    }

    return WeatherSnapshot(
        location = location,
        current = CurrentWeather(
            temperatureC = current.main.temp,
            apparentTemperatureC = current.main.feelsLike,
            humidityPercent = current.main.humidity,
            windSpeedKmh = current.wind.speed * 3.6,
            condition = OpenWeatherMapClient.conditionFromOwmId(weather?.id ?: 804),
            isDay = weather?.icon?.endsWith("d") ?: true,
        ),
        forecast = days,
        fetchedAtEpochMs = fetchedAtMs,
        source = OpenWeatherMapClient.ID,
        details = WeatherDetails(
            pressureHpa = current.main.pressure,
            windDirectionDeg = current.wind.deg?.toInt(),
            windGustsKmh = current.wind.gust?.let { it * 3.6 },
            hourly = hourly,
            days = dayDetails.map { if (it.date == today && todayDetails != null) todayDetails else it },
        ),
    )
}
