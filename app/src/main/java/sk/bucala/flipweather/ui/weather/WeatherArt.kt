package sk.bucala.flipweather.ui.weather

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import sk.bucala.flipweather.data.model.WeatherCondition
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * Procedurálna „3D" grafika počasia kreslená do štvorca [size].
 * Všetko je vektorové, takže ikona sa ostro škáluje od mini ikony v docku
 * až po veľký oblak v režime Max Area. [t] = čas v sekundách.
 *
 * [loopPeriod] > 0 zaokrúhli všetky frekvencie tak, aby sa animácia presne opakovala
 * každých [loopPeriod] sekúnd – pre sadu snímok widgetu na ploche (ViewFlipper).
 */
fun DrawScope.drawWeather(condition: WeatherCondition, isDay: Boolean, t: Float, loopPeriod: Float = 0f) {
    val m = Motion(t, loopPeriod)
    drawWeather(condition, isDay, m)
}

/**
 * Čas animácie. Bez slučky vracia pôvodné frekvencie; so slučkou ich zaokrúhli na celé
 * násobky periódy (sínusy, rotácia lúčov aj padanie kvapiek), takže snímok t = 0 a t = perióda sú zhodné.
 */
private class Motion(val t: Float, val period: Float) {
    private val looped = period > 0f

    /** sin(t·ω + phase) pre uhlovú frekvenciu [omega] (rad/s). */
    fun sin(omega: Float, phase: Float = 0f): Float = kotlin.math.sin(t * angular(omega) + phase)

    /** Fáza 0–1 periodického pohybu s [rate] cyklami za sekundu (padanie, blesky). */
    fun cycle(rate: Float, offset: Float = 0f): Float = frac(t * cycles(rate) + offset)

    /**
     * Uhol rotácie v stupňoch pri [degPerS]. V slučke sa lúče namiesto stáleho otáčania jemne
     * pohojdávajú tam a späť (rovnaká max. rýchlosť) – lúče majú rôzne dĺžky aj fázy pulzu,
     * takže by sa po otočení o čokoľvek menej ako 360° nezhodovali.
     */
    fun rotation(degPerS: Float): Float {
        if (!looped) return t * degPerS
        return degPerS * period / TWO_PI * kotlin.math.sin(TWO_PI * t / period)
    }

    /** Posun času (napr. druhý oblak) – v slučke ako fázový posun, nie zmena frekvencie. */
    fun shifted(dt: Float) = Motion(t + dt, period)

    private fun angular(omega: Float): Float {
        if (!looped) return omega
        val k = maxOf(1f, kotlin.math.round(omega * period / TWO_PI))
        return k * TWO_PI / period
    }

    private fun cycles(rate: Float): Float {
        if (!looped) return rate
        return maxOf(1f, kotlin.math.round(rate * period)) / period
    }

    private companion object {
        const val TWO_PI = (2 * PI).toFloat()
    }
}

