package sk.bucala.flipweather.data.local

import kotlinx.coroutines.flow.Flow
import sk.bucala.flipweather.data.model.LocationSettings
import sk.bucala.flipweather.data.model.WeatherSnapshot

/** Offline úložisko: posledný snímok počasia + nastavenia polohy. */
interface WeatherStore {
    val snapshot: Flow<WeatherSnapshot?>
    val locationSettings: Flow<LocationSettings>

    suspend fun saveSnapshot(snapshot: WeatherSnapshot)

    /** Atomická úprava nastavení; vracia novú hodnotu. */
    suspend fun updateLocationSettings(transform: (LocationSettings) -> LocationSettings): LocationSettings
}
