package sk.bucala.flipweather

import android.content.Context
import sk.bucala.flipweather.data.WeatherRepository
import sk.bucala.flipweather.data.local.DataStoreWeatherStore
import sk.bucala.flipweather.data.local.WidgetSettingsStore
import sk.bucala.flipweather.data.location.FusedDeviceLocationSource
import sk.bucala.flipweather.data.remote.GeocodingClient
import sk.bucala.flipweather.data.remote.OpenMeteoClient
import sk.bucala.flipweather.data.remote.OpenWeatherMapClient
import sk.bucala.flipweather.data.remote.WeatherSource

/** Jednoduché manuálne DI – zdieľané aplikáciou, widgetom aj WorkManagerom. */
class AppContainer(context: Context) {

    val deviceLocation = FusedDeviceLocationSource(context)

    val settingsStore = WidgetSettingsStore(context)

    private val sources: List<WeatherSource> = buildList {
        add(OpenMeteoClient())
        BuildConfig.OWM_API_KEY.takeIf { it.isNotBlank() }?.let { add(OpenWeatherMapClient(it)) }
    }

    val repository = WeatherRepository(
        store = DataStoreWeatherStore(context),
        deviceLocation = deviceLocation,
        geocoding = GeocodingClient(),
        sources = sources,
    )
}
