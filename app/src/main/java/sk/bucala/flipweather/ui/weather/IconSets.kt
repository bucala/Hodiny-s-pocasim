package sk.bucala.flipweather.ui.weather

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import sk.bucala.flipweather.data.model.WeatherCondition
import sk.bucala.flipweather.settings.IconSet
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Ikona počasia zvolenej sady. Pôvodná sada ([IconSet.CURRENT]) je animovaná ([t] v sekundách),
 * ostatné sú statické a kreslia sa do štvorca [size] ako vektory, takže sa ostro škálujú.
 */
fun DrawScope.drawWeatherIcon(set: IconSet, condition: WeatherCondition, isDay: Boolean, t: Float = 0f, loopPeriod: Float = 0f) {
    when (set) {
        IconSet.CURRENT -> drawWeather(condition, isDay, t, loopPeriod)
        IconSet.FLAT -> IconPainter(this, IconStyle.FLAT).draw(condition, isDay)
        IconSet.LINE -> IconPainter(this, IconStyle.LINE).draw(condition, isDay)
        IconSet.RETRO -> IconPainter(this, IconStyle.RETRO).draw(condition, isDay)
    }
}

/** Animuje sa iba pôvodná sada – ostatné majú jediný snímok. */
val IconSet.isAnimated: Boolean get() = this == IconSet.CURRENT

private enum class IconStyle { FLAT, LINE, RETRO }

/** Spoločná kompozícia (slnko, mesiac, oblak, zrážky) – každá sada ju kreslí po svojom. */
private class IconPainter(private val scope: DrawScope, private val style: IconStyle) {
    private val s = scope.size.minDimension
    private val cx = scope.size.width / 2f
    private val cy = scope.size.height / 2f
    private val stroke = s * 0.055f

    fun draw(condition: WeatherCondition, isDay: Boolean) {
        when (condition) {
            WeatherCondition.CLEAR -> if (isDay) sun(Offset(cx, cy), s * 0.24f) else moon(Offset(cx, cy), s * 0.25f)
            WeatherCondition.PARTLY_CLOUDY -> {
                val c = Offset(cx - s * 0.12f, cy - s * 0.12f)
                if (isDay) sun(c, s * 0.18f) else moon(c, s * 0.19f)
                cloud(Offset(cx + s * 0.06f, cy + s * 0.1f), s * 0.6f, Tone.LIGHT)
            }
            WeatherCondition.CLOUDY -> {
                cloud(Offset(cx - s * 0.12f, cy - s * 0.08f), s * 0.46f, Tone.GREY)
                cloud(Offset(cx + s * 0.05f, cy + s * 0.07f), s * 0.64f, Tone.LIGHT)
            }
            WeatherCondition.FOG -> {
                cloud(Offset(cx, cy - s * 0.1f), s * 0.6f, Tone.GREY)
                fog()
            }
            WeatherCondition.DRIZZLE -> {
                val b = cloud(Offset(cx, cy - s * 0.1f), s * 0.64f, Tone.GREY)
                drops(b, count = 3, length = 0.07f)
            }
            WeatherCondition.RAIN -> {
                val b = cloud(Offset(cx, cy - s * 0.1f), s * 0.68f, Tone.DARK)
                drops(b, count = 4, length = 0.13f)
            }
            WeatherCondition.THUNDERSTORM -> {
                val b = cloud(Offset(cx, cy - s * 0.12f), s * 0.7f, Tone.STORM)
                drops(b, count = 2, length = 0.1f, skipMiddle = true)
                bolt(b)
            }
            WeatherCondition.SNOW -> {
                val b = cloud(Offset(cx, cy - s * 0.1f), s * 0.66f, Tone.LIGHT)
                flakes(b)
            }
        }
    }

    // ------------------------------------------------------------------ slnko a mesiac

    private fun sun(c: Offset, r: Float) = with(scope) {
        val rays = 8
        for (i in 0 until rays) {
            val a = (i * 2 * PI / rays).toFloat()
            val from = c + Offset(cos(a), sin(a)) * (r * 1.3f)
            val to = c + Offset(cos(a), sin(a)) * (r * 1.7f)
            when (style) {
                IconStyle.FLAT -> drawLine(SUN, from, to, stroke * 1.1f, StrokeCap.Round)
                IconStyle.LINE -> drawLine(Color.White, from, to, stroke, StrokeCap.Round)
                IconStyle.RETRO -> {
                    drawLine(RETRO_OUTLINE_SUN, from, to, stroke * 1.7f, StrokeCap.Round)
                    drawLine(Color(0xFFFFC22E), from, to, stroke * 1.05f, StrokeCap.Round)
                }
            }
        }
        when (style) {
            IconStyle.FLAT -> drawCircle(SUN, r, c)
            IconStyle.LINE -> drawCircle(Color.White, r, c, style = Stroke(stroke))
            IconStyle.RETRO -> {
                drawCircle(RETRO_OUTLINE_SUN, r + stroke * 0.6f, c)
                drawCircle(
                    Brush.radialGradient(listOf(Color(0xFFFFF4A3), Color(0xFFFFC21A), Color(0xFFF07C00)), c - Offset(r * 0.35f, r * 0.35f), r * 1.6f),
                    r,
                    c,
                )
                gloss(Rect(c.x - r * 0.7f, c.y - r * 0.85f, c.x + r * 0.45f, c.y - r * 0.05f))
            }
        }
    }

