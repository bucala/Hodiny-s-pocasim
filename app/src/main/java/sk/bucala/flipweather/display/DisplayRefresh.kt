package sk.bucala.flipweather.display

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.hardware.display.DisplayManager
import android.os.Build
import android.view.Display
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import sk.bucala.flipweather.ui.weather.FramePacing
import sk.bucala.flipweather.ui.weather.LocalAnimationsActive
import sk.bucala.flipweather.ui.weather.LocalFramePacing
import kotlin.math.abs

/** Obnovovacie frekvencie displeja a želaná frekvencia okien aplikácie. */
object DisplayRefresh {

    /** Hlavný displej – aj zo služby (tá nemá vlastný „vizuálny" kontext). */
    fun display(context: Context): Display? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { context.display }.getOrNull()?.let { return it }
        }
        return context.getSystemService(DisplayManager::class.java)?.getDisplay(Display.DEFAULT_DISPLAY)
    }

    /** Frekvencie, ktoré displej pri aktuálnom rozlíšení podporuje (napr. 60, 90, 120). */
    fun supportedHz(context: Context): List<Float> {
        val display = display(context) ?: return emptyList()
        val current = display.mode
        return display.supportedModes
            .filter { it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight }
            .map { it.refreshRate }
            .ifEmpty { listOf(display.refreshRate) }
    }

    /**
     * Zapíše želanú frekvenciu [hz] do parametrov okna (0 = rozhoduje systém). Ak displej má
     * režim s touto frekvenciou, vyžiada si presne ten; inak iba najbližšiu (systém ju môže
     * prispôsobiť, napr. HyperOS pri pevnej frekvencii v nastaveniach displeja).
     * @return true, ak sa niečo zmenilo (okno treba aktualizovať).
     */
    fun prefer(params: WindowManager.LayoutParams, display: Display?, hz: Float): Boolean {
        val modeId = if (hz <= 0f || display == null) 0 else {
            val current = display.mode
            display.supportedModes
                .filter { it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight }
                .minByOrNull { abs(it.refreshRate - hz) }
                ?.takeIf { abs(it.refreshRate - hz) < 1.5f }
                ?.modeId ?: 0
        }
        if (params.preferredDisplayModeId == modeId && params.preferredRefreshRate == hz) return false
        params.preferredDisplayModeId = modeId
        params.preferredRefreshRate = hz
        return true
    }

    /** Uložená hodnota platná pre tento displej (inak Auto). */
    fun sanitize(context: Context, animationHz: Int): Int = FramePacing.sanitize(animationHz, supportedHz(context))
}

/**
 * Spoločné prostredie animácií v aktivite: animácie bežia iba pri viditeľnom okne a v rýchlosti
 * podľa nastavenia „Frekvencia animácií"; pri pevnej frekvencii si ju okno vyžiada aj od systému.
 */
@Composable
fun AnimationEnvironment(animationHz: Int, content: @Composable () -> Unit) {
    val view = LocalView.current
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val hz = remember(animationHz) { DisplayRefresh.sanitize(view.context, animationHz) }
    val pacing = remember(hz) { FramePacing.of(hz) }
    LaunchedEffect(pacing.windowHz) {
        val window = view.context.findActivity()?.window ?: return@LaunchedEffect
        val params = window.attributes
        if (DisplayRefresh.prefer(params, DisplayRefresh.display(view.context), pacing.windowHz)) window.attributes = params
    }
    CompositionLocalProvider(
        LocalAnimationsActive provides lifecycleState.isAtLeast(Lifecycle.State.STARTED),
        LocalFramePacing provides pacing,
        content = content,
    )
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
