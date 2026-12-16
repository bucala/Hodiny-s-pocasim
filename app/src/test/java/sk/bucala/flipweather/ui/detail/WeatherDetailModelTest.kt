package sk.bucala.flipweather.ui.detail

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import sk.bucala.flipweather.data.SampleWeather
import sk.bucala.flipweather.data.model.DayDetail
import sk.bucala.flipweather.data.model.HourlyForecast
import sk.bucala.flipweather.data.model.WeatherCondition
import sk.bucala.flipweather.data.model.WeatherDetails
import java.time.LocalDate
import java.time.LocalDateTime

class WeatherDetailModelTest {

    private val today = LocalDate.of(2026, 12, 15)
    private val hourly = (0 until 40).map {
        HourlyForecast(LocalDateTime.of(2026, 12, 15, 14, 0).plusHours(it.toLong()), WeatherCondition.CLOUDY, it.toDouble())
    }
    private val days = (0 until 7).map { DayDetail(today.plusDays(it.toLong()), WeatherCondition.RAIN, it - 1.0, it + 5.0) }
    private val detailed = SampleWeather.bratislava(today = today).copy(details = WeatherDetails(hourly = hourly, days = days))

    @Test
    fun `today tab shows next 24 hours, tomorrow tab the hours of tomorrow`() {
        assertEquals(24, WeatherDetailModel.hours(detailed, DetailTab.TODAY).size)
        val tomorrow = WeatherDetailModel.hours(detailed, DetailTab.TOMORROW)
        assertEquals(24, tomorrow.size)
        assertTrue(tomorrow.all { it.time.toLocalDate() == today.plusDays(1) })
        assertEquals(today.plusDays(1), WeatherDetailModel.day(detailed, DetailTab.TOMORROW)!!.date)
        assertEquals(7, WeatherDetailModel.week(detailed).size)
    }

    @Test
    fun `old cache without details falls back to the 3 day forecast`() {
        val old = SampleWeather.bratislava(today = today)
        assertEquals(today, WeatherDetailModel.today(old))
        assertEquals(3, WeatherDetailModel.week(old).size)
        assertTrue(WeatherDetailModel.hours(old, DetailTab.TODAY).isEmpty())
        assertEquals(today.plusDays(1), WeatherDetailModel.day(old, DetailTab.TOMORROW)!!.date)
    }

    @Test
    fun `compass and chart helpers`() {
        assertEquals(0, WeatherDetailModel.compassIndex(350))
        assertEquals(5, WeatherDetailModel.compassIndex(225))
        assertEquals(2, WeatherDetailModel.compassIndex(-270))
        assertEquals(listOf(100f, 0f, 50f), WeatherDetailModel.chartY(listOf(0.0, 10.0, 5.0), 0f, 100f))
        assertEquals(listOf(50f, 50f), WeatherDetailModel.chartY(listOf(3.0, 3.0), 0f, 100f))
        val (from, to) = WeatherDetailModel.rangeFraction(days[0], days)
        assertEquals(0f, from, 1e-6f)
        assertTrue(to in 0.3f..0.5f)
    }
}