    private fun moon(c: Offset, r: Float) = with(scope) {
        val disc = Path().apply { addOval(Rect(c, r)) }
        val bite = Path().apply { addOval(Rect(c + Offset(r * 0.55f, -r * 0.35f), r * 0.9f)) }
        val crescent = Path().apply { op(disc, bite, PathOperation.Difference) }
        when (style) {
            IconStyle.FLAT -> drawPath(crescent, MOON)
            IconStyle.LINE -> drawPath(crescent, Color.White, style = Stroke(stroke, join = StrokeJoin.Round))
            IconStyle.RETRO -> {
                drawPath(crescent, RETRO_OUTLINE_MOON, style = Stroke(stroke * 1.2f, join = StrokeJoin.Round))
                drawPath(crescent, Brush.linearGradient(listOf(Color(0xFFFFFBE0), Color(0xFFF3D36B)), c - Offset(r, r), c + Offset(r, r)))
            }
        }
    }

    // ------------------------------------------------------------------ oblak

    private enum class Tone { LIGHT, GREY, DARK, STORM }

    /** Oblak so stredom [c] a šírkou [w]; vráti jeho obrys (pre zrážky pod ním). */
    private fun cloud(c: Offset, w: Float, tone: Tone): Rect = with(scope) {
        val h = w * 0.56f
        val b = Rect(c.x - w / 2, c.y - h / 2, c.x + w / 2, c.y + h / 2)
        val path = cloudPath(b)
        when (style) {
            IconStyle.FLAT -> drawPath(path, flatCloud(tone))
            IconStyle.LINE -> drawPath(path, Color.White, style = Stroke(stroke, join = StrokeJoin.Round))
            IconStyle.RETRO -> {
                drawPath(path, RETRO_OUTLINE_CLOUD, style = Stroke(stroke * 1.3f, join = StrokeJoin.Round))
                drawPath(path, Brush.verticalGradient(retroCloud(tone), b.top, b.bottom))
                gloss(Rect(b.left + w * 0.18f, b.top + h * 0.08f, b.left + w * 0.62f, b.top + h * 0.42f))
            }
        }
        b
    }

    private fun cloudPath(b: Rect): Path {
        val w = b.width
        val h = b.height
        val base = Path().apply {
            addRoundRect(RoundRect(Rect(b.left, b.top + h * 0.45f, b.right, b.bottom), CornerRadius(h * 0.28f)))
        }
        val bumps = listOf(
            Rect(Offset(b.left + w * 0.3f, b.top + h * 0.55f), w * 0.2f),
            Rect(Offset(b.left + w * 0.56f, b.top + h * 0.4f), w * 0.27f),
            Rect(Offset(b.left + w * 0.8f, b.top + h * 0.62f), w * 0.17f),
        )
        var result = base
        for (bump in bumps) {
            val circle = Path().apply { addOval(bump) }
            result = Path().apply { op(result, circle, PathOperation.Union) }
        }
        return result
    }

    private fun flatCloud(tone: Tone) = when (tone) {
        Tone.LIGHT -> Color(0xFFF1F4F8)
        Tone.GREY -> Color(0xFFC3CCD6)
        Tone.DARK -> Color(0xFF8E9BAA)
        Tone.STORM -> Color(0xFF6B7684)
    }

    private fun retroCloud(tone: Tone) = when (tone) {
        Tone.LIGHT -> listOf(Color(0xFFFFFFFF), Color(0xFFD9E6F2))
        Tone.GREY -> listOf(Color(0xFFEFF3F7), Color(0xFFA9B8C8))
        Tone.DARK -> listOf(Color(0xFFC9D3DE), Color(0xFF6F8296))
        Tone.STORM -> listOf(Color(0xFFA6B2C0), Color(0xFF4A586A))
    }

    // ------------------------------------------------------------------ zrážky

    private fun drops(cloud: Rect, count: Int, length: Float, skipMiddle: Boolean = false) = with(scope) {
        val top = cloud.bottom + s * 0.05f
        val len = s * length
        val step = cloud.width * 0.62f / (count - 1).coerceAtLeast(1)
        val start = cloud.left + cloud.width * 0.19f
        for (i in 0 until count) {
            if (skipMiddle && count > 1 && i == count / 2) continue
            val x = start + i * step + if (count == 1) cloud.width * 0.31f else 0f
            val y = top + if (i % 2 == 1) s * 0.04f else 0f
            val from = Offset(x, y)
            val to = Offset(x - len * 0.35f, y + len)
            when (style) {
                IconStyle.FLAT -> drawLine(RAIN, from, to, stroke * 1.1f, StrokeCap.Round)
                IconStyle.LINE -> drawLine(Color.White, from, to, stroke, StrokeCap.Round)
                IconStyle.RETRO -> {
                    drawLine(Color(0xFF1C4F8C), from, to, stroke * 1.8f, StrokeCap.Round)
                    drawLine(Color(0xFF5DB8FF), from, to, stroke * 1.15f, StrokeCap.Round)
                    drawLine(Color(0xCCFFFFFF), from + Offset(-stroke * 0.15f, stroke * 0.2f), from + (to - from) * 0.4f, stroke * 0.35f, StrokeCap.Round)
                }
            }
        }
    }

