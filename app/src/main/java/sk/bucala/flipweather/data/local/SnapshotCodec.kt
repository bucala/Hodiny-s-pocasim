package sk.bucala.flipweather.data.local

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import sk.bucala.flipweather.data.model.CurrentWeather
import sk.bucala.flipweather.data.model.DailyForecast
import sk.bucala.flipweather.data.model.DayDetail
import sk.bucala.flipweather.data.model.GeoLocation
import sk.bucala.flipweather.data.model.HourlyForecast
import sk.bucala.flipweather.data.model.LocationSettings
import sk.bucala.flipweather.data.model.WeatherCondition
import sk.bucala.flipweather.data.model.WeatherDetails
import sk.bucala.flipweather.data.model.WeatherSnapshot

/**
 * Serializácia cache do JSON. Doménové modely ostávajú bez anotácií (LocalDate, enumy),
 * tu je stabilný formát s verziou – zmena modelu nerozbije starú cache, len ju zahodí.
 */
object SnapshotCodec {
    private const val VERSION = 1
    private val json = Json { ignoreUnknownKeys = true }

    fun encode(snapshot: WeatherSnapshot): String = json.encodeToString(
        CachedSnapshot.serializer(),
        CachedSnapshot(
            version = VERSION,
            location = snapshot.location,
            current = CachedCurrent(
                snapshot.current.temperatureC,
                snapshot.current.apparentTemperatureC,
                snapshot.current.humidityPercent,
                snapshot.current.windSpeedKmh,
                snapshot.current.condition.name,
                snapshot.current.isDay,
            ),
            forecast = snapshot.forecast.map { CachedDay(it.date.toString(), it.condition.name, it.minC, it.maxC) },
            fetchedAtEpochMs = snapshot.fetchedAtEpochMs,
            source = snapshot.source,
            details = snapshot.details?.let { d ->
                CachedDetails(
                    pressureHpa = d.pressureHpa,
                    windDirectionDeg = d.windDirectionDeg,
                    windGustsKmh = d.windGustsKmh,
                    hourly = d.hourly.map {
                        CachedHour(it.time.toString(), it.condition.name, it.temperatureC, it.precipitationProbability, it.isDay)
                    },
                    days = d.days.map {
                        CachedDayDetail(
                            it.date.toString(), it.condition.name, it.minC, it.maxC, it.precipitationProbability,
                            it.precipitationMm, it.sunrise?.toString(), it.sunset?.toString(), it.uvIndexMax,
                        )
                    },
                )
            },
        ),
    )

    /** Vráti null pre poškodenú alebo nekompatibilnú cache. */
    fun decode(raw: String?): WeatherSnapshot? {
        if (raw.isNullOrBlank()) return null
        return try {
            val c = json.decodeFromString(CachedSnapshot.serializer(), raw)
            if (c.version != VERSION) return null
            WeatherSnapshot(
                location = c.location,
                current = CurrentWeather(
                    c.current.temperatureC,
                    c.current.apparentC,
                    c.current.humidity,
                    c.current.windKmh,
                    WeatherCondition.valueOf(c.current.condition),
                    c.current.isDay,
                ),
                forecast = c.forecast.map {
                    DailyForecast(LocalDate.parse(it.date), WeatherCondition.valueOf(it.condition), it.minC, it.maxC)
                },
                fetchedAtEpochMs = c.fetchedAtEpochMs,
                source = c.source,
                details = c.details?.let { d ->
                    WeatherDetails(
                        pressureHpa = d.pressureHpa,
                        windDirectionDeg = d.windDirectionDeg,
                        windGustsKmh = d.windGustsKmh,
                        hourly = d.hourly.map {
                            HourlyForecast(
                                LocalDateTime.parse(it.time), WeatherCondition.valueOf(it.condition),
                                it.temperatureC, it.precipitationProbability, it.isDay,
                            )
                        },
                        days = d.days.map {
                            DayDetail(
                                LocalDate.parse(it.date), WeatherCondition.valueOf(it.condition), it.minC, it.maxC,
                                it.precipitationProbability, it.precipitationMm,
                                it.sunrise?.let(LocalTime::parse), it.sunset?.let(LocalTime::parse), it.uvIndexMax,
                            )
                        },
                    )
                },
            )
        } catch (e: Exception) {
            null
        }
    }

    fun encodeSettings(settings: LocationSettings): String = json.encodeToString(LocationSettings.serializer(), settings)

    fun decodeSettings(raw: String?): LocationSettings =
        raw?.let { runCatching { json.decodeFromString(LocationSettings.serializer(), it) }.getOrNull() }
            ?: LocationSettings()
}

@Serializable
private data class CachedSnapshot(
    val version: Int,
    val location: GeoLocation,
    val current: CachedCurrent,
    val forecast: List<CachedDay>,
    val fetchedAtEpochMs: Long,
    val source: String,
    /** Pridané v 1.1.0 – stará cache ho nemá (null). */
    val details: CachedDetails? = null,
)

@Serializable
private data class CachedDetails(
    val pressureHpa: Double? = null,
    val windDirectionDeg: Int? = null,
    val windGustsKmh: Double? = null,
    val hourly: List<CachedHour> = emptyList(),
    val days: List<CachedDayDetail> = emptyList(),
)

@Serializable
private data class CachedHour(
    val time: String,
    val condition: String,
    val temperatureC: Double,
    val precipitationProbability: Int? = null,
    val isDay: Boolean = true,
)

@Serializable
private data class CachedDayDetail(
    val date: String,
    val condition: String,
    val minC: Double,
    val maxC: Double,
    val precipitationProbability: Int? = null,
    val precipitationMm: Double? = null,
    val sunrise: String? = null,
    val sunset: String? = null,
    val uvIndexMax: Double? = null,
)

@Serializable
private data class CachedCurrent(
    val temperatureC: Double,
    val apparentC: Double,
    val humidity: Int,
    val windKmh: Double,
    val condition: String,
    val isDay: Boolean,
)

@Serializable
private data class CachedDay(val date: String, val condition: String, val minC: Double, val maxC: Double)
