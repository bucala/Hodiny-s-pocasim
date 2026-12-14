package sk.bucala.flipweather.data.remote

import sk.bucala.flipweather.data.model.GeoLocation
import sk.bucala.flipweather.data.model.WeatherSnapshot

/** Poskytovateľ počasia. Repozitár ich skúša v poradí (primárny → fallback). */
interface WeatherSource {
    val id: String
    suspend fun fetch(location: GeoLocation): WeatherSnapshot
}
