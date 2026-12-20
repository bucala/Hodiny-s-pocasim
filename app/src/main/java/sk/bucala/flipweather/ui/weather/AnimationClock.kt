package sk.bucala.flipweather.ui.weather

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.delay

/**
 * Smú bežať permanentné animácie? Aktivita sem dáva „okno je viditeľné" (lifecycle ≥ STARTED):
 * pri zhasnutom displeji, zamknutí alebo odchode z aplikácie je false a všetky animačné
 * slučky sa zastavia – žiadne snímky, žiadne prebúdzanie CPU.
 */
val LocalAnimationsActive = compositionLocalOf { true }

/**
 * Plynulé hodiny v sekundách pre permanentné animácie počasia.
 * Na rozdiel od infiniteRepeatable nemajú „šev" na konci cyklu a dajú sa
 * zastaviť ([running] = false) – napr. pri vypnutom displeji.
 * Rýchlosť určuje [LocalFramePacing] (vynechané snímky = nič sa neprekreslí).
 * Hodnotu čítajte len v draw fáze (Canvas), aby sa neprekresľovala kompozícia.
 */
@Composable
fun rememberAnimationClock(running: Boolean = true): State<Float> {
    val seconds = remember { mutableFloatStateOf(0f) }
    val active = running && LocalAnimationsActive.current
    val fps = LocalFramePacing.current.ambientFps
    LaunchedEffect(active, fps) {
        if (!active) return@LaunchedEffect
        val base = seconds.floatValue
        val gate = FrameGate(fps)
        val start = withFrameNanos { it }
        gate.shouldDraw(start)
        while (true) {
            val sleep = gate.sleepMs()
            if (sleep > 0) delay(sleep)
            withFrameNanos { now ->
                if (gate.shouldDraw(now)) seconds.floatValue = base + (now - start) / 1_000_000_000f
            }
        }
    }
    return seconds
}
