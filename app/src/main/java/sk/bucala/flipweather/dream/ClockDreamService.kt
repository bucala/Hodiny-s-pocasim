package sk.bucala.flipweather.dream

import android.graphics.Color
import android.service.dreams.DreamService
import android.util.Log
import android.util.SizeF
import android.view.Gravity
import android.widget.FrameLayout
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import sk.bucala.flipweather.FlipWeatherApp
import sk.bucala.flipweather.homewidget.HomeWidgetRenderer
import sk.bucala.flipweather.ui.homewidget.WidgetAppearance
import java.time.LocalDate
import java.time.LocalTime
import kotlin.random.Random

/**
 * Šetrič obrazovky (Nastavenia → Displej → Šetrič obrazovky): widget hodín a počasia na čiernom
 * pozadí, napr. na tablete v nabíjačke na nočnom stolíku. Náhrada „Always-On" – tú tretie
 * aplikácie (ani na Xiaomi) nemôžu ponúknuť. Každú minútu sa prekreslí a jemne posunie,
 * aby sa obraz nevpaľoval; v noci platí nočný režim widgetu a stlmený displej.
 */
class ClockDreamService : DreamService() {

    private var scope: CoroutineScope? = null
    private var job: Job? = null
    private lateinit var frame: FrameLayout

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isInteractive = false
        isFullscreen = true
        frame = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        setContentView(frame)
    }

    override fun onDreamingStarted() {
        super.onDreamingStarted()
        val s = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        scope = s
        job = s.launch {
            while (isActive) {
                render()
                delay(60_000L - System.currentTimeMillis() % 60_000L + 150L)
            }
        }
    }

    override fun onDreamingStopped() {
        job?.cancel()
        scope?.cancel()
        scope = null
        super.onDreamingStopped()
    }

    private suspend fun render() {
        val app = applicationContext as FlipWeatherApp
        val settings = app.container.settingsStore.settings.first().copy(homeAnimation = false)
        val snapshot = app.container.repository.snapshot.first()
        val dm = resources.displayMetrics
        val screenW = dm.widthPixels / dm.density
        val screenH = dm.heightPixels / dm.density
        val width = minOf(screenW * 0.86f, 760f)
        val height = minOf(screenH * 0.7f, width * 0.62f)
        val views = withContext(Dispatchers.Default) {
            runCatching { HomeWidgetRenderer.buildPreview(this@ClockDreamService, settings, snapshot, SizeF(width, height)) }
                .onFailure { Log.w(TAG, "Šetrič sa nepodarilo vykresliť", it) }
                .getOrNull()
        } ?: return
        val view = runCatching { views.apply(this, frame) }.getOrNull() ?: return
        // Posun o pár desiatok dp každú minútu (proti vpáleniu obrazu na OLED).
        val shift = 24 * dm.density
        val params = FrameLayout.LayoutParams((width * dm.density).toInt(), (height * dm.density).toInt(), Gravity.CENTER)
        frame.removeAllViews()
        frame.addView(view, params)
        view.translationX = Random.nextFloat() * 2 * shift - shift
        view.translationY = Random.nextFloat() * 2 * shift - shift
        val sun = WidgetAppearance.sunTimes(snapshot, LocalDate.now())
        isScreenBright = !WidgetAppearance.isNight(LocalTime.now(), sun)
    }

    private companion object {
        const val TAG = "ClockDream"
    }
}
