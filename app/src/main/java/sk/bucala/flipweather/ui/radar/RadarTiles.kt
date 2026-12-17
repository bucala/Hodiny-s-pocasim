package sk.bucala.flipweather.ui.radar

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.tan

/**
 * Výpočty dlaždíc Web Mercator (OpenStreetMap/XYZ) pre mapu radaru – čistá matematika bez
 * Androidu, testuje sa na JVM.
 */
object RadarTiles {
    const val TILE = 256

    /** Svetová pozícia v pixeloch dlaždíc pri priblížení [zoom]. */
    fun worldPx(lat: Double, lon: Double, zoom: Int): Pair<Double, Double> {
        val n = TILE * (1 shl zoom).toDouble()
        val x = (lon + 180.0) / 360.0 * n
        val latRad = Math.toRadians(lat.coerceIn(-85.05, 85.05))
        val y = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n
        return x to y
    }

    data class Tile(val x: Int, val y: Int, val zoom: Int, val left: Double, val top: Double)

    /**
     * Dlaždice, ktoré pokryjú výrez [widthPx] × [heightPx] (pixely dlaždíc) so stredom [lat]/[lon].
     * [Tile.left]/[Tile.top] sú pozície dlaždice vo výreze; x sa pri dátumovej hranici zalomí.
     */
    fun cover(lat: Double, lon: Double, zoom: Int, widthPx: Double, heightPx: Double): List<Tile> {
        val (cx, cy) = worldPx(lat, lon, zoom)
        val left = cx - widthPx / 2
        val top = cy - heightPx / 2
        val count = 1 shl zoom
        val x0 = floor(left / TILE).toInt()
        val x1 = floor((left + widthPx) / TILE).toInt()
        val y0 = floor(top / TILE).toInt().coerceAtLeast(0)
        val y1 = floor((top + heightPx) / TILE).toInt().coerceAtMost(count - 1)
        val tiles = mutableListOf<Tile>()
        for (ty in y0..y1) {
            for (tx in x0..x1) {
                val wrapped = ((tx % count) + count) % count
                tiles += Tile(wrapped, ty, zoom, tx * TILE - left, ty * TILE - top)
            }
        }
        return tiles
    }
}
