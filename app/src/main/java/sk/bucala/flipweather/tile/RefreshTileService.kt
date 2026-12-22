package sk.bucala.flipweather.tile

import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import sk.bucala.flipweather.FlipWeatherApp
import sk.bucala.flipweather.R
import sk.bucala.flipweather.data.RefreshResult
import sk.bucala.flipweather.homewidget.HomeWidgets
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt

/**
 * Dlaždica v rýchlych nastaveniach: ťuk = okamžitá aktualizácia počasia (aj widgetov).
 * Podtitul ukazuje teplotu a čas poslednej aktualizácie.
 */
class RefreshTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        scope.launch { render(refreshing = refreshing) }
    }

    override fun onClick() {
        super.onClick()
        if (refreshing) return
        refreshing = true
        val app = applicationContext as FlipWeatherApp
        scope.launch {
            render(refreshing = true)
            val result = runCatching { app.container.repository.refresh(force = true, foreground = true) }.getOrNull()
            HomeWidgets.updateIfChanged(app)
            refreshing = false
            render(refreshing = false, failed = result == null || result is RefreshResult.Failed || result == RefreshResult.NoLocation)
        }
    }

    private suspend fun render(refreshing: Boolean, failed: Boolean = false) {
        val app = applicationContext as FlipWeatherApp
        val snapshot = app.container.repository.snapshot.first()
        withContext(Dispatchers.Main) {
            val tile = qsTile ?: return@withContext
            tile.label = getString(R.string.tile_label)
            tile.state = if (refreshing) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            val subtitle = when {
                refreshing -> getString(R.string.tile_refreshing)
                failed -> getString(R.string.tile_failed)
                snapshot == null -> getString(R.string.tile_no_data)
                else -> getString(
                    R.string.tile_subtitle,
                    snapshot.current.temperatureC.roundToInt(),
                    DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(snapshot.fetchedAtEpochMs)),
                )
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = subtitle
            } else {
                tile.contentDescription = subtitle
            }
            tile.updateTile()
        }
    }

    private companion object {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

        @Volatile
        var refreshing = false
    }
}