private fun DrawScope.drawWeather(condition: WeatherCondition, isDay: Boolean, t: Motion) {
    val s = size.minDimension
    when (condition) {
        WeatherCondition.CLEAR ->
            if (isDay) drawSun(center, s * 0.24f, t) else drawMoon(center, s * 0.22f, t)

        WeatherCondition.PARTLY_CLOUDY -> {
            val c = Offset(center.x - s * 0.13f, center.y - s * 0.12f)
            if (isDay) drawSun(c, s * 0.19f, t) else drawMoon(c, s * 0.17f, t)
            drawCloud(Offset(center.x + s * 0.06f, center.y + s * 0.08f), s * 0.62f, t, CloudTone.WHITE)
        }

        WeatherCondition.CLOUDY -> {
            drawCloud(Offset(center.x - s * 0.12f, center.y - s * 0.08f), s * 0.5f, t.shifted(3f), CloudTone.GREY)
            drawCloud(Offset(center.x + s * 0.05f, center.y + s * 0.06f), s * 0.66f, t, CloudTone.WHITE)
        }

        WeatherCondition.FOG -> {
            drawCloud(Offset(center.x, center.y - s * 0.08f), s * 0.62f, t, CloudTone.GREY)
            drawFogBands(s, t)
        }

        WeatherCondition.DRIZZLE -> {
            val cloud = drawCloud(Offset(center.x, center.y - s * 0.1f), s * 0.66f, t, CloudTone.GREY)
            drawRain(cloud, s, t, drops = 6, lengthFactor = 0.05f, speed = 0.9f)
        }

        WeatherCondition.RAIN -> {
            val cloud = drawCloud(Offset(center.x, center.y - s * 0.1f), s * 0.7f, t, CloudTone.DARK)
            drawRain(cloud, s, t, drops = 10, lengthFactor = 0.09f, speed = 1.4f)
        }

        WeatherCondition.THUNDERSTORM -> {
            val cloud = drawCloud(Offset(center.x, center.y - s * 0.1f), s * 0.72f, t, CloudTone.STORM)
            drawRain(cloud, s, t, drops = 9, lengthFactor = 0.09f, speed = 1.6f)
            drawLightning(cloud, s, t)
        }

        WeatherCondition.SNOW -> {
            val cloud = drawCloud(Offset(center.x, center.y - s * 0.1f), s * 0.68f, t, CloudTone.WHITE)
            drawSnow(cloud, s, t)
        }
    }
}

// ---------------------------------------------------------------- slnko / mesiac

private fun DrawScope.drawSun(c: Offset, r: Float, t: Motion) {
    val pulse = 1f + 0.06f * t.sin(1.6f)
    // Žiara
    drawCircle(
        Brush.radialGradient(
            listOf(Color(0x88FFD54F), Color(0x33FFB300), Color.Transparent),
            center = c,
            radius = r * 2.3f * pulse,
        ),
        radius = r * 2.3f * pulse,
        center = c,
    )
    // Pomaly rotujúce lúče s pulzujúcou dĺžkou
    rotate(degrees = t.rotation(8f), pivot = c) {
        val rays = 12
        for (i in 0 until rays) {
            val a = (i * 2 * PI / rays).toFloat()
            val len = r * (if (i % 2 == 0) 0.62f else 0.42f) * (1f + 0.12f * t.sin(2.2f, i.toFloat()))
            val start = Offset(c.x + cos(a) * r * 1.18f, c.y + sin(a) * r * 1.18f)
            val end = Offset(c.x + cos(a) * (r * 1.18f + len), c.y + sin(a) * (r * 1.18f + len))
            drawLine(
                Brush.linearGradient(listOf(Color(0xCCFFD54F), Color(0x00FFC107)), start, end),
                start,
                end,
                strokeWidth = r * 0.13f,
                cap = StrokeCap.Round,
            )
        }
    }
    // Disk s radiálnym 3D tieňovaním
    drawCircle(
        Brush.radialGradient(
            listOf(Color(0xFFFFFBE0), Color(0xFFFFD54F), Color(0xFFFFA000)),
            center = Offset(c.x - r * 0.3f, c.y - r * 0.3f),
            radius = r * 1.5f,
        ),
        radius = r,
        center = c,
    )
}

private fun DrawScope.drawMoon(c: Offset, r: Float, t: Motion) {
    drawCircle(
        Brush.radialGradient(listOf(Color(0x55B3C7FF), Color.Transparent), center = c, radius = r * 2f),
        radius = r * 2f,
        center = c,
    )
    val disc = Path().apply { addOval(Rect(c, r)) }
    val cut = Path().apply { addOval(Rect(Offset(c.x + r * 0.55f, c.y - r * 0.35f), r * 0.95f)) }
    val crescent = Path().apply { op(disc, cut, PathOperation.Difference) }
    drawPath(
        crescent,
        Brush.radialGradient(
            listOf(Color(0xFFFFFFF4), Color(0xFFE8E4C9), Color(0xFFBDB89A)),
            center = Offset(c.x - r * 0.4f, c.y - r * 0.2f),
            radius = r * 1.6f,
        ),
    )
    // Jemné trblietanie hviezdy
    val twinkle = 0.5f + 0.5f * t.sin(2.5f)
    drawCircle(Color.White.copy(alpha = 0.4f + 0.5f * twinkle), r * 0.07f, Offset(c.x + r * 1.3f, c.y + r * 0.6f))
}

