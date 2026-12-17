package sk.bucala.flipweather.settings

import org.junit.Assert.assertEquals
import org.junit.Test
import sk.bucala.flipweather.ui.theme.WidgetThemeMode
import sk.bucala.flipweather.ui.widget.WidgetLayout

class WidgetSettingsTest {

    @Test
    fun `round trip keeps every field`() {
        val s = WidgetSettings(
            style = WidgetStyle.FLIP,
            layout = WidgetLayout.MAX_AREA,
            theme = WidgetThemeMode.DARK,
            use24h = false,
            clockFont = ClockFont.CUSTOM,
            fontWidth = 0.66f,
            customFontPath = "/data/fonts/x.ttf",
            hourColor = 0xFF123456,
            minuteColor = 0xFFFFAD80,
            showSeparator = true,
            alignment = ClockAlignment.CENTER,
            refreshIntervalMinutes = 15,
            unlockAnimation = true,
        )
        assertEquals(s, WidgetSettings.decode(WidgetSettings.encode(s)))
    }

    @Test
    fun `defaults match the lock screen look`() {
        val d = WidgetSettings.decode(null)
        assertEquals(WidgetStyle.SIMPLE, d.style)
        assertEquals(ClockFont.LOCKSCREEN, d.clockFont)
        assertEquals(0.58f, d.fontWidth, 1e-6f)
        assertEquals(ClockAlignment.START_WITH_DATE, d.alignment)
        // Animácia pri odomknutí vyžaduje povolenie → predvolene vypnutá.
        assertEquals(false, d.unlockAnimation)
        assertEquals(WidgetSettings(), WidgetSettings.decode("{broken"))
        // Neznáme kľúče z budúcej verzie nesmú zhodiť dekódovanie.
        assertEquals(WidgetSettings(use24h = false), WidgetSettings.decode("""{"use24h":false,"futureKey":1}"""))
    }

    @Test
    fun `choosing a font resets width to its recommended value`() {
        val narrow = WidgetSettings().withFont(ClockFont.ANTON)
        assertEquals(1f, narrow.fontWidth, 1e-6f)
        assertEquals(0.58f, narrow.withFont(ClockFont.LOCKSCREEN).fontWidth, 1e-6f)
        assertEquals("/f.ttf", narrow.withFont(ClockFont.CUSTOM, "/f.ttf").customFontPath)
    }
}

class WidgetAppearanceOverrideTest {
    @Test
    fun `appearance comes from the other settings, behaviour stays`() {
        val global = WidgetSettings(refreshIntervalMinutes = 15, unlockAnimation = true)
        val own = WidgetSettings(
            style = WidgetStyle.FLIP,
            iconSet = IconSet.RETRO,
            nightMode = NightMode.DIM,
            refreshIntervalMinutes = 60,
            unlockAnimation = false,
        )
        val merged = global.withAppearanceOf(own)
        assertEquals(WidgetStyle.FLIP, merged.style)
        assertEquals(IconSet.RETRO, merged.iconSet)
        assertEquals(NightMode.DIM, merged.nightMode)
        assertEquals(15, merged.refreshIntervalMinutes)
        assertEquals(true, merged.unlockAnimation)
    }
}

class DetailWindowSettingsTest {
    @Test
    fun `detail window settings survive encoding and stay global`() {
        val s = WidgetSettings(detailBackground = 0xFFF4F4F4, detailText = 0xFF1A1A1A, detailOpacity = 0.5f, detailBlur = 0.6f)
        assertEquals(s, WidgetSettings.decode(WidgetSettings.encode(s)))
        // Vlastný vzhľad widgetu nemení okno s počasím (je spoločné).
        val merged = s.withAppearanceOf(WidgetSettings())
        assertEquals(0.6f, merged.detailBlur)
        assertEquals(0xFFF4F4F4, merged.detailBackground)
    }
}
