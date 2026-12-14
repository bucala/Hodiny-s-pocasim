package sk.bucala.flipweather.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import sk.bucala.flipweather.data.model.GeoLocation
import java.net.URLEncoder

/** Vyhľadávanie miest podľa názvu (Open-Meteo Geocoding API, bez kľúča). */
class GeocodingClient(
    private val http: HttpFetcher = UrlConnectionFetcher,
) {
    suspend fun search(query: String, language: String, limit: Int = 8): List<GeoLocation> {
        val q = query.trim()
        if (q.length < 2) return emptyList()
        val url = "https://geocoding-api.open-meteo.com/v1/search" +
            "?name=${URLEncoder.encode(q, "UTF-8")}" +
            "&count=$limit&language=${URLEncoder.encode(language, "UTF-8")}&format=json"
        return parseGeocoding(http.get(url))
    }
}

@Serializable
internal data class GeocodingResponse(val results: List<GeocodingResult> = emptyList())

@Serializable
internal data class GeocodingResult(
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val country: String? = null,
    @SerialName("admin1") val region: String? = null,
)

internal fun parseGeocoding(body: String): List<GeoLocation> =
    LenientJson.decodeFromString<GeocodingResponse>(body).results.map {
        GeoLocation(it.name, it.latitude, it.longitude, it.country, it.region)
    }