// ---------------------------------------------------------------- oblaky

private enum class CloudTone(val top: Color, val bottom: Color, val shadow: Color) {
    WHITE(Color(0xFFFFFFFF), Color(0xFFC9D3DF), Color(0x33203040)),
    GREY(Color(0xFFE9EDF2), Color(0xFF98A4B3), Color(0x40203040)),
    DARK(Color(0xFFC3CAD4), Color(0xFF5E6878), Color(0x55101820)),
    STORM(Color(0xFF8E96A3), Color(0xFF2F3540), Color(0x66000000)),
}

/**
 * Nakreslí jemne sa vznášajúci oblak so stredom [c] a šírkou [w].
 * Vracia jeho hranice (po posune) – z dolnej hrany padajú kvapky/vločky.
 */
private fun DrawScope.drawCloud(c: Offset, w: Float, t: Motion, tone: CloudTone): Rect {
    val drift = Offset(t.sin(0.45f) * w * 0.035f, t.sin(0.7f) * w * 0.015f)
    val breathe = 1f + 0.018f * t.sin(0.9f)
    val h = w * 0.58f
    val origin = c + drift
    val bounds = Rect(origin.x - w / 2f, origin.y - h / 2f, origin.x + w / 2f, origin.y + h / 2f)
    val path = cloudPath(bounds)

    scale(breathe, pivot = origin) {
        // Kontaktný tieň pod oblakom (dojem hĺbky)
        translate(top = h * 0.07f) { drawPath(path, tone.shadow) }
        drawPath(path, Brush.verticalGradient(listOf(tone.top, tone.bottom), bounds.top, bounds.bottom))
        // Odlesk na hornej „kope"
        drawCircle(
            Brush.radialGradient(
                listOf(Color.White.copy(alpha = 0.55f), Color.Transparent),
                center = Offset(bounds.left + w * 0.55f, bounds.top + h * 0.28f),
                radius = w * 0.3f,
            ),
            radius = w * 0.3f,
            center = Offset(bounds.left + w * 0.55f, bounds.top + h * 0.28f),
        )
    }
    return bounds
}

/** Zjednotenie oválov s rovnakým smerom vinutia = jeden mäkký oblak. */
private fun cloudPath(b: Rect): Path {
    val w = b.width
    val h = b.height
    return Path().apply {
        addRoundRect(
            androidx.compose.ui.geometry.RoundRect(
                Rect(b.left + w * 0.04f, b.top + h * 0.48f, b.right - w * 0.04f, b.bottom),
                androidx.compose.ui.geometry.CornerRadius(h * 0.26f),
            ),
        )
        addOval(Rect(Offset(b.left + w * 0.27f, b.top + h * 0.62f), h * 0.3f))
        addOval(Rect(Offset(b.left + w * 0.52f, b.top + h * 0.42f), h * 0.42f))
        addOval(Rect(Offset(b.left + w * 0.76f, b.top + h * 0.64f), h * 0.28f))
    }
}

// ---------------------------------------------------------------- zrážky

private fun frac(x: Float) = x - floor(x)

/** Deterministický pseudo-náhodný šum 0..1 pre index i. */
private fun hash(i: Int): Float = frac(sin(i * 12.9898f) * 43758.547f)

