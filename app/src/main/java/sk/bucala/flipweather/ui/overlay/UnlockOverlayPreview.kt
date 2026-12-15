package sk.bucala.flipweather.ui.overlay

import androidx.compose.foundation.Canvas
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

/**
 * Prehrá animáciu odomknutia raz v rámci aplikácie (tlačidlo „Vyskúšať" v nastaveniach).
 * Kreslí presne tú istú scénu ako systémový overlay, ale nepotrebuje žiadne povolenie.
 */
@Composable
fun UnlockOverlayPreview(
    scene: OverlayScene,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
    duration: Float = UnlockOverlayTiming.DURATION_S,
) {
    var time by remember(scene) { mutableFloatStateOf(0f) }
    val finished by rememberUpdatedState(onFinished)
    LaunchedEffect(scene) {
        val start = withFrameNanos { it }
        while (time < duration) {
            time = withFrameNanos { (it - start) / 1_000_000_000f }
        }
        finished()
    }
    Canvas(modifier.fillMaxSize()) { drawUnlockOverlay(scene, time, duration) }
}
