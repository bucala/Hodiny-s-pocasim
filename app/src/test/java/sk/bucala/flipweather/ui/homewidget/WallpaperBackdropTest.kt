package sk.bucala.flipweather.ui.homewidget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import sk.bucala.flipweather.settings.ClockAlignment
import sk.bucala.flipweather.ui.widget.WidgetLayout

class WallpaperBackdropTest {

    private val sky = Backdrop.of(0xFFDCE3EA.toInt())
    private val snow = Backdrop.of(0xFFF7F8FA.toInt())
    private val stone = Backdrop.of(0xFF3A4654.toInt())
    private val night = Backdrop.of(0xFF0B1630.toInt())
    private val mid = Backdrop.of(0xFF808080.toInt())

    private fun contrast(color: Int, b: Backdrop) = ColorMath.contrast(ColorMath.luminance(color), b.luminance)

    @Test
    fun `luminance and contrast follow WCAG`() {
        assertEquals(1f, ColorMath.luminance(0xFFFFFFFF.toInt()), 1e-4f)
        assertEquals(0f, ColorMath.luminance(0xFF000000.toInt()), 1e-4f)
        assertEquals(21f, ColorMath.contrast(1f, 0f), 1e-3f)
        assertEquals(0.2159f, ColorMath.luminance(0xFF808080.toInt()), 1e-3f)
    }

    @Test
    fun `dark text on a light sky, light text on stone and at night`() {
        assertTrue(Ink.on(sky).dark)
        assertTrue(Ink.on(snow).dark)
        assertFalse(Ink.on(stone).dark)
        assertFalse(Ink.on(night).dark)
        // Stredná sivá: biele písmo s tieňom ostáva (tmavé nie je zreteľne lepšie).
        assertFalse(Ink.on(mid).dark)
        assertFalse(Ink.on(Backdrop.UNKNOWN).dark)
    }

    @Test
    fun `glass panel over the wallpaper changes the backdrop`() {
        // Tmavá doska (60 %) nad svetlou oblohou → biele písmo.
        assertFalse(Ink.on(sky.under(0x99202226.toInt())).dark)
        // Jemné biele sklo nad oblohou ostane svetlé.
        assertTrue(Ink.on(sky.under(0x40FFFFFF)).dark)
    }

    @Test
    fun `clock colors keep their hue but become readable`() {
        val white = 0xFFFFFFFF.toInt()
        val peach = 0xFFFFAD80.toInt()
        // Na tmavom kameni ostanú, ako sú.
        assertEquals(white, ClockTones.readable(white, stone))
        assertEquals(peach, ClockTones.readable(peach, stone))
        // Na svetlej oblohe stmavnú s kontrastom aspoň 3:1.
        for (c in listOf(white, peach, 0xFF8AB4F8.toInt(), 0xFFFFF59D.toInt())) {
            val out = ClockTones.readable(c, sky)
            assertTrue("${Integer.toHexString(out)} on sky", contrast(out, sky) >= ClockTones.MIN_CONTRAST)
        }
        // Odtieň broskyňovej ostal (oranžová, nie sivá).
        val (h, s, _) = ColorMath.toHsl(ClockTones.readable(peach, sky))
        val (h0, _, _) = ColorMath.toHsl(peach)
        assertEquals(h0, h, 2f)
        assertTrue(s > 0.5f)
        // Tmavá farba na tmavom pozadí zosvetlie.
        val navy = ClockTones.readable(0xFF1A237E.toInt(), night)
        assertTrue(contrast(navy, night) >= ClockTones.MIN_CONTRAST)
        // Priehľadnosť ostáva.
        assertEquals(0x80, ClockTones.readable(0x80FFFFFF.toInt(), sky) ushr 24)
    }

    @Test
    fun `shadow flips under dark digits`() {
        assertEquals(ClockTones.DARK_SHADOW, ClockTones.shadowFor(0xFFFFFFFF.toInt()))
        assertEquals(ClockTones.LIGHT_SHADOW, ClockTones.shadowFor(0xFF1B1E23.toInt()))
    }

    @Test
    fun `hsl round trip`() {
        for (c in listOf(0xFFFFAD80.toInt(), 0xFF3A4654.toInt(), 0xFF8AB4F8.toInt(), 0xFF00FF00.toInt(), 0xFF777777.toInt())) {
            val (h, s, l) = ColorMath.toHsl(c)
            val back = ColorMath.fromHsl(h, s, l)
            for (shift in listOf(16, 8, 0)) {
                assertEquals((c shr shift and 0xFF).toFloat(), (back shr shift and 0xFF).toFloat(), 1f)
            }
        }
    }

