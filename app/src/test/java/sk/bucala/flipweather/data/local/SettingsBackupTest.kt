package sk.bucala.flipweather.data.local

import org.junit.Assert.assertEquals
import org.junit.Test
import sk.bucala.flipweather.settings.ClockFont
import sk.bucala.flipweather.settings.IconSet
import sk.bucala.flipweather.settings.NightMode
import sk.bucala.flipweather.settings.WidgetSettings

class SettingsBackupTest {
    @Test
    fun `round trip`() {
        val backup = SettingsBackup(
            appVersion = "1.2.0",
            settings = WidgetSettings(iconSet = IconSet.LINE, nightMode = NightMode.RED, panelOpacity = 0.5f),
        )
        assertEquals(backup, SettingsBackup.decode(SettingsBackup.encode(backup)) { true })
    }

    @Test
    fun `missing custom font falls back to lockscreen`() {
        val backup = SettingsBackup(settings = WidgetSettings().withFont(ClockFont.CUSTOM, customPath = "/x.ttf"))
        val decoded = SettingsBackup.decode(SettingsBackup.encode(backup)) { false }
        assertEquals(ClockFont.LOCKSCREEN, decoded.settings.clockFont)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `foreign json is rejected`() {
        SettingsBackup.decode("""{"format":"other","settings":{}}""") { true }
    }

    @Test(expected = IllegalArgumentException::class)
    fun `garbage is rejected`() {
        SettingsBackup.decode("not json") { true }
    }
}
