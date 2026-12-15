package sk.bucala.flipweather.ui.weather

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import sk.bucala.flipweather.data.model.WeatherCondition

/**
 * Animovaná grafika počasia. Čas sa číta len v draw fáze → počas animácie
 * sa neprekresľuje kompozícia, iba Canvas.
 *
 * @param animate false = statický snímok (mini ikony v docku, šetrenie batérie).
 */
@Composable
fun WeatherHeroIcon(
    condition: WeatherCondition,
    isDay: Boolean,
    modifier: Modifier = Modifier,
    animate: Boolean = true,
    timeOffset: Float = 0f,
) {
    val clock = rememberAnimationClock(running = animate)
    Canvas(modifier) {
        drawWeather(condition, isDay, clock.value + timeOffset)
    }
}