    @Test
    fun `center crop maps the screen onto the wallpaper`() {
        // Tapeta na šírku 2000×1000, displej na výšku 1000×2000: viditeľný je stredný pás 500 px.
        val r = WallpaperSampling.screenToWallpaper(0f, 0f, 1000f, 2000f, 1000f, 2000f, 2000f, 1000f)
        assertEquals(750f, r[0], 0.5f)
        assertEquals(0f, r[1], 0.5f)
        assertEquals(1250f, r[2], 0.5f)
        assertEquals(1000f, r[3], 0.5f)
        // Rovnaký pomer strán: 1:1 so zmenou mierky.
        val s = WallpaperSampling.screenToWallpaper(100f, 200f, 300f, 400f, 1000f, 2000f, 500f, 1000f)
        assertEquals(listOf(50f, 100f, 150f, 200f), s.toList())
        // Po otočení (displej na šírku) pod rovnakým miestom obrazovky leží iná časť tapety.
        val portrait = WallpaperSampling.screenToWallpaper(0f, 0f, 400f, 300f, 1600f, 2560f, 2560f, 2560f)
        val landscape = WallpaperSampling.screenToWallpaper(0f, 0f, 400f, 300f, 2560f, 1600f, 2560f, 2560f)
        assertTrue(portrait[0] != landscape[0] || portrait[1] != landscape[1])
    }

    @Test
    fun `average reads only the requested part of the wallpaper`() {
        // Hore svetlá obloha, dole tmavé hory.
        val w = 40
        val h = 40
        val pixels = IntArray(w * h) { i -> if (i / w < 20) 0xFFDCE3EA.toInt() else 0xFF3A2E2A.toInt() }
        val top = WallpaperSampling.average(pixels, w, h, 0, 0, w, 20)
        val bottom = WallpaperSampling.average(pixels, w, h, 0, 20, w, 40)
        assertTrue(Ink.on(top).dark)
        assertFalse(Ink.on(bottom).dark)
        assertEquals(sky.luminance, top.luminance, 1e-3f)
        // Krok vzorkovania nemení výsledok rovnomerných plôch.
        assertEquals(top.luminance, WallpaperSampling.average(pixels, w, h, 0, 0, w, 20, step = 3).luminance, 1e-3f)
        assertEquals(1, WallpaperSampling.stepFor(50, 50))
        assertTrue(WallpaperSampling.stepFor(1000, 1000) > 1)
    }

    @Test
    fun `clock and extras areas of the simple design`() {
        val anton = FontMetricsEm(pairWidth = 0.98f, separatorWidth = 0.25f, capHeight = 0.871f, ascent = 1.177f, descent = 0.329f, dateColumnWidth = 2.6f)
        val d = 2.75f
        val w = 340f * d
        val h = 276f * d
        val spec = HomeWidgetSpecs.simple(w, h, WidgetLayout.MAX_AREA, ClockAlignment.START_WITH_DATE, false, 0.58f, anton, canCrop = true, minTextPx = 11f * d)
        val areas = spec.areas(w, h)
        val extras = areas.extras!!
        assertTrue(areas.clock.top < areas.clock.bottom)
        assertEquals(areas.clock.bottom, extras.top, 1e-3f)
        assertTrue(extras.bottom <= 1f)
        // Iba hodiny: doplnky nie sú.
        val only = HomeWidgetSpecs.simple(w, h, WidgetLayout.MAX_AREA, ClockAlignment.START, false, 0.58f, anton, canCrop = true, content = WidgetContent.CLOCK_ONLY)
        assertEquals(null, only.areas(w, h).extras)
        // Tablet na šírku: hodiny vľavo, doplnky vpravo.
        val tw = 900f * d
        val th = 450f * d
        val row = HomeWidgetSpecs.simple(
            tw, th, WidgetLayout.MAX_AREA, ClockAlignment.START, false, 0.58f, anton, canCrop = true, minTextPx = 12f * d,
            content = WidgetContent.auto(WidgetLayout.MAX_AREA), arrangement = WidgetArrangement.ROW, tablet = true,
        ).areas(tw, th)
        assertTrue(row.clock.right <= row.extras!!.left)
    }

