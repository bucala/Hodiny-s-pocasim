package sk.bucala.flipweather.data.local

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import sk.bucala.flipweather.data.model.LocationSettings
import sk.bucala.flipweather.settings.ClockFont
import sk.bucala.flipweather.settings.WidgetSettings

/**
 * Záloha nastavení do súboru (prechod na nový telefón): vzhľad a správanie widgetu a poloha.
 * Vlastné nastavenia jednotlivých widgetov sa nezálohujú – ich čísla na novom telefóne neplatia.
 */
@Serializable
data class SettingsBackup(
    val format: String = FORMAT,
    val version: Int = VERSION,
    val appVersion: String = "",
    val settings: WidgetSettings,
    val location: LocationSettings? = null,
) {
    companion object {
        const val FORMAT = "sk.bucala.flipweather.settings"
        const val VERSION = 1

        private val json = Json {
            ignoreUnknownKeys = true
            prettyPrint = true
            encodeDefaults = true
        }

        fun encode(backup: SettingsBackup): String = json.encodeToString(serializer(), backup)

        /**
         * Načíta zálohu; vlastný font sa na inom zariadení nemusí nájsť → font zamykacej obrazovky.
         * Vyhodí [IllegalArgumentException], ak súbor nie je záloha tejto aplikácie.
         */
        fun decode(raw: String, fontExists: (String) -> Boolean): SettingsBackup {
            val backup = runCatching { json.decodeFromString(serializer(), raw) }.getOrNull()
            require(backup != null && backup.format == FORMAT) { "Not a settings backup" }
            val s = backup.settings
            val path = s.customFontPath
            val fixed = if (s.clockFont == ClockFont.CUSTOM && (path == null || !fontExists(path))) {
                s.withFont(ClockFont.LOCKSCREEN, customPath = null)
            } else {
                s
            }
            return backup.copy(settings = fixed)
        }
    }
}
