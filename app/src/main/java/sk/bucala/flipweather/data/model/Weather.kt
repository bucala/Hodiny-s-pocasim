package sk.bucala.flipweather.data.model

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Zjednodušené kategórie počasia, na ktoré mapujeme WMO kódy z Open-Meteo.
 * Každá kategória má vlastnú „hero" ikonu vo widgete aj vlastnú fullscreen animáciu.
 */
enum class WeatherCondition {
    CLEAR,
    PARTLY_CLOUDY,
    CLOUDY,
    FOG,
    DRIZZLE,
    RAIN,
    THUNDERSTORM,
    SNOW;

    companion object {
        /** Mapovanie WMO Weather interpretation codes (https://open-meteo.com/en/docs). */
        fun fromWmoCode(code: Int): WeatherCondition = when (code) {
            0 -> CLEAR
            1, 2 -> PARTLY_CLOUDY
            3 -> CLOUDY
            45, 48 -> FOG
            51, 53, 55, 56, 57 -> DRIZZLE
            61, 63, 65, 66, 67, 80, 81, 82 -> RAIN
            71, 73, 75, 77, 85, 86 -> SNOW
            95, 96, 99 -> THUNDERSTORM
            else -> CLOUDY
        }
    }
}

data class CurrentWeather(
    val temperatureC: Double,
    val apparentTemperatureC: Double,
    val humidityPercent: Int,
    val windSpeedKmh: Double,
    val condition: WeatherCondition,
    val isDay: Boolean,
)

data class DailyForecast(
    val date: LocalDate,
    val condition: WeatherCondition,
    val minC: Double,
    val maxC: Double,
)

/** Kompletný stav, ktorý widget potrebuje na vykreslenie. */
data class WeatherSnapshot(
    val location: GeoLocation,
    val current: CurrentWeather,
    /** Nasledujúce 3 dni (bez dneška). */
    val forecast: List<DailyForecast>,
    val fetchedAtEpochMs: Long,
    /** Identifikátor zdroja dát, napr. „open-meteo" alebo „openweathermap". */
    val source: String,
    /** Rozšírené údaje pre okno s detailom počasia; staršia cache ich nemá. */
    val details: WeatherDetails? = null,
) {
    val locationName: String get() = location.name

    fun ageMs(nowMs: Long): Long = nowMs - fetchedAtEpochMs
}

/** Predpoveď na jednu hodinu (miestny čas miesta). */
data class HourlyForecast(
    val time: LocalDateTime,
    val condition: WeatherCondition,
    val temperatureC: Double,
    /** Pravdepodobnosť zrážok v %, ak ju zdroj poskytuje. */
    val precipitationProbability: Int? = null,
    val isDay: Boolean = true,
)

/** Deň v detailnej predpovedi (vrátane dneška). */
data class DayDetail(
    val date: LocalDate,
    val condition: WeatherCondition,
    val minC: Double,
    val maxC: Double,
    val precipitationProbability: Int? = null,
    val precipitationMm: Double? = null,
    val sunrise: LocalTime? = null,
    val sunset: LocalTime? = null,
    val uvIndexMax: Double? = null,
)

/** Všetko navyše, čo zobrazuje okno s kompletným počasím. */
data class WeatherDetails(
    val pressureHpa: Double? = null,
    val windDirectionDeg: Int? = null,
    val windGustsKmh: Double? = null,
    /** Najbližších ~48 hodín od aktuálnej hodiny. */
    val hourly: List<HourlyForecast> = emptyList(),
    /** Dnešok a nasledujúce dni (až 7). */
    val days: List<DayDetail> = emptyList(),
)
