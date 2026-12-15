package sk.bucala.flipweather.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import sk.bucala.flipweather.FlipWeatherApp
import sk.bucala.flipweather.data.RefreshResult
import sk.bucala.flipweather.homewidget.HomeWidgets

/**
 * Periodická aktualizácia na pozadí. Polohu berie iba „poslednú známu" (žiadne aktívne
 * GPS požiadavky na pozadí), inak poslednú uloženú – takže nepotrebuje ACCESS_BACKGROUND_LOCATION.
 */
class WeatherRefreshWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val repository = (applicationContext as FlipWeatherApp).container.repository
        return when (val result = repository.refresh(force = false, foreground = false)) {
            is RefreshResult.Updated -> {
                // Proces môže hneď po práci skončiť – widget prekreslíme ešte tu.
                HomeWidgets.updateAll(applicationContext)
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
    }
}
