package sk.bucala.flipweather.work

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

/** Plánovanie aktualizácií počasia cez WorkManager (interval 15–30 min). */
object RefreshScheduler {

    private const val PERIODIC_WORK = "weather-refresh-periodic"
    private const val ONE_TIME_WORK = "weather-refresh-now"
    const val DEFAULT_INTERVAL_MINUTES = 30L

    private val networkConstraint = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    /** Idempotentné – volá sa pri štarte aplikácie aj po zmene intervalu v nastaveniach. */
    fun schedulePeriodic(context: Context, intervalMinutes: Long = DEFAULT_INTERVAL_MINUTES) {
        val minutes = intervalMinutes.coerceIn(15L, 30L) // 15 min je minimum WorkManageru
        val request = PeriodicWorkRequestBuilder<WeatherRefreshWorker>(minutes, TimeUnit.MINUTES, 5, TimeUnit.MINUTES)
            .setConstraints(networkConstraint)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(PERIODIC_WORK, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    /** Jednorazová aktualizácia na pozadí, napr. keď sa vráti sieť alebo po pridaní widgetu. */
    fun refreshSoon(context: Context) {
        val request = OneTimeWorkRequestBuilder<WeatherRefreshWorker>()
            .setConstraints(networkConstraint)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(ONE_TIME_WORK, ExistingWorkPolicy.REPLACE, request)
    }
}
