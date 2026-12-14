package sk.bucala.flipweather.data.location

import sk.bucala.flipweather.data.model.GeoLocation

/** Poloha zariadenia. Abstrakcia kvôli testom a práci na pozadí. */
interface DeviceLocationSource {
    /**
     * @param activeRequest true = smie si vyžiadať čerstvú polohu (popredie),
     *   false = iba posledná známa poloha (WorkManager na pozadí).
     * @return null ak chýba povolenie, poloha je vypnutá alebo neznáma.
     */
    suspend fun currentLocation(activeRequest: Boolean): GeoLocation?
}
