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
import sk.bucala.flipweather.settings.WidgetSettings

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "widget_settings")

/** Nastavenia vzhľadu a aktualizácií widgetu. */
class WidgetSettingsStore(context: Context) {

    private val store = context.applicationContext.settingsDataStore

    val settings: Flow<WidgetSettings> =
        store.data.map { it[KEY] }.distinctUntilChanged().map(WidgetSettings::decode)

    suspend fun update(transform: (WidgetSettings) -> WidgetSettings) {
        store.edit { prefs -> prefs[KEY] = WidgetSettings.encode(transform(WidgetSettings.decode(prefs[KEY]))) }
    }

    private companion object {
        val KEY = stringPreferencesKey("settings_v1")
    }
}