    @Test
    fun `flip areas cover the glass and the dock`() {
        val digits = FontMetricsEm(pairWidth = 0.96f, separatorWidth = 0.22f, capHeight = 0.711f, ascent = 0.928f, descent = 0.244f)
        val d = 2.75f
        val w = 340f * d
        val h = 276f * d
        val col = HomeWidgetSpecs.flip(w, h, WidgetLayout.MAX_AREA, digits).areas(w, h)
        assertTrue(col.clock.top < col.clock.bottom)
        // Dock je pod doskou.
        assertTrue(col.extras!!.top >= col.clock.bottom - 1e-3f)
        assertTrue(col.extras!!.bottom <= 1f)
        // Tablet: dock vpravo od dosky.
        val tw = 900f * d
        val th = 400f * d
        val row = HomeWidgetSpecs.flip(tw, th, WidgetLayout.MAX_AREA, digits, arrangement = WidgetArrangement.ROW).areas(tw, th)
        assertTrue(row.clock.right <= row.extras!!.left + 1e-3f)
    }

    @Test
    fun `sample reads the wallpaper behind one part of the widget`() {
        // Tapeta 100×200: horná polovica svetlá obloha, dolná tmavý kopec. Obrazovka 1000×2000 (bez orezania).
        val pixels = IntArray(100 * 200) { i -> if (i / 100 < 100) 0xFFDCE3EA.toInt() else 0xFF1E3A1E.toInt() }
        val widget = ScreenRect(100f, 800f, 900f, 1200f)
        val top = WallpaperSampling.sample(pixels, 100, 200, widget, 1000f, 2000f, Area(0f, 0f, 1f, 0.5f))
        val bottom = WallpaperSampling.sample(pixels, 100, 200, widget, 1000f, 2000f, Area(0f, 0.5f, 1f, 1f))
        assertTrue(Ink.on(top).dark)
        assertFalse(Ink.on(bottom).dark)
        // Oblasť mimo obrázka sa oreže na aspoň 1×1 pixel.
        val r = WallpaperSampling.region(ScreenRect(-50f, -50f, 0f, 0f), 1000f, 2000f, 100, 200, Area.WHOLE)
        assertTrue(r[2] > r[0] && r[3] > r[1])
    }

    @Test
    fun `placement guess, rotation and resize`() {
        val g = WidgetPlacementMath.guess(1080f, 2400f, 1000f, 600f)
        assertEquals(40f, g.left, 1e-3f)
        assertEquals(2400f * WidgetPlacementMath.GUESS_TOP, g.top, 1e-3f)
        // Naučené na výšku vľavo hore → na šírku tiež vľavo hore (pomerne).
        val portrait = ScreenRect(0f, 200f, 800f, 700f)
        val land = WidgetPlacementMath.rotated(portrait, 1600f, 2560f, 2560f, 1600f, 1200f, 500f)
        assertTrue(land.left < 2560f / 2f)
        assertTrue(land.top >= 0f && land.bottom <= 1600f)
        assertEquals(1200f, land.width, 1e-3f)
        // Iná veľkosť (zmenený widget): ľavý horný roh ostáva.
        val resized = WidgetPlacementMath.resized(portrait, 1600f, 2560f, 1200f, 900f)
        assertEquals(0f, resized.left, 1e-3f)
        assertEquals(200f, resized.top, 1e-3f)
        assertEquals(1200f, resized.width, 1e-3f)
        // Takmer rovnaká veľkosť: naučený obdĺžnik presne.
        assertEquals(portrait, WidgetPlacementMath.resized(portrait, 1600f, 2560f, 810f, 495f))
        // Posun o pár pixelov nie je presun widgetu.
        assertFalse(WidgetPlacementMath.moved(portrait, ScreenRect(3f, 202f, 803f, 702f), 1600f, 2560f))
        assertTrue(WidgetPlacementMath.moved(portrait, ScreenRect(400f, 200f, 1200f, 700f), 1600f, 2560f))
        assertTrue(WidgetPlacementMath.moved(null, portrait, 1600f, 2560f))
    }

    @Test
    fun `glass gradient mixes into one color and clock follows the text direction`() {
        assertEquals(0x4DFFFFFF, ColorMath.mix(listOf(0x66FFFFFF, 0x33FFFFFF)))
        // Stredne svetlé pozadie: texty ostávajú biele → hodiny sa zosvetlia, nie stmavnú.
        val dusk = Backdrop.of(0xFF707880.toInt())
        assertFalse(dusk.light)
        val peach = ClockTones.readable(0xFFC0703F.toInt(), dusk)
        assertTrue(ColorMath.luminance(peach) > ColorMath.luminance(0xFFC0703F.toInt()))
    }
}
