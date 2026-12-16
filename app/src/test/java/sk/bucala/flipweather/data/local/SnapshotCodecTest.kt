package sk.bucala.flipweather.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import sk.bucala.flipweather.data.BRATISLAVA
import sk.bucala.flipweather.data.KOSICE
import sk.bucala.flipweather.data.model.DailyForecast
import sk.bucala.flipweather.data.model.DayDetail
import sk.bucala.flipweather.data.model.HourlyForecast
import sk.bucala.flipweather.data.model.LocationMode
import sk.bucala.flipweather.data.model.LocationSettings
import sk.bucala.flipweather.data.model.WeatherCondition
import sk.bucala.flipweather.data.model.WeatherDetails
import sk.bucala.flipweather.data.snapshot
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class SnapshotCodecTest {

    @Test
    fun `snapshot round trip`() {
        val original = snapshot(BRATISLAVA, 123L).copy(
            forecast = listOf(DailyForecast(LocalDate.of(2026, 12, 15), WeatherCondition.SNOW, -2.5, 1.0)),
        )
        assertEquals(original, SnapshotCodec.decode(SnapshotCodec.encode(original)))
    }

    @Test
    fun `snapshot round trip with details`() {
        val original = snapshot(BRATISLAVA, 123L).copy(
            details = WeatherDetails(
                pressureHpa = 1012.5,
                windDirectionDeg = 270,
                windGustsKmh = 41.0,
                hourly = listOf(HourlyForecast(LocalDateTime.of(2026, 12, 15, 14, 0), WeatherCondition.RAIN, 6.5, 70, true)),
                days = listOf(
                    DayDetail(
                        LocalDate.of(2026, 12, 15), WeatherCondition.CLOUDY, 1.0, 7.0, 40, 1.2,
                        LocalTime.of(7, 32), LocalTime.of(15, 57), 1.1,
                    ),
                ),
            ),
        )
        assertEquals(original, SnapshotCodec.decode(SnapshotCodec.encode(original)))
    }

    @Test
    fun `cache from 1_0 without details still decodes`() {
        val encoded = SnapshotCodec.encode(snapshot(BRATISLAVA, 5L))
        assertFalse(encoded.contains("details\":{"))
        assertNull(SnapshotCodec.decode(encoded)!!.details)
    }

    @Test
    fun `corrupt or missing cache decodes to null`() {
        assertNull(SnapshotCodec.decode(null))
        assertNull(SnapshotCodec.decode("{not json"))
        assertNull(SnapshotCodec.decode("""{"version":999}"""))
    }

    @Test
    fun `settings round trip and defaults`() {
        val settings = LocationSettings(LocationMode.MANUAL, KOSICE, BRATISLAVA, listOf(KOSICE, BRATISLAVA))
        assertEquals(settings, SnapshotCodec.decodeSettings(SnapshotCodec.encodeSettings(settings)))
        assertEquals(LocationSettings(), SnapshotCodec.decodeSettings(null))
        assertEquals(LocationSettings(), SnapshotCodec.decodeSettings("garbage"))
    }
}
