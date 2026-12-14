package sk.bucala.flipweather.data.model

import kotlinx.serialization.Serializable
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Miesto, pre ktoré sťahujeme počasie (z GPS alebo z ručného vyhľadávania). */
@Serializable
data class GeoLocation(
    /** Názov mesta; prázdny = neznámy (UI zobrazí „Aktuálna poloha"). */
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val country: String? = null,
    /** Kraj / región – na rozlíšenie rovnako pomenovaných miest. */
    val region: String? = null,
) {
    /** Vzdialenosť po povrchu Zeme (haversine) v km. */
    fun distanceKmTo(other: GeoLocation): Double {
        val r = 6371.0
        val dLat = Math.toRadians(other.latitude - latitude)
        val dLon = Math.toRadians(other.longitude - longitude)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(latitude)) * cos(Math.toRadians(other.latitude)) * sin(dLon / 2).pow(2)
        return 2 * r * asin(sqrt(a))
    }

    /** Rovnaké miesto pre potreby zoznamu nedávnych miest (~1 km). */
    fun isSamePlace(other: GeoLocation): Boolean = distanceKmTo(other) < 1.0
}

enum class LocationMode {
    /** Poloha zariadenia (FusedLocationProvider). */
    AUTO,

    /** Ručne vybrané mesto. */
    MANUAL,
}

/** Používateľské nastavenia polohy, ukladané offline. */
@Serializable
data class LocationSettings(
    val mode: LocationMode = LocationMode.AUTO,
    val manual: GeoLocation? = null,
    /** Posledná známa poloha zariadenia – fallback pre prácu na pozadí. */
    val lastDevice: GeoLocation? = null,
    /** Nedávno vyhľadané mestá (najnovšie prvé), dostupné aj offline. */
    val recent: List<GeoLocation> = emptyList(),
) {
    fun withRecent(location: GeoLocation, limit: Int = 8): LocationSettings =
        copy(recent = (listOf(location) + recent.filterNot { it.isSamePlace(location) }).take(limit))
}
