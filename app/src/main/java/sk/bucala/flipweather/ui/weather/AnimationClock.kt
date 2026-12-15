package sk.bucala.flipweather.ui.weather

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos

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
 * Hodnotu čítajte len v draw fáze (Canvas), aby sa neprekresľovala kompozícia.
 */
@Composable
fun rememberAnimationClock(running: Boolean = true): State<Float> {
    val seconds = remember { mutableFloatStateOf(0f) }
    val active = running && LocalAnimationsActive.current
    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        val base = seconds.floatValue
        val start = withFrameNanos { it }
        while (true) {
            withFrameNanos { now -> seconds.floatValue = base + (now - start) / 1_000_000_000f }
        }
    }
    return seconds
}
