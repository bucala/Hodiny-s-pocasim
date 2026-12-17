package sk.bucala.flipweather.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import sk.bucala.flipweather.settings.WidgetSettings

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "widget_settings")

/**
 * Nastavenia vzhľadu a aktualizácií widgetu.
 *
 * [settings] sú spoločné pre všetky widgety. Widget môže mať vlastný vzhľad ([perWidget],
 * napr. z obrazovky pri pridaní na plochu); správanie (aktualizácie, GIF…) ostáva spoločné –
 * viď [WidgetSettings.withAppearanceOf].
 */
class WidgetSettingsStore(context: Context) {

    private val store = context.applicationContext.settingsDataStore

    val settings: Flow<WidgetSettings> =
        store.data.map { it[KEY] }.distinctUntilChanged().map(WidgetSettings::decode)

    /** Vlastné nastavenia jednotlivých widgetov (id widgetu → nastavenia). */
    val perWidget: Flow<Map<Int, WidgetSettings>> = store.data
        .map { prefs ->
            prefs.asMap().mapNotNull { (key, value) ->
                val id = key.name.removePrefix(WIDGET_PREFIX).takeIf { key.name.startsWith(WIDGET_PREFIX) }?.toIntOrNull()
                if (id == null || value !is String) null else id to WidgetSettings.decode(value)
            }.toMap()
        }
        .distinctUntilChanged()

    suspend fun update(transform: (WidgetSettings) -> WidgetSettings) {
        store.edit { prefs -> prefs[KEY] = WidgetSettings.encode(transform(WidgetSettings.decode(prefs[KEY]))) }
    }

    /** Výsledné nastavenia widgetu [id]: spoločné správanie + vlastný vzhľad, ak ho má. */
    suspend fun settingsFor(id: Int): WidgetSettings {
        val prefs = store.data.first()
        val global = WidgetSettings.decode(prefs[KEY])
        val own = prefs[widgetKey(id)]?.let(WidgetSettings::decode) ?: return global
        return global.withAppearanceOf(own)
    }

    /**
     * Zmena nastavení pri úprave widgetu [id] (null = spoločné nastavenia). Vzhľad ide do
     * vlastných nastavení widgetu, správanie do spoločných – nič sa nestratí.
     */
    suspend fun update(id: Int?, transform: (WidgetSettings) -> WidgetSettings) {
        if (id == null) return update(transform)
        store.edit { prefs ->
            val global = WidgetSettings.decode(prefs[KEY])
            val own = prefs[widgetKey(id)]?.let(WidgetSettings::decode)
            val changed = transform(own?.let(global::withAppearanceOf) ?: global)
            prefs[KEY] = WidgetSettings.encode(changed.withAppearanceOf(global))
            prefs[widgetKey(id)] = WidgetSettings.encode(changed)
        }
    }

    /** Widget [id] dostane vlastný vzhľad [appearance] (napr. po pridaní na plochu). */
    suspend fun setWidget(id: Int, appearance: WidgetSettings) {
        store.edit { it[widgetKey(id)] = WidgetSettings.encode(appearance) }
    }

    /** Widget sa vráti k spoločnému vzhľadu. */
    suspend fun clearWidget(id: Int) {
        store.edit { it.remove(widgetKey(id)) }
    }

    /** Odstránené widgety (nech v nastaveniach neostávajú siroty). */
    suspend fun removeWidgets(ids: IntArray) {
        if (ids.isEmpty()) return
        store.edit { prefs -> ids.forEach { prefs.remove(widgetKey(it)) } }
    }

    /** Ponechá vlastné nastavenia iba widgetom, ktoré ešte existujú. */
    suspend fun retainWidgets(existing: IntArray) {
        val keep = existing.toSet()
        store.edit { prefs ->
            prefs.asMap().keys
                .filter { it.name.startsWith(WIDGET_PREFIX) && it.name.removePrefix(WIDGET_PREFIX).toIntOrNull() !in keep }
                .forEach { prefs.remove(it) }
        }
    }

    private companion object {
        val KEY = stringPreferencesKey("settings_v1")
        const val WIDGET_PREFIX = "widget_"
        fun widgetKey(id: Int) = stringPreferencesKey("$WIDGET_PREFIX$id")
    }
}
