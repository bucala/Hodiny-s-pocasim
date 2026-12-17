package sk.bucala.flipweather.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import sk.bucala.flipweather.data.local.WeatherStore
import sk.bucala.flipweather.data.location.DeviceLocationSource
import sk.bucala.flipweather.data.model.GeoLocation
import sk.bucala.flipweather.data.model.LocationMode
import sk.bucala.flipweather.data.model.LocationSettings
import sk.bucala.flipweather.data.model.WeatherSnapshot
import sk.bucala.flipweather.data.remote.GeocodingClient
import sk.bucala.flipweather.data.remote.WeatherSource

sealed interface RefreshResult {
    data class Updated(val snapshot: WeatherSnapshot) : RefreshResult

    /** Cache je dosť čerstvá a poloha sa nezmenila – nič sme nesťahovali. */
    data object UpToDate : RefreshResult

    /** Nemáme žiadnu polohu (bez povolenia a bez ručne zvoleného mesta). */
    data object NoLocation : RefreshResult

    /** Všetky zdroje zlyhali; widget ďalej zobrazuje cache, ak existuje. */
    data class Failed(val errors: List<Throwable>, val hasCache: Boolean) : RefreshResult
}

/**
 * Jediný zdroj pravdy pre widget: UI pozoruje [snapshot] (cache), sieť ho len aktualizuje.
 * Rovnakú inštanciu používa aplikácia aj WorkManager.
 */
class WeatherRepository(
    private val store: WeatherStore,
    private val deviceLocation: DeviceLocationSource,
    private val geocoding: GeocodingClient,
    /** Zdroje v poradí priority: Open-Meteo, prípadne OpenWeatherMap ako fallback. */
    private val sources: List<WeatherSource>,
    private val now: () -> Long = System::currentTimeMillis,
    private val minRefreshIntervalMs: Long = 10 * 60_000L,
) {
    private val refreshMutex = Mutex()

    val snapshot: Flow<WeatherSnapshot?> = store.snapshot
    val locationSettings: Flow<LocationSettings> = store.locationSettings

    /**
     * @param force ignoruje [minRefreshIntervalMs] (manuálne obnovenie, zmena mesta).
     * @param foreground true = smieme si vyžiadať čerstvú polohu zariadenia.
     * @param minIntervalMs dáta mladšie ako toto sa neobnovujú (pri zhasnutom displeji dlhší interval).
     */
    suspend fun refresh(
        force: Boolean = false,
        foreground: Boolean = true,
        minIntervalMs: Long = minRefreshIntervalMs,
    ): RefreshResult = refreshMutex.withLock {
        val settings = store.locationSettings.first()
        val cached = store.snapshot.first()
        val location = resolveLocation(settings, foreground) ?: return@withLock RefreshResult.NoLocation

        if (!force && cached != null &&
            cached.ageMs(now()) < minIntervalMs &&
            cached.location.distanceKmTo(location) < SAME_PLACE_KM
        ) {
            return@withLock RefreshResult.UpToDate
        }

        val errors = mutableListOf<Throwable>()
        for (source in sources) {
            try {
                val fresh = source.fetch(location)
                store.saveSnapshot(fresh)
                return@withLock RefreshResult.Updated(fresh)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errors += e
            }
        }
        RefreshResult.Failed(errors, hasCache = cached != null)
    }

    /** Vyhľadanie mesta podľa názvu (vyžaduje sieť). */
    suspend fun searchCities(query: String, language: String): List<GeoLocation> =
        geocoding.search(query, language)

    /** Prepne na ručne zvolené mesto a uloží ho medzi nedávne (dostupné offline). */
    suspend fun selectManualLocation(location: GeoLocation) {
        store.updateLocationSettings { it.copy(mode = LocationMode.MANUAL, manual = location).withRecent(location) }
    }

    /** Obnovenie polohy zo zálohy nastavení. */
    suspend fun restoreLocationSettings(settings: LocationSettings) {
        store.updateLocationSettings { settings }
    }

    suspend fun useDeviceLocation() {
        store.updateLocationSettings { it.copy(mode = LocationMode.AUTO) }
    }

    private suspend fun resolveLocation(settings: LocationSettings, foreground: Boolean): GeoLocation? =
        when (settings.mode) {
            LocationMode.MANUAL -> settings.manual ?: settings.lastDevice
            LocationMode.AUTO -> {
                val device = deviceLocation.currentLocation(activeRequest = foreground)
                if (device == null) {
                    // Na pozadí / bez povolenia: posledná známa poloha zariadenia, inak ručné mesto.
                    settings.lastDevice ?: settings.manual
                } else {
                    val named = device.withFallbackName(settings.lastDevice)
                    store.updateLocationSettings { it.copy(lastDevice = named) }
                    named
                }
            }
        }

    /** Ak Geocoder nevrátil názov a sme blízko poslednej polohy, prevezmeme jej názov. */
    private fun GeoLocation.withFallbackName(previous: GeoLocation?): GeoLocation =
        if (name.isBlank() && previous != null && previous.name.isNotBlank() && distanceKmTo(previous) < NAME_REUSE_KM) {
            copy(name = previous.name, country = previous.country, region = previous.region)
        } else {
            this
        }

    private companion object {
        const val SAME_PLACE_KM = 2.0
        const val NAME_REUSE_KM = 5.0
    }
}