    private fun flakes(cloud: Rect) = with(scope) {
        val y = cloud.bottom + s * 0.11f
        val r = s * 0.06f
        listOf(0.25f, 0.5f, 0.75f).forEachIndexed { i, fx ->
            val c = Offset(cloud.left + cloud.width * fx, y + if (i == 1) s * 0.07f else 0f)
            for (k in 0 until 3) {
                val a = (k * PI / 3 + PI / 2).toFloat()
                val d = Offset(cos(a), sin(a)) * r
                when (style) {
                    IconStyle.FLAT -> drawLine(SNOW_FLAT, c - d, c + d, stroke * 0.8f, StrokeCap.Round)
                    IconStyle.LINE -> drawLine(Color.White, c - d, c + d, stroke * 0.8f, StrokeCap.Round)
                    IconStyle.RETRO -> drawLine(Color(0xFF6C8BB0), c - d, c + d, stroke * 1.3f, StrokeCap.Round)
                }
            }
            if (style == IconStyle.RETRO) {
                for (k in 0 until 3) {
                    val a = (k * PI / 3 + PI / 2).toFloat()
                    val d = Offset(cos(a), sin(a)) * r
                    drawLine(Color.White, c - d, c + d, stroke * 0.7f, StrokeCap.Round)
                }
            }
        }
    }

    private fun bolt(cloud: Rect) = with(scope) {
        val x = cloud.center.x
        val y = cloud.bottom - s * 0.04f
        val u = s * 0.08f
        val path = Path().apply {
            moveTo(x + u * 0.3f, y)
            lineTo(x - u * 0.9f, y + u * 2.1f)
            lineTo(x - u * 0.05f, y + u * 2.1f)
            lineTo(x - u * 0.6f, y + u * 3.8f)
            lineTo(x + u * 1.1f, y + u * 1.5f)
            lineTo(x + u * 0.2f, y + u * 1.5f)
            lineTo(x + u * 0.9f, y)
            close()
        }
        when (style) {
            IconStyle.FLAT -> drawPath(path, SUN)
            IconStyle.LINE -> drawPath(path, Color.White, style = Stroke(stroke * 0.8f, join = StrokeJoin.Round))
            IconStyle.RETRO -> {
                drawPath(path, Color(0xFF8A3D00), style = Stroke(stroke * 1.1f, join = StrokeJoin.Round))
                drawPath(path, Brush.verticalGradient(listOf(Color(0xFFFFF59D), Color(0xFFFFA000)), y, y + u * 3.8f))
            }
        }
    }

    private fun fog() = with(scope) {
        val w = s * 0.62f
        listOf(0.2f, 0.32f, 0.44f).forEachIndexed { i, fy ->
            val y = cy + s * fy - s * 0.1f
            val inset = if (i == 1) s * 0.06f else 0f
            val from = Offset(cx - w / 2 + inset, y)
            val to = Offset(cx + w / 2 - inset * 2, y)
            when (style) {
                IconStyle.FLAT -> drawLine(Color(0xFFB0BCC8), from, to, stroke * 1.2f, StrokeCap.Round)
                IconStyle.LINE -> drawLine(Color.White, from, to, stroke, StrokeCap.Round)
                IconStyle.RETRO -> {
                    drawLine(Color(0xFF6F8296), from, to, stroke * 1.9f, StrokeCap.Round)
                    drawLine(Color(0xFFDCE4EC), from, to, stroke * 1.2f, StrokeCap.Round)
                }
            }
        }
    }

    /** Lesk navrchu retro ikon (polopriehľadná elipsa). */
    private fun gloss(r: Rect) = with(scope) {
        drawOval(
            Brush.verticalGradient(listOf(Color(0xCCFFFFFF), Color(0x00FFFFFF)), r.top, r.bottom),
            topLeft = r.topLeft,
            size = Size(r.width, r.height),
        )
    }

    private companion object {
        val SUN = Color(0xFFFFC53D)
        val MOON = Color(0xFFF3E7B9)
        val RAIN = Color(0xFF4FB4F2)
        val SNOW_FLAT = Color(0xFFE3F2FD)
        val RETRO_OUTLINE_SUN = Color(0xFFB34A00)
        val RETRO_OUTLINE_MOON = Color(0xFF8C7426)
        val RETRO_OUTLINE_CLOUD = Color(0xFF4F6175)
    }
}
