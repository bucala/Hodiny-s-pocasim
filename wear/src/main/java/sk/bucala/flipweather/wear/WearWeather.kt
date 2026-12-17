package sk.bucala.flipweather.wear

import android.content.Context
import android.util.Base64
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Počasie od telefónu (rovnaký JSON ako WearSync.Payload v aplikácii) + ikona ako PNG. */
@Serializable
data class WearWeather(
    val temperature: Int,
    val condition: String,
    val min: Int? = null,
    val max: Int? = null,
    val place: String,
    val hourColor: Long,
    val minuteColor: Long,
    val use24h: Boolean,
    val fetchedAt: Long,
)

/** Posledné počasie z telefónu, uložené na hodinkách (dlaždica sa vykresľuje aj offline). */
object WearStore {
    private const val PREFS = "wear_weather"
    private val json = Json { ignoreUnknownKeys = true }

    fun save(context: Context, rawJson: String, icon: ByteArray?) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("json", rawJson)
            .putString("icon", icon?.let { Base64.encodeToString(it, Base64.NO_WRAP) })
            .apply()
    }

    fun weather(context: Context): WearWeather? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("json", null)
            ?.let { runCatching { json.decodeFromString(WearWeather.serializer(), it) }.getOrNull() }

    fun icon(context: Context): ByteArray? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("icon", null)
            ?.let { runCatching { Base64.decode(it, Base64.NO_WRAP) }.getOrNull() }
}
