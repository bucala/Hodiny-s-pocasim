package sk.bucala.flipweather.data.local

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import sk.bucala.flipweather.data.model.CurrentWeather
import sk.bucala.flipweather.data.model.DailyForecast
import sk.bucala.flipweather.data.model.GeoLocation
import sk.bucala.flipweather.data.model.LocationSettings
import sk.bucala.flipweather.data.model.WeatherCondition
import sk.bucala.flipweather.data.model.WeatherSnapshot
import java.time.LocalDate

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
