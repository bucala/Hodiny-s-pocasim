package sk.bucala.flipweather.ui.homewidget

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import sk.bucala.flipweather.homewidget.FunFrames
import sk.bucala.flipweather.settings.WidgetSettings
import kotlin.math.roundToInt

/** Čo ukázať v náhľade: krátko pri ladení polohy/veľkosti, alebo celé vystúpenie. */
enum class FunPreviewMode { PLACEMENT, FULL }

/** Požiadavka na náhľad; nové [serial] ho spustí (alebo pri ladení predĺži) znova. */
data class FunPreviewRequest(val mode: FunPreviewMode, val serial: Int)

/**
 * GIF z hodinového prekvapenia v náhľade widgetu v nastaveniach – na rovnakom mieste a v rovnakej
 * veľkosti ako na ploche ([FunAnimation.placement]). Snímky sa načítajú iba počas náhľadu.
 */
@Composable
fun FunPreviewOverlay(
    settings: WidgetSettings,
    request: FunPreviewRequest?,
    widthDp: Float,
    heightDp: Float,
    onDone: () -> Unit,
) {
    if (request == null || !settings.funAnimation) return
    val context = LocalContext.current
    var frames by remember { mutableStateOf<List<ImageBitmap>>(emptyList()) }
    LaunchedEffect(Unit) {
        frames = withContext(Dispatchers.IO) {
            val o = BitmapFactory.Options().apply { inScaled = false }
            FunFrames.ids(context).mapNotNull { BitmapFactory.decodeResource(context.resources, it, o)?.asImageBitmap() }
        }
    }
    if (frames.isEmpty()) return

    val frameMs = remember { FunFrames.frameMs(context).coerceAtLeast(16) }
    val done by rememberUpdatedState(onDone)
    var step by remember { mutableStateOf<FunAnimation.Step?>(null) }
    LaunchedEffect(request, frames) {
        val full = request.mode == FunPreviewMode.FULL
        val fadeMs = if (full) (settings.funFadeS * 1000).roundToInt() else PLACEMENT_FADE_MS
        val cycles = if (full) settings.funCycles else PLACEMENT_CYCLES
        var steps = FunAnimation.steps(frames.size, frameMs, fadeMs, cycles)
        // Ladenie posuvníkom: ak už postava stojí v náhľade, neblikať znova z priehľadnej.
        val visible = step?.let { it.alpha > 0 } == true
        if (!full && visible) steps = steps.dropWhile { it.alpha < 255 }
        for (s in steps) {
            step = s
            delay(frameMs.toLong())
        }
        step = null
        done()
    }

    val s = step ?: return
    val first = frames.first()
    val place = FunAnimation.placement(
        widthDp,
        heightDp,
        first.width / first.height.toFloat(),
        settings.funPosition,
        settings.funSize,
        widthDp * HomeWidgetSpecs.EDGE_FRACTION,
    )
    Image(
        bitmap = frames[s.frame % frames.size],
        contentDescription = null,
        alpha = s.alpha / 255f,
        contentScale = ContentScale.FillBounds,
        modifier = Modifier
            .offset(place.left.dp, place.top.dp)
            .size(place.width.dp, place.height.dp),
    )
}

private const val PLACEMENT_FADE_MS = 300
private const val PLACEMENT_CYCLES = 2
