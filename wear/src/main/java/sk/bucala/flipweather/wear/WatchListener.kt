package sk.bucala.flipweather.wear

import androidx.wear.tiles.TileService
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.WearableListenerService

/** Telefón poslal nové počasie → uložiť a obnoviť dlaždicu. */
class WatchListener : WearableListenerService() {
    override fun onDataChanged(events: DataEventBuffer) {
        events.forEach { event ->
            if (event.type != DataEvent.TYPE_CHANGED || event.dataItem.uri.path != PATH) return@forEach
            val map = DataMapItem.fromDataItem(event.dataItem).dataMap
            val raw = map.getString("json") ?: return@forEach
            WearStore.save(this, raw, map.getByteArray("icon"))
        }
        TileService.getUpdater(this).requestUpdate(WeatherTileService::class.java)
    }

    companion object {
        const val PATH = "/weather"
        const val REQUEST_PATH = "/weather/request"
    }
}
