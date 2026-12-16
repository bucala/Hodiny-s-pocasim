package sk.bucala.flipweather

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.AlarmClock
import android.util.Log
import android.view.MotionEvent
import android.view.View
import sk.bucala.flipweather.homewidget.HomeWidgets

/**
 * Ťuk na čas vo widgete, keď je zapnutý easter egg: neviditeľné okno, ktoré počíta ťuknutia.
 *
 * Prvý ťuk spustí toto okno (priehľadné, bez animácie). Ďalšie ťuky na to isté miesto už
 * dopadnú naň (alebo, kým sa ešte otvára, znova cez widget → [onNewIntent]). Po [TAPS]
 * ťuknutiach sa na widgete prehrá GIF. Ak po jedinom ťuku [GAP_MS] nič nepríde, otvoria sa
 * budíky – rovnako ako bez easter eggu, len o chvíľu neskôr.
 */
class ClockTapActivity : Activity() {

    private val handler = Handler(Looper.getMainLooper())
    private val timeout = Runnable { settle() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        overridePendingTransition(0, 0)
        // Celoplošný priehľadný view, ktorý zachytí každý ďalší ťuk (na niektorých systémoch
        // okno bez obsahu dotyky do Activity.onTouchEvent nedoručí).
        setContentView(
            View(this).apply {
                isClickable = true
                setOnTouchListener { _, event ->
                    if (event.actionMasked == MotionEvent.ACTION_DOWN) tap()
                    true
                }
            },
        )
        if (savedInstanceState == null) tap()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        tap()
    }

    override fun onStop() {
        super.onStop()
        // Odchod inam (tlačidlo Domov, iná aplikácia): nič nedokončené nenechávať.
        // (Nie v onPause – ďalší ťuk cez widget príde ako onPause → onNewIntent → onResume.)
        if (!isFinishing) {
            handler.removeCallbacks(timeout)
            taps = 0
            finish()
        }
    }

    override fun finish() {
        super.finish()
        overridePendingTransition(0, 0)
    }

    private fun tap() {
        val now = SystemClock.uptimeMillis()
        if (now - lastTapMs > GAP_MS) taps = 0
        taps++
        lastTapMs = now
        handler.removeCallbacks(timeout)
        if (taps >= TAPS) {
            taps = 0
            HomeWidgets.playFunNow(this)
            finish()
        } else {
            handler.postDelayed(timeout, GAP_MS)
        }
    }

    /** Séria ťuknutí skončila bez easter eggu. Jediný ťuk = pôvodné správanie (budíky). */
    private fun settle() {
        val single = taps == 1
        taps = 0
        if (single) openAlarms()
        finish()
    }

    /** Budíky; ak ich systém odmietne alebo nenájde, aspoň aplikácia (nikdy pád). */
    private fun openAlarms() {
        val alarms = alarmsOrApp(this)
        try {
            startActivity(alarms)
        } catch (e: RuntimeException) {
            Log.w(TAG, "Budíky sa nepodarilo otvoriť", e)
            runCatching {
                startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(timeout)
        super.onDestroy()
    }

    companion object {
        private const val TAG = "ClockTap"

        /** Počet ťuknutí, ktoré spustia GIF. */
        const val TAPS = 6

        /** Najdlhšia pauza medzi ťuknutiami jednej série (ms). */
        const val GAP_MS = 600L

        // V pamäti procesu: ťuky prichádzajú cez onCreate aj onNewIntent.
        private var taps = 0
        private var lastTapMs = 0L

        /** Budíky (ako systémové hodiny); ak ich nič nevie zobraziť, aplikácia. */
        fun alarmsOrApp(context: Context): Intent {
            val alarms = Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return if (alarms.resolveActivity(context.packageManager) != null) alarms
            else Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
}
