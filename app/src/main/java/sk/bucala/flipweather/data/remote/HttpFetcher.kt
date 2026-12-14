package sk.bucala.flipweather.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Jediná sieťová závislosť dátovej vrstvy – v testoch sa nahradí falošnou implementáciou. */
fun interface HttpFetcher {
    /** Vráti telo odpovede, pri chybe HTTP alebo siete vyhodí [IOException]. */
    suspend fun get(url: String): String
}

class HttpStatusException(val code: Int, url: String) : IOException("HTTP $code for ${url.substringBefore('?')}")

/** Predvolená implementácia nad HttpURLConnection (bez ďalších knižníc). */
object UrlConnectionFetcher : HttpFetcher {
    override suspend fun get(url: String): String = withContext(Dispatchers.IO) {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 15_000
            requestMethod = "GET"
            setRequestProperty("Accept", "application/json")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw HttpStatusException(code, url)
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }
}

internal val LenientJson = kotlinx.serialization.json.Json {
    ignoreUnknownKeys = true
    explicitNulls = false
}