private fun DrawScope.drawRain(cloud: Rect, s: Float, t: Motion, drops: Int, lengthFactor: Float, speed: Float) {
    val fall = s * 0.36f
    val len = s * lengthFactor
    for (i in 0 until drops) {
        val x0 = cloud.left + cloud.width * (0.18f + 0.64f * (i + 0.5f) / drops) + (hash(i) - 0.5f) * s * 0.03f
        val phase = t.cycle(speed, hash(i + 31))
        val y = cloud.bottom - s * 0.03f + phase * fall
        val slant = len * 0.25f
        val alpha = (1f - phase) * 0.9f
        drawLine(
            Brush.linearGradient(
                listOf(Color(0x00B3E5FC), Color(0xFF81D4FA).copy(alpha = alpha)),
                Offset(x0 + slant, y),
                Offset(x0, y + len),
            ),
            Offset(x0 + slant, y),
            Offset(x0 - phase * s * 0.02f, y + len),
            strokeWidth = s * 0.016f,
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawSnow(cloud: Rect, s: Float, t: Motion) {
    val flakes = 9
    val fall = s * 0.38f
    for (i in 0 until flakes) {
        val phase = t.cycle(0.35f, hash(i + 7))
        val x = cloud.left + cloud.width * (0.15f + 0.7f * hash(i + 3)) + t.sin(1.3f, i.toFloat()) * s * 0.025f
        val y = cloud.bottom - s * 0.02f + phase * fall
        val r = s * (0.012f + 0.014f * hash(i + 11))
        val alpha = if (phase < 0.8f) 1f else (1f - phase) / 0.2f
        drawCircle(
            Brush.radialGradient(
                listOf(Color.White.copy(alpha = alpha), Color(0x00FFFFFF)),
                center = Offset(x, y),
                radius = r * 1.6f,
            ),
            radius = r * 1.6f,
            center = Offset(x, y),
        )
    }
}

private fun DrawScope.drawLightning(cloud: Rect, s: Float, t: Motion) {
    // Dva rýchle záblesky každých ~3.4 s
    val cycle = t.cycle(1f / 3.4f)
    val on = cycle < 0.035f || (cycle > 0.07f && cycle < 0.1f)
    if (!on) return
    val x = cloud.center.x - s * 0.02f
    val y = cloud.bottom - s * 0.05f
    val bolt = Path().apply {
        moveTo(x + s * 0.03f, y)
        lineTo(x - s * 0.05f, y + s * 0.16f)
        lineTo(x + s * 0.01f, y + s * 0.16f)
        lineTo(x - s * 0.04f, y + s * 0.32f)
        lineTo(x + s * 0.09f, y + s * 0.11f)
        lineTo(x + s * 0.03f, y + s * 0.11f)
        lineTo(x + s * 0.08f, y)
        close()
    }
    drawCircle(
        Brush.radialGradient(listOf(Color(0x66FFF59D), Color.Transparent), Offset(x, y + s * 0.15f), s * 0.35f),
        radius = s * 0.35f,
        center = Offset(x, y + s * 0.15f),
    )
    drawPath(bolt, Brush.verticalGradient(listOf(Color(0xFFFFFDE7), Color(0xFFFFD54F)), y, y + s * 0.32f))
}

private fun DrawScope.drawFogBands(s: Float, t: Motion) {
    for (i in 0 until 3) {
        val y = center.y + s * (0.14f + i * 0.085f)
        val w = s * (0.62f - i * 0.08f)
        val dx = t.sin(0.5f, i * 1.7f) * s * 0.06f
        drawRoundRect(
            Brush.horizontalGradient(
                listOf(Color(0x00FFFFFF), Color(0xCCECEFF4), Color(0x00FFFFFF)),
                startX = center.x - w / 2 + dx,
                endX = center.x + w / 2 + dx,
            ),
            topLeft = Offset(center.x - w / 2f + dx, y),
            size = Size(w, s * 0.045f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(s * 0.0225f),
        )
    }
}
