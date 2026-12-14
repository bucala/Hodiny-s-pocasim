package sk.bucala.flipweather.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import sk.bucala.flipweather.data.model.LocationSettings
import sk.bucala.flipweather.data.model.WeatherSnapshot

private val Context.weatherDataStore: DataStore<Preferences> by preferencesDataStore(name = "weather")

/** [WeatherStore] nad Preferences DataStore (JSON hodnoty cez [SnapshotCodec]). */
class DataStoreWeatherStore(context: Context) : WeatherStore {

    private val store = context.applicationContext.weatherDataStore

    override val snapshot: Flow<WeatherSnapshot?> =
        store.data.map { it[KEY_SNAPSHOT] }.distinctUntilChanged().map(SnapshotCodec::decode)

    override val locationSettings: Flow<LocationSettings> =
        store.data.map { it[KEY_LOCATION] }.distinctUntilChanged().map(SnapshotCodec::decodeSettings)

    override suspend fun saveSnapshot(snapshot: WeatherSnapshot) {
        store.edit { it[KEY_SNAPSHOT] = SnapshotCodec.encode(snapshot) }
    }

    override suspend fun updateLocationSettings(transform: (LocationSettings) -> LocationSettings): LocationSettings {
        var result = LocationSettings()
        store.edit { prefs ->
            result = transform(SnapshotCodec.decodeSettings(prefs[KEY_LOCATION]))
            prefs[KEY_LOCATION] = SnapshotCodec.encodeSettings(result)
        }
        return result
    }

    private companion object {
        val KEY_SNAPSHOT = stringPreferencesKey("snapshot_v1")
        val KEY_LOCATION = stringPreferencesKey("location_settings")
    }
}
