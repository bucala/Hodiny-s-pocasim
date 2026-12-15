package sk.bucala.flipweather.ui.flipclock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.width
import sk.bucala.flipweather.ui.theme.FlipCardColors
import java.time.LocalTime

/**
 * Dve samostatné karty: vľavo hodiny (HH), vpravo minúty (MM).
 * [secondsDemo] zobrazí MM:SS namiesto HH:MM – užitočné na rýchle odladenie animácie.
 */
@Composable
fun FlipClock(
    time: LocalTime,
    colors: FlipCardColors,
    cardWidth: Dp,
    modifier: Modifier = Modifier,
    use24h: Boolean = true,
    spacing: Dp = 12.dp,
    secondsDemo: Boolean = false,
) {
    val (left, right, label) = when {
        secondsDemo -> Triple(time.minute.twoDigits(), time.second.twoDigits(), null)
        use24h -> Triple(time.hour.twoDigits(), time.minute.twoDigits(), null)
        else -> {
            val h12 = (time.hour % 12).let { if (it == 0) 12 else it }
            Triple(h12.twoDigits(), time.minute.twoDigits(), if (time.hour < 12) "AM" else "PM")
        }
    }
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(spacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FlipCard(
            value = left,
            colors = colors,
            cornerLabel = label,
            modifier = Modifier.width(cardWidth).aspectRatio(FLIP_CARD_ASPECT),
        )
        FlipCard(
            value = right,
            colors = colors,
            modifier = Modifier.width(cardWidth).aspectRatio(FLIP_CARD_ASPECT),
        )
    }
}

private fun Int.twoDigits(): String = toString().padStart(2, '0')
