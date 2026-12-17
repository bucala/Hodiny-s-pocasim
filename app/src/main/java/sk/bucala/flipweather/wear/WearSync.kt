package sk.bucala.flipweather.wear

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.unit.Density
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import sk.bucala.flipweather.data.model.WeatherSnapshot
import sk.bucala.flipweather.homewidget.WidgetColors
import sk.bucala.flipweather.settings.WidgetSettings
import sk.bucala.flipweather.ui.homewidget.drawStaticWeather
import sk.bucala.flipweather.ui.homewidget.renderImage
import sk.bucala.flipweather.ui.widget.labelRes
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * Počasie pre dlaždicu na hodinkách Wear OS (Data Layer). Hodinky si nič nesťahujú samy –
 * telefón im pri každej zmene pošle teplotu, stav, miesto, farby hodín a hotovú ikonu.
 * Bez spárovaných hodiniek (alebo bez Google Play služieb) sa nič nedeje.
 */
object WearSync {

    const val PATH = "/weather"
    const val REQUEST_PATH = "/weather/request"
    private const val TAG = "WearSync"
    private const val ICON_PX = 96

    /** Obsah pre hodinky – rovnaký formát číta modul `wear` (WearWeather). */
    @Serializable
    data class Payload(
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

    private val json = Json { encodeDefaults = true }

    suspend fun push(context: Context, settings: WidgetSettings, snapshot: WeatherSnapshot?) {
        if (snapshot == null) return
        runCatching {
            val nodes = Wearable.getNodeClient(context).connectedNodes.await()
            if (nodes.isEmpty()) return
            val colors = WidgetColors.resolve(context, settings)
            val today = snapshot.details?.days?.firstOrNull { it.date == LocalDate.now() }
            val payload = Payload(
                temperature = snapshot.current.temperatureC.roundToInt(),
                condition = context.getString(snapshot.current.condition.labelRes()),
                min = today?.minC?.roundToInt(),
                max = today?.maxC?.roundToInt(),
                place = snapshot.locationName,
                hourColor = colors.hourColor,
                minuteColor = colors.minuteColor,
                use24h = settings.use24h,
                fetchedAt = snapshot.fetchedAtEpochMs,
            )
            val request = PutDataMapRequest.create(PATH).apply {
                dataMap.putString("json", json.encodeToString(Payload.serializer(), payload))
                dataMap.putByteArray("icon", icon(context, settings, snapshot))
            }.asPutDataRequest().setUrgent()
            Wearable.getDataClient(context).putDataItem(request).await()
        }.onFailure { Log.d(TAG, "Hodinky nedostali počasie: ${it.javaClass.simpleName}") }
    }

    /** Ikona v zvolenej sade ako PNG (dlaždica ju zobrazí ako obrázok). */
    private fun icon(context: Context, settings: WidgetSettings, snapshot: WeatherSnapshot): ByteArray {
        val density = Density(context.resources.displayMetrics.density)
        val bitmap = renderImage(ICON_PX, ICON_PX, density) {
            drawStaticWeather(snapshot.current.condition, snapshot.current.isDay, settings.iconSet)
        }.asAndroidBitmap()
        return ByteArrayOutputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            it.toByteArray()
        }
    }
}
