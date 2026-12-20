package sk.bucala.flipweather.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import sk.bucala.flipweather.FlipWeatherApp
import sk.bucala.flipweather.MainActivity
import sk.bucala.flipweather.R
import sk.bucala.flipweather.homewidget.HomeWidgets
import sk.bucala.flipweather.ui.overlay.OverlayScene
import sk.bucala.flipweather.work.RefreshScheduler

/**
 * Počúva odomknutie zariadenia a spustí fullscreen animáciu aktuálneho počasia.
 *
 * ACTION_USER_PRESENT sa od Androidu 8 nedá zaregistrovať v manifeste – receiver musí žiť
 * v bežiacom procese, preto foreground služba (typ specialUse) s tichou notifikáciou.
 * Služba nič nepočíta ani nesťahuje: pri odomknutí len prečíta počasie z cache.
 * Pri zhasnutí displeja (ACTION_SCREEN_OFF) sa rozbehnutá animácia hneď ukončí.
 */
class UnlockOverlayService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var window: WeatherOverlayWindow
    private var lastShownAt = 0L
    private var registered = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_USER_PRESENT -> onUnlocked()
                Intent.ACTION_SCREEN_OFF -> window.dismiss()
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        window = WeatherOverlayWindow(this)
        if (!startInForeground()) {
            stopSelf()
            return
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_SCREEN_OFF)
        }
        // Iba chránené systémové broadcasty → flag exportu netreba (posielať ich smie len systém).
        registerReceiver(receiver, filter)
        registered = true

        // Vypnutie v nastaveniach alebo odobratie povolenia → služba skončí.
        val app = application as FlipWeatherApp
        scope.launch {
            app.container.settingsStore.settings
                .map { it.unlockAnimation }
                .distinctUntilChanged()
                .collect { enabled -> if (!enabled) stopSelf() }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        if (registered) unregisterReceiver(receiver)
        if (::window.isInitialized) window.dismiss()
        scope.cancel()
        super.onDestroy()
    }

    private fun onUnlocked() {
        // Minútový budík (RTC) po prebudení niektoré systémy doručia s oneskorením → čas hneď.
        HomeWidgets.tickNow(this)
        refreshIfStale()
        val now = SystemClock.elapsedRealtime()
        if (now - lastShownAt < MIN_INTERVAL_MS || window.isShowing) return
        if (!UnlockOverlay.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        lastShownAt = now
        val app = application as FlipWeatherApp
        scope.launch {
            val snapshot = app.container.repository.snapshot.first() ?: return@launch
            val settings = app.container.settingsStore.settings.first()
            val scene = OverlayScene.of(snapshot.current.condition, snapshot.current.isDay)
            window.show(scene, settings.animationHz) {}
        }
    }

    /**
     * Pri zhasnutom displeji worker sieť šetrí – po odomknutí preto zastarané počasie hneď
     * obnovíme (WorkManager, len so sieťou). Čerstvé dáta sa nechajú tak.
     */
    private fun refreshIfStale() {
        val app = application as FlipWeatherApp
        scope.launch {
            val snapshot = app.container.repository.snapshot.first()
            if (snapshot == null || snapshot.ageMs(System.currentTimeMillis()) > STALE_ON_UNLOCK_MS) {
                RefreshScheduler.refreshSoon(this@UnlockOverlayService)
            }
        }
    }

    /** @return false, ak systém foreground službu teraz nepovolil. */
    private fun startInForeground(): Boolean {
        val manager = getSystemService(NotificationManager::class.java) ?: return false
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, getString(R.string.unlock_channel_name), NotificationManager.IMPORTANCE_MIN).apply {
                description = getString(R.string.unlock_channel_description)
                setShowBadge(false)
            },
        )
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_weather)
            .setContentTitle(getString(R.string.unlock_notification_title))
            .setContentText(getString(R.string.unlock_notification_text))
            .setContentIntent(open)
            .setOngoing(true)
            .setCategory(Notification.CATEGORY_SERVICE)
            .build()
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            true
        } catch (e: RuntimeException) {
            Log.w(TAG, "Foreground službu nie je možné spustiť", e)
            false
        }
    }

    private companion object {
        const val TAG = "UnlockOverlayService"
        const val CHANNEL_ID = "unlock_overlay"
        const val NOTIFICATION_ID = 42

        /** Opakované odomknutia tesne po sebe animáciu nespúšťajú znova. */
        const val MIN_INTERVAL_MS = 4_000L

        /** Po odomknutí sa obnovujú dáta staršie ako 20 min. */
        const val STALE_ON_UNLOCK_MS = 20 * 60_000L
    }
}
