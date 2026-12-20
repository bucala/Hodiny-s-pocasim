package sk.bucala.flipweather.ui.overlay

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.delay
import sk.bucala.flipweather.ui.weather.FrameGate
import sk.bucala.flipweather.ui.weather.LocalFramePacing

/**
 * Prehrá animáciu odomknutia raz v rámci aplikácie (tlačidlo „Vyskúšať" v nastaveniach).
 * Kreslí presne tú istú scénu ako systémový overlay, ale nepotrebuje žiadne povolenie.
 * Ťuknutie animáciu (rovnako ako na ploche) do 0,4 s plynulo ukončí.
 */
@Composable
fun UnlockOverlayPreview(
    scene: OverlayScene,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
    duration: Float = UnlockOverlayTiming.DURATION_S,
) {
    var time by remember(scene) { mutableFloatStateOf(0f) }
    var tapAt by remember(scene) { mutableFloatStateOf(-1f) }
    val finished by rememberUpdatedState(onFinished)
    val fade = if (tapAt < 0f) 1f else UnlockOverlayTiming.tapFade(time - tapAt)
    val fps = LocalFramePacing.current.effectFps
    LaunchedEffect(scene) {
        val gate = FrameGate(fps)
        val start = withFrameNanos { it }
        gate.shouldDraw(start)
        while (time < duration && (tapAt < 0f || time - tapAt < UnlockOverlayTiming.TAP_FADE_S)) {
            val sleep = gate.sleepMs()
            if (sleep > 0) delay(sleep)
            withFrameNanos { now -> if (gate.shouldDraw(now)) time = (now - start) / 1_000_000_000f }
        }
        finished()
    }
    Canvas(
        modifier
            .fillMaxSize()
            .pointerInput(scene) { detectTapGestures { if (tapAt < 0f) tapAt = time } },
    ) { drawUnlockOverlay(scene, time, duration, alpha = fade) }
}
