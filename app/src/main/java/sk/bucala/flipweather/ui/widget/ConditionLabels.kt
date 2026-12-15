package sk.bucala.flipweather.ui.widget

import sk.bucala.flipweather.R
import sk.bucala.flipweather.data.model.WeatherCondition

fun WeatherCondition.labelRes(): Int = when (this) {
    WeatherCondition.CLEAR -> R.string.condition_clear
    WeatherCondition.PARTLY_CLOUDY -> R.string.condition_partly_cloudy
    WeatherCondition.CLOUDY -> R.string.condition_cloudy
    WeatherCondition.FOG -> R.string.condition_fog
    WeatherCondition.DRIZZLE -> R.string.condition_drizzle
    WeatherCondition.RAIN -> R.string.condition_rain
    WeatherCondition.THUNDERSTORM -> R.string.condition_thunderstorm
    WeatherCondition.SNOW -> R.string.condition_snow
}
