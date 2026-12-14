package sk.bucala.flipweather.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.os.Build
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import sk.bucala.flipweather.data.model.GeoLocation
import java.util.Locale
import kotlin.coroutines.resume

/**
 * Poloha cez FusedLocationProviderClient s nízkou spotrebou:
 * PRIORITY_BALANCED_POWER_ACCURACY (~100 m, Wi-Fi/mobilná sieť) a len hrubé povolenie –
 * na počasie stačí presnosť na úrovni mesta. Názov mesta zisťuje systémový [Geocoder].
 */
class FusedDeviceLocationSource(context: Context) : DeviceLocationSource {

    private val appContext = context.applicationContext
    private val client = LocationServices.getFusedLocationProviderClient(appContext)

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission") // kontroluje hasPermission()
    override suspend fun currentLocation(activeRequest: Boolean): GeoLocation? {
        if (!hasPermission()) return null
        val location: Location = try {
            val fresh = if (activeRequest) {
                withTimeoutOrNull(15_000) {
                    val cts = CancellationTokenSource()
                    client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token).await(cts)
                }
            } else {
                null
            }
            fresh ?: client.lastLocation.await()
        } catch (e: SecurityException) {
            // Na pozadí bez ACCESS_BACKGROUND_LOCATION systém polohu nevydá.
            null
        } catch (e: Exception) {
            null
        } ?: return null

        return GeoLocation(
            name = cityName(location.latitude, location.longitude).orEmpty(),
            latitude = location.latitude,
            longitude = location.longitude,
        )
    }

    private suspend fun cityName(lat: Double, lon: Double): String? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(appContext, Locale.getDefault())
        val address: Address? = withTimeoutOrNull(5_000) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { cont ->
                    geocoder.getFromLocation(
                        lat,
                        lon,
                        1,
                        object : Geocoder.GeocodeListener {
                            override fun onGeocode(addresses: MutableList<Address>) {
                                if (cont.isActive) cont.resume(addresses.firstOrNull())
                            }

                            override fun onError(errorMessage: String?) {
                                if (cont.isActive) cont.resume(null)
                            }
                        },
                    )
                }
            } else {
                withContext(Dispatchers.IO) {
                    @Suppress("DEPRECATION")
                    runCatching { geocoder.getFromLocation(lat, lon, 1)?.firstOrNull() }.getOrNull()
                }
            }
        }
        return address?.let { it.locality ?: it.subAdminArea ?: it.adminArea }
    }
}
