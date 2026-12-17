package sk.bucala.flipweather.ui.radar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RadarTilesTest {
    @Test
    fun `origin maps to world center`() {
        val (x, y) = RadarTiles.worldPx(0.0, 0.0, 1)
        assertEquals(256.0, x, 1e-6)
        assertEquals(256.0, y, 1e-6)
    }

    @Test
    fun `cover contains the center point`() {
        val tiles = RadarTiles.cover(48.15, 17.11, 7, 600.0, 400.0)
        assertTrue(tiles.isNotEmpty())
        // Stred výrezu (300, 200) leží v niektorej dlaždici.
        assertTrue(tiles.any { 300.0 in it.left..(it.left + 256) && 200.0 in it.top..(it.top + 256) })
        assertTrue(tiles.all { it.x in 0 until 128 && it.y in 0 until 128 })
    }

    @Test
    fun `tiles wrap at the date line`() {
        val tiles = RadarTiles.cover(0.0, 179.9, 3, 600.0, 256.0)
        assertTrue(tiles.any { it.x == 0 })
        assertTrue(tiles.any { it.x == 7 })
    }
}
