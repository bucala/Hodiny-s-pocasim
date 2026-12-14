package sk.bucala.flipweather.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import sk.bucala.flipweather.data.local.WeatherStore
import sk.bucala.flipweather.data.location.DeviceLocationSource
import sk.bucala.flipweather.data.model.CurrentWeather
import sk.bucala.flipweather.data.model.GeoLocation
import sk.bucala.flipweather.data.model.LocationSettings
import sk.bucala.flipweather.data.model.WeatherCondition
import sk.bucala.flipweather.data.model.WeatherSnapshot
import sk.bucala.flipweather.data.remote.WeatherSource
import java.io.IOException

val BRATISLAVA = GeoLocation("Bratislava", 48.1486, 17.1077, "Slovensko")
val KOSICE = GeoLocation("Košice", 48.7164, 21.2611, "Slovensko")

class InMemoryStore(
    snapshot: WeatherSnapshot? = null,
    settings: LocationSettings = LocationSettings(),
) : WeatherStore {
    val snapshotFlow = MutableStateFlow(snapshot)
    val settingsFlow = MutableStateFlow(settings)
    override val snapshot: Flow<WeatherSnapshot?> = snapshotFlow
    override val locationSettings: Flow<LocationSettings> = settingsFlow
    override suspend fun saveSnapshot(snapshot: WeatherSnapshot) { snapshotFlow.value = snapshot }
    override suspend fun updateLocationSettings(transform: (LocationSettings) -> LocationSettings): LocationSettings {
        settingsFlow.value = transform(settingsFlow.value)
        return settingsFlow.value
    }
}

class FakeDeviceLocation(var location: GeoLocation? = null) : DeviceLocationSource {
    val requests = mutableListOf<Boolean>()
    override suspend fun currentLocation(activeRequest: Boolean): GeoLocation? {
        requests += activeRequest
        return location
    }
}

class FakeSource(
    override val id: String,
    var fail: Boolean = false,
    private val now: () -> Long = { 0L },
) : WeatherSource {
    val requested = mutableListOf<GeoLocation>()
    override suspend fun fetch(location: GeoLocation): WeatherSnapshot {
        requested += location
        if (fail) throw IOException("$id down")
        return snapshot(location, now(), id)
    }
}

fun snapshot(location: GeoLocation, fetchedAt: Long, source: String = "test") = WeatherSnapshot(
    location = location,
    current = CurrentWeather(9.0, 6.0, 80, 12.0, WeatherCondition.CLOUDY, true),
    forecast = emptyList(),
    fetchedAtEpochMs = fetchedAt,
    source = source,
)
