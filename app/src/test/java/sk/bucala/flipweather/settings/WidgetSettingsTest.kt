package sk.bucala.flipweather.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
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

class AppOnlySettingsTest {
    @Test
    fun `settings the home widget does not use do not redraw it`() {
        val s = WidgetSettings()
        val other = s.copy(
            refreshIntervalMinutes = 15,
            unlockAnimation = true,
            detailBackground = 0xFF102030,
            detailText = 0xFFEEEEEE,
            detailOpacity = 0.3f,
            detailBlur = 0.8f,
            animationHz = 120,
        )
        assertEquals(s.widgetRelevant(), other.widgetRelevant())
        // Vzhľad widgetu sa naďalej prejaví.
        assertNotEquals(s.widgetRelevant(), s.copy(homeAnimation = true).widgetRelevant())
        assertNotEquals(s.widgetRelevant(), s.copy(clockFont = ClockFont.CUSTOM).widgetRelevant())
        assertNotEquals(s.widgetRelevant(), s.copy(use24h = !s.use24h).widgetRelevant())
    }

    @Test
    fun `animation rate survives a round trip and defaults to auto`() {
        assertEquals(0, WidgetSettings().animationHz)
        assertEquals(90, WidgetSettings.decode(WidgetSettings.encode(WidgetSettings(animationHz = 90))).animationHz)
    }

    /** Okamžitý čas je predvolene zapnutý (aj po aktualizácii zo staršej verzie) a widget neprekresľuje. */
    @Test
    fun `instant clock is on by default and does not redraw the widget`() {
        assertTrue(WidgetSettings.decode(null).instantClock)
        assertTrue(WidgetSettings.decode("""{"use24h":true}""").instantClock)
        val off = WidgetSettings().copy(instantClock = false)
        assertEquals(WidgetSettings().widgetRelevant(), off.widgetRelevant())
        assertFalse(WidgetSettings.decode(WidgetSettings.encode(off)).instantClock)
        // Spoločné správanie: vlastný vzhľad widgetu ho nemení.
        assertFalse(off.withAppearanceOf(WidgetSettings()).instantClock)
    }
}
