package sk.bucala.flipweather.ui.radar

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import sk.bucala.flipweather.ui.weather.LocalAnimationsActive
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

/** Texty radaru – Activity ich naplní z resources. */
data class RadarLabels(
    val loading: String,
    val failed: String,
    val forecast: String,
    val past: String,
    val attribution: String,
    val hint: String,
)

private sealed interface RadarState {
    data object Loading : RadarState
    data object Failed : RadarState

    /** Podklad a pre každý snímok radaru jeho dlaždice (rovnaké poradie ako [tiles]). */
    class Ready(
        val tiles: List<RadarTiles.Tile>,
        val base: List<Bitmap?>,
        val frames: List<RadarClient.Frame>,
        val radar: List<List<Bitmap?>>,
    ) : RadarState
}

/**
 * Animovaná mapa zrážok okolo [lat]/[lon]: posledná ~hodina merania (a krátka predpoveď, ak
 * je), slučka po snímkach; ťuk pozastaví / spustí.
 */
@Composable
fun RadarView(lat: Double, lon: Double, labels: RadarLabels, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp)) {
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF111111)),
        ) {
            val density = LocalDensity.current
            // Dlaždica 256 px zobrazená na 256 dp → mierka podľa hustoty.
            val widthTilePx = with(density) { maxWidth.toPx() } / density.density
            val heightTilePx = with(density) { maxHeight.toPx() } / density.density
            var state by remember { mutableStateOf<RadarState>(RadarState.Loading) }
            LaunchedEffect(lat, lon, widthTilePx.roundToInt(), heightTilePx.roundToInt()) {
                state = RadarState.Loading
                state = runCatching { load(lat, lon, widthTilePx.toDouble(), heightTilePx.toDouble()) }.getOrElse { RadarState.Failed }
            }
            when (val s = state) {
                RadarState.Loading -> Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = Color.White)
                    Text(labels.loading, color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
                }
                RadarState.Failed -> Text(
                    labels.failed,
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 14.sp,
                    modifier = Modifier.align(Alignment.Center).padding(24.dp),
                )
                is RadarState.Ready -> RadarMap(s, labels)
            }
        }
        Text(
            labels.attribution,
            color = Color.White.copy(alpha = 0.5f),
            fontSize = 10.sp,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

@Composable
private fun RadarMap(state: RadarState.Ready, labels: RadarLabels) {
    var index by remember { mutableIntStateOf((state.frames.indexOfLast { !it.forecast }).coerceAtLeast(0)) }
    var playing by remember { mutableStateOf(true) }
    val active = LocalAnimationsActive.current
    LaunchedEffect(playing, active, state) {
        if (!playing || !active || state.frames.size < 2) return@LaunchedEffect
        while (true) {
            // Na poslednom snímku chvíľu postojí, aby sa dal prečítať aktuálny stav.
            delay(if (index == state.frames.lastIndex) 1600L else 550L)
            index = (index + 1) % state.frames.size
        }
    }
    val zone = ZoneId.systemDefault()
    val time = DateTimeFormatter.ofPattern("H:mm")
    Box(Modifier.fillMaxSize().clickable { playing = !playing }) {
        Canvas(Modifier.fillMaxSize()) {
            val scale = density
            state.tiles.forEachIndexed { i, tile ->
                val dst = IntOffset((tile.left * scale).roundToInt(), (tile.top * scale).roundToInt())
                val dstSize = IntSize((RadarTiles.TILE * scale).roundToInt() + 1, (RadarTiles.TILE * scale).roundToInt() + 1)
                state.base[i]?.let {
                    drawImage(it.asImageBitmap(), srcSize = IntSize(it.width, it.height), dstOffset = dst, dstSize = dstSize)
                }
                state.radar.getOrNull(index)?.getOrNull(i)?.let {
                    drawImage(it.asImageBitmap(), srcSize = IntSize(it.width, it.height), dstOffset = dst, dstSize = dstSize, alpha = 0.85f)
                }
            }
            // Poloha: biely bod s okrajom v strede mapy.
            val c = Offset(size.width / 2, size.height / 2)
            drawCircle(Color.White.copy(alpha = 0.25f), 14.dp.toPx(), c)
            drawCircle(Color.White, 5.dp.toPx(), c)
            drawCircle(Color.Black, 5.dp.toPx(), c, style = Stroke(1.5.dp.toPx()))
        }
        val frame = state.frames.getOrNull(index)
        if (frame != null) {
            Row(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.Black.copy(alpha = 0.6f))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    Instant.ofEpochSecond(frame.timeEpochS).atZone(zone).format(time),
                    color = Color.White,
                    fontSize = 15.sp,
                )
                Text(if (frame.forecast) labels.forecast else labels.past, color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp)
            }
        }
        // Časová os: bodky snímok, aktuálny zvýraznený.
        Row(
            Modifier.align(Alignment.BottomCenter).padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            state.frames.forEachIndexed { i, f ->
                Box(
                    Modifier
                        .height(4.dp)
                        .padding(horizontal = 1.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(
                            when {
                                i == index -> Color.White
                                f.forecast -> Color.White.copy(alpha = 0.25f)
                                else -> Color.White.copy(alpha = 0.45f)
                            },
                        )
                        .padding(horizontal = 6.dp),
                )
            }
        }
        if (!playing) {
            Text(
                labels.hint,
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 12.sp,
                modifier = Modifier.align(Alignment.TopEnd).padding(14.dp),
            )
        }
    }
}

/** Stiahne zoznam snímok, podklad a dlaždice radaru (súbežne). */
private suspend fun load(lat: Double, lon: Double, widthPx: Double, heightPx: Double): RadarState = coroutineScope {
    val frames = RadarClient.frames()
    if (frames.frames.isEmpty()) return@coroutineScope RadarState.Failed
    val tiles = RadarTiles.cover(lat, lon, RadarClient.ZOOM, widthPx, heightPx)
    val base = tiles.map { async { RadarClient.bitmap(RadarClient.baseUrl(it)) } }
    val radar = frames.frames.map { frame -> tiles.map { async { RadarClient.bitmap(RadarClient.radarUrl(frames.host, frame, it)) } } }
    val radarBitmaps = radar.map { it.awaitAll() }
    if (radarBitmaps.all { list -> list.all { it == null } }) return@coroutineScope RadarState.Failed
    RadarState.Ready(tiles, base.awaitAll(), frames.frames, radarBitmaps)
}
