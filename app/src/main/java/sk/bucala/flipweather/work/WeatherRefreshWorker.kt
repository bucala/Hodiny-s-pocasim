package sk.bucala.flipweather.work

import android.content.Context
import android.os.PowerManager
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import sk.bucala.flipweather.FlipWeatherApp
import sk.bucala.flipweather.data.RefreshResult
import sk.bucala.flipweather.homewidget.HomeWidgets

/**
 * Periodická aktualizácia na pozadí. Polohu berie iba „poslednú známu" (žiadne aktívne
 * GPS požiadavky na pozadí), inak poslednú uloženú – takže nepotrebuje ACCESS_BACKGROUND_LOCATION.
 *
 * Šetrenie batérie: pri zhasnutom displeji sa sieť zapína až keď sú dáta staršie ako
 * [IDLE_MAX_AGE_MS] (nikto sa na widget nepozerá). Po odomknutí sa zastarané dáta
 * obnovia hneď (UnlockOverlayService → [RefreshScheduler.refreshSoon]).
 */
class WeatherRefreshWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val repository = (applicationContext as FlipWeatherApp).container.repository
        val screenOn = applicationContext.getSystemService(PowerManager::class.java)?.isInteractive ?: true
        val result = if (screenOn) {
            repository.refresh(force = false, foreground = false)
        } else {
            repository.refresh(force = false, foreground = false, minIntervalMs = IDLE_MAX_AGE_MS)
        }
        return when (result) {
            is RefreshResult.Updated -> {
                // Proces môže hneď po práci skončiť – widget prekreslíme ešte tu.
                HomeWidgets.updateIfChanged(applicationContext)
                Result.success()
            }
            RefreshResult.UpToDate -> Result.success()
            // Bez polohy nemá zmysel opakovať – čaká sa na používateľa.
            RefreshResult.NoLocation -> Result.success()
            is RefreshResult.Failed -> if (runAttemptCount < MAX_RETRIES) Result.retry() else Result.failure()
        }
    }

    private companion object {
        const val MAX_RETRIES = 3
        const val IDLE_MAX_AGE_MS = 90 * 60_000L
    }
}
