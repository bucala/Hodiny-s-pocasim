package sk.bucala.flipweather.ui.radar

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import sk.bucala.flipweather.data.remote.HttpStatusException
import sk.bucala.flipweather.data.remote.LenientJson
import sk.bucala.flipweather.data.remote.UrlConnectionFetcher
import java.net.HttpURLConnection
import java.net.URL

/**
 * Radar zrážok z RainViewer (bezplatné verejné API, bez kľúča) nad tmavou mapou CARTO
 * (dáta © OpenStreetMap). Snímky sa sťahujú iba pri otvorení záložky Radar.
 */
object RadarClient {

    /** Najväčšie priblíženie, ktoré verejné API RainViewer poskytuje. */
    const val ZOOM = 7

    data class Frame(val timeEpochS: Long, val path: String, val forecast: Boolean)

    data class Frames(val host: String, val frames: List<Frame>)

    @Serializable
    private data class Maps(val host: String = "", val radar: Radar = Radar())

    @Serializable
    private data class Radar(val past: List<Entry> = emptyList(), val nowcast: List<Entry> = emptyList())

    @Serializable
    private data class Entry(val time: Long = 0, val path: String = "")

    /** Posledných ~[maxPast] snímok merania + krátkodobá predpoveď, ak ju API dáva. */
    suspend fun frames(maxPast: Int = 8): Frames {
        val raw = UrlConnectionFetcher.get("https://api.rainviewer.com/public/weather-maps.json")
        val maps = LenientJson.decodeFromString(Maps.serializer(), raw)
        val past = maps.radar.past.filter { it.path.isNotBlank() }.takeLast(maxPast).map { Frame(it.time, it.path, false) }
        val next = maps.radar.nowcast.filter { it.path.isNotBlank() }.map { Frame(it.time, it.path, true) }
        return Frames(maps.host.ifBlank { "https://tilecache.rainviewer.com" }, past + next)
    }

    /** Dlaždica radaru (farebná schéma 2, vyhladená, so snehom); priehľadná tam, kde neprší. */
    fun radarUrl(host: String, frame: Frame, tile: RadarTiles.Tile): String =
        "$host${frame.path}/256/${tile.zoom}/${tile.x}/${tile.y}/2/1_1.png"

    /** Podklad: tmavá mapa CARTO (@2x – ostrá aj na hustých displejoch). */
    fun baseUrl(tile: RadarTiles.Tile): String {
        val sub = "abcd"[(tile.x + tile.y).mod(4)]
        return "https://$sub.basemaps.cartocdn.com/dark_all/${tile.zoom}/${tile.x}/${tile.y}@2x.png"
    }

    private val cache = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    /** Stiahne a dekóduje obrázok (s pamäťovou cache); null pri chybe. */
    suspend fun bitmap(url: String): Bitmap? {
        cache.get(url)?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching {
                val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10_000
                    readTimeout = 15_000
                    setRequestProperty("User-Agent", "MYClockWeather-Android")
                }
                try {
                    if (connection.responseCode !in 200..299) throw HttpStatusException(connection.responseCode, url)
                    connection.inputStream.use { BitmapFactory.decodeStream(it) }
                } finally {
                    connection.disconnect()
                }
            }.getOrNull()?.also { cache.put(url, it) }
        }
    }
}
