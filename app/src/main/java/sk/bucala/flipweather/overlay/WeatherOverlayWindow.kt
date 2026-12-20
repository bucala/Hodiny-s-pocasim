package sk.bucala.flipweather.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.hardware.input.InputManager
import android.os.Build
import android.util.Log
import android.view.Choreographer
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import sk.bucala.flipweather.display.DisplayRefresh
import sk.bucala.flipweather.ui.overlay.OverlayScene
import sk.bucala.flipweather.ui.weather.FrameGate
import sk.bucala.flipweather.ui.weather.FramePacing
import sk.bucala.flipweather.ui.overlay.UnlockOverlayTiming
import sk.bucala.flipweather.ui.overlay.drawUnlockOverlay
import android.graphics.Canvas as AndroidCanvas
import androidx.compose.ui.graphics.Canvas as ComposeCanvas

/**
 * Fullscreen okno nad všetkými aplikáciami, ktoré prehrá animáciu a samo sa odstráni.
 *
 * Okno je dotykovo priepustné (FLAG_NOT_TOUCHABLE + FLAG_NOT_FOCUSABLE): ikony pod ním sa
 * dajú ovládať hneď. Od Androidu 12 systém blokuje dotyky prechádzajúce cez cudzie okná,
 * ktoré sú „príliš nepriehľadné" – okno má preto alpha ≤ maximumObscuringOpacityForTouch (0.8).
 *
 * Prvé ťuknutie kamkoľvek (napr. na ikonu aplikácie) prejde do aplikácie pod oknom a animácia
 * do 0,4 s plynulo zmizne. Ťuknutie zachytí neviditeľné okno 1 × 1 px s FLAG_WATCH_OUTSIDE_TOUCH:
 * dostane iba ACTION_OUTSIDE (bez súradníc), samotný dotyk sa ničím nezdrží ani nezablokuje.
 */
class WeatherOverlayWindow(private val context: Context) {

    private val windowManager = context.getSystemService(WindowManager::class.java)!!
    private var view: View? = null
    private var touchSensor: View? = null

    val isShowing: Boolean get() = view != null

    /** @param animationHz nastavenie „Frekvencia animácií" (0 = Auto: plná frekvencia displeja). */
    fun show(scene: OverlayScene, animationHz: Int = FramePacing.AUTO, onGone: () -> Unit) {
        dismiss()
        val pacing = FramePacing.of(DisplayRefresh.sanitize(context, animationHz))
        val overlay = WeatherOverlayView(context, scene, pacing.effectFps) {
            dismiss()
            onGone()
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        ).apply {
            title = "WeatherUnlockOverlay"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                fitInsetsTypes = 0
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val max = context.getSystemService(InputManager::class.java)?.maximumObscuringOpacityForTouch ?: 0.8f
                alpha = max.coerceAtMost(0.8f)
            }
            // Pevná frekvencia z nastavení (Auto = rozhoduje systém).
            DisplayRefresh.prefer(this, DisplayRefresh.display(context), pacing.windowHz)
        }
        try {
            windowManager.addView(overlay, params)
            view = overlay
        } catch (e: RuntimeException) {
            // Chýbajúce povolenie / okno odmietnuté systémom – animáciu jednoducho vynecháme.
            Log.w(TAG, "Overlay sa nepodarilo zobraziť", e)
            onGone()
            return
        }
        addTouchSensor { overlay.fadeOutQuickly() }
    }

    /** Okno 1 × 1 px v rohu: každý dotyk mimo neho príde ako ACTION_OUTSIDE a nič neblokuje. */
    private fun addTouchSensor(onTap: () -> Unit) {
        val sensor = OutsideTouchView(context, onTap)
        val params = WindowManager.LayoutParams(
            1,
            1,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSPARENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = -1
            y = -1
            title = "WeatherUnlockOverlayTouch"
        }
        try {
            windowManager.addView(sensor, params)
            touchSensor = sensor
        } catch (e: RuntimeException) {
            Log.w(TAG, "Snímač ťuknutia sa nepodarilo pridať", e)
        }
    }

    fun dismiss() {
        touchSensor?.let { runCatching { windowManager.removeViewImmediate(it) } }
        touchSensor = null
        val current = view ?: return
        view = null
        runCatching { windowManager.removeViewImmediate(current) }
    }

    private companion object {
        const val TAG = "WeatherOverlay"
    }
}

/**
 * View, ktorý vykreslí scénu z Compose `DrawScope` priamo do hardvérového Canvasu okna
 * (bez Compose runtime, Lifecycle ani SavedState – v službe ich netreba). Snímky sa plánujú
 * cez [Choreographer] najviac [fps]-krát za sekundu (vynechaný vsync nič neprekreslí).
 */
@SuppressLint("ViewConstructor")
private class WeatherOverlayView(
    context: Context,
    private val scene: OverlayScene,
    fps: Float,
    private val onFinished: () -> Unit,
) : View(context) {

    private val gate = FrameGate(fps)
    private val choreographer = Choreographer.getInstance()
    private val nextFrame = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (finished || !isAttachedToWindow) return
            if (gate.shouldDraw(frameTimeNanos)) invalidate() else choreographer.postFrameCallback(this)
        }
    }
    private val drawScope = CanvasDrawScope()
    private val density = Density(context.resources.displayMetrics.density, context.resources.configuration.fontScale)
    private var startNs = -1L
    private var tapNs = -1L
    private var finished = false

    /** Prvé ťuknutie: animácia do 0,4 s plynulo zmizne. */
    fun fadeOutQuickly() {
        if (tapNs < 0) tapNs = System.nanoTime()
    }

    override fun onDetachedFromWindow() {
        choreographer.removeFrameCallback(nextFrame)
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: AndroidCanvas) {
        val now = System.nanoTime()
        if (startNs < 0) startNs = now
        val t = (now - startNs) / 1_000_000_000f
        val tapFade = if (tapNs < 0) 1f else UnlockOverlayTiming.tapFade((now - tapNs) / 1_000_000_000f)
        if (tapFade > 0f) {
            drawScope.draw(density, LayoutDirection.Ltr, ComposeCanvas(canvas), Size(width.toFloat(), height.toFloat())) {
                drawUnlockOverlay(scene, t, alpha = tapFade)
            }
        }
        if (t < UnlockOverlayTiming.DURATION_S && tapFade > 0f) {
            // Vždy najviac jedno čakajúce volanie (aj keď systém prekreslí view sám).
            choreographer.removeFrameCallback(nextFrame)
            val sleep = gate.sleepMs()
            if (sleep > 0) choreographer.postFrameCallbackDelayed(nextFrame, sleep) else choreographer.postFrameCallback(nextFrame)
        } else if (!finished) {
            finished = true
            post(onFinished)
        }
    }
}

@SuppressLint("ViewConstructor")
private class OutsideTouchView(context: Context, private val onOutsideTouch: () -> Unit) : View(context) {
    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_OUTSIDE) onOutsideTouch()
        return false
    }
}
