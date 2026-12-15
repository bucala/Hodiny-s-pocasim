package sk.bucala.flipweather.data.model

import java.time.LocalDate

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
) {
    val locationName: String get() = location.name

    fun ageMs(nowMs: Long): Long = nowMs - fetchedAtEpochMs
}
