package sk.bucala.flipweather.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import sk.bucala.flipweather.data.BRATISLAVA
import sk.bucala.flipweather.data.KOSICE
import sk.bucala.flipweather.data.model.DailyForecast
import sk.bucala.flipweather.data.model.LocationMode
import sk.bucala.flipweather.data.model.LocationSettings
import sk.bucala.flipweather.data.model.WeatherCondition
import sk.bucala.flipweather.data.snapshot
import java.time.LocalDate

class SnapshotCodecTest {

    @Test
    fun `snapshot round trip`() {
        val original = snapshot(BRATISLAVA, 123L).copy(
            forecast = listOf(DailyForecast(LocalDate.of(2026, 12, 15), WeatherCondition.SNOW, -2.5, 1.0)),
        )
        assertEquals(original, SnapshotCodec.decode(SnapshotCodec.encode(original)))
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
