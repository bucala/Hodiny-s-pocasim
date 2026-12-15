package sk.bucala.flipweather.ui.overlay

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import sk.bucala.flipweather.data.model.WeatherCondition
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Fullscreen animácia počasia po odomknutí (2.5–4 s, potom fade-out).
 *
 * Celá scéna je bezstavová funkcia času: pozícia každej častice sa počíta z jej „semienka"
 * a z [t]. Netreba žiadnu simuláciu ani alokácie stavu medzi snímkami, scéna sa dá kresliť
 * od ľubovoľného času (náhľad, test) a kreslí sa hardvérovo akcelerovaným Canvasom.
 */
enum class OverlayScene {
    /** Teplé lúče (god rays) z horného rohu + lens flare. */
    SUN,

    /** Jasná noc: chladná žiara mesiaca a trblietajúce sa hviezdy. */
    MOON,

    /** Oblaky, ktoré sa po odomknutí rozostúpia do strán. */
    CLOUDS,

    /** Hustejšia hmla, ktorá sa rozostúpi. */
    FOG,

    /** Mrholenie – menej a jemnejších kvapiek. */
    DRIZZLE,

    /** Dážď: padajúce pruhy + kvapky stekajúce po skle displeja. */
    RAIN,

    /** Búrka: stmavenie, hustý dážď, 1–2 blesky s osvetlením okrajov. */
    STORM,

    /** Mäkké vločky v troch hĺbkach s bokeh popredím. */
    SNOW;

    companion object {
        fun of(condition: WeatherCondition, isDay: Boolean): OverlayScene = when (condition) {
            WeatherCondition.CLEAR -> if (isDay) SUN else MOON
            WeatherCondition.PARTLY_CLOUDY -> if (isDay) SUN else CLOUDS
            WeatherCondition.CLOUDY -> CLOUDS
            WeatherCondition.FOG -> FOG
            WeatherCondition.DRIZZLE -> DRIZZLE
            WeatherCondition.RAIN -> RAIN
            WeatherCondition.THUNDERSTORM -> STORM
            WeatherCondition.SNOW -> SNOW
        }
    }
}

object UnlockOverlayTiming {
    /** Celková dĺžka animácie v sekundách (špecifikácia: 2.5–4 s). */
    const val DURATION_S = 3.4f
    const val FADE_IN_S = 0.35f
    const val FADE_OUT_S = 0.9f

    /** Po prvom ťuknutí (napr. na ikonu aplikácie) animácia plynulo zmizne za tento čas. */
    const val TAP_FADE_S = 0.4f

    /** Násobok priehľadnosti [sinceTapS] sekúnd po ťuknutí (1 → 0). */
    fun tapFade(sinceTapS: Float): Float = 1f - smoothstep(0f, TAP_FADE_S, sinceTapS)

    /** Obálka priehľadnosti celej scény: rýchly nábeh, plynulý fade-out na konci. */
    fun envelope(t: Float, duration: Float = DURATION_S): Float {
        if (t <= 0f || t >= duration) return 0f
        val fadeIn = smoothstep(0f, FADE_IN_S, t)
        val fadeOut = 1f - smoothstep(duration - FADE_OUT_S, duration, t)
        return fadeIn * fadeOut
    }
}

/**
 * Nakreslí jeden snímok scény v čase [t] (sekundy od odomknutia).
 * [alpha] je dodatočný násobok priehľadnosti (rýchle zmiznutie po ťuknutí).
 */
fun DrawScope.drawUnlockOverlay(
    scene: OverlayScene,
    t: Float,
    duration: Float = UnlockOverlayTiming.DURATION_S,
    alpha: Float = 1f,
) {
    val env = UnlockOverlayTiming.envelope(t, duration) * alpha.coerceIn(0f, 1f)
    if (env <= 0.001f) return
    val p = (t / duration).coerceIn(0f, 1f)
    when (scene) {
        OverlayScene.SUN -> drawSunRays(t, p, env)
        OverlayScene.MOON -> drawMoonlight(t, env)
        OverlayScene.CLOUDS -> drawPartingVeil(t, duration, env, dense = false)
        OverlayScene.FOG -> drawPartingVeil(t, duration, env, dense = true)
        OverlayScene.DRIZZLE -> drawRainScene(t, env, intensity = 0.45f, storm = false)
        OverlayScene.RAIN -> drawRainScene(t, env, intensity = 1f, storm = false)
        OverlayScene.STORM -> drawRainScene(t, env, intensity = 1.6f, storm = true)
        OverlayScene.SNOW -> drawSnowScene(t, env)
    }
}

// ------------------------------------------------------------------------------------ pomocné

internal fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
    val k = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return k * k * (3f - 2f * k)
}

private fun frac(x: Float) = x - floor(x)

/** Deterministický pseudonáhodný šum 0–1 pre index častice a kanál. */
private fun rnd(i: Int, channel: Int): Float = frac(sin(i * 12.9898f + channel * 78.233f) * 43758.547f)

private fun Color.a(alpha: Float) = copy(alpha = (this.alpha * alpha).coerceIn(0f, 1f))

// ----------------------------------------------------------------------------------- slnko

private val SunWarm = Color(0xFFFFD58A)
private val SunCore = Color(0xFFFFF6E0)

private fun DrawScope.drawSunRays(t: Float, p: Float, env: Float) {
    val w = size.width
    val h = size.height
    val diag = sqrt(w * w + h * h)
    val source = Offset(w * 0.9f, -h * 0.03f)

    // Teplý závoj z rohu.
    drawCircle(
        Brush.radialGradient(
            0f to SunWarm.a(0.55f * env),
            0.45f to SunWarm.a(0.18f * env),
            1f to Color.Transparent,
            center = source,
            radius = diag * 0.75f,
        ),
        radius = diag * 0.75f,
        center = source,
    )

    // God rays – klinové lúče, ktoré sa pomaly otáčajú a pulzujú.
    val rays = 11
    val drift = p * 7f
    for (i in 0 until rays) {
        val base = 112f + i * (62f / (rays - 1)) + (rnd(i, 1) - 0.5f) * 6f + drift
        val half = 1.2f + rnd(i, 2) * 2.8f
        val pulse = 0.55f + 0.45f * sin(t * (1.1f + rnd(i, 3)) + i * 1.7f)
        val length = diag * (0.8f + rnd(i, 4) * 0.5f)
        // Široký slabý lúč + užšie jadro → mäkké okraje bez rozostrenia (blur je drahý).
        for ((spread, strength) in listOf(2.4f to 0.35f, 1f to 1f)) {
            val a1 = (base - half * spread) * PI.toFloat() / 180f
            val a2 = (base + half * spread) * PI.toFloat() / 180f
            val ray = Path().apply {
                moveTo(source.x, source.y)
                lineTo(source.x + cos(a1) * length, source.y + sin(a1) * length)
                lineTo(source.x + cos(a2) * length, source.y + sin(a2) * length)
                close()
            }
            drawPath(
                ray,
                Brush.radialGradient(
                    0f to SunCore.a(0.36f * strength * pulse * env),
                    0.55f to SunWarm.a(0.12f * strength * pulse * env),
                    1f to Color.Transparent,
                    center = source,
                    radius = length,
                ),
            )
        }
    }

    // Prach vznášajúci sa vo svetle.
    for (i in 0 until 36) {
        val x = w * (0.25f + rnd(i, 5) * 0.75f) - t * w * 0.012f * (0.5f + rnd(i, 6))
        val y = h * rnd(i, 7) * 0.7f + sin(t * 0.8f + i) * h * 0.01f
        val r = (1.2f + rnd(i, 8) * 2.4f) * density
        val glow = 0.25f + 0.75f * frac(rnd(i, 9) + t * 0.35f).let { 1f - abs(it * 2f - 1f) }
        drawCircle(SunCore.a(0.5f * glow * env), r, Offset(x, y))
    }

    // Lens flare na priamke zo zdroja cez stred displeja.
    val axisEnd = Offset(w * 0.18f, h * 0.82f)
    val flares = listOf(
        Triple(0.22f, 0.05f, Color(0xFFFFE9B8)),
        Triple(0.38f, 0.022f, Color(0xFF9FE3FF)),
        Triple(0.52f, 0.075f, Color(0xFFB8A6FF)),
        Triple(0.66f, 0.03f, Color(0xFFFFC98A)),
        Triple(0.86f, 0.11f, Color(0xFF8AD8FF)),
    )
    val flareAlpha = env * (0.7f + 0.3f * sin(t * 1.3f))
    for ((pos, radiusFactor, color) in flares) {
        val c = Offset(source.x + (axisEnd.x - source.x) * pos, source.y + (axisEnd.y - source.y) * pos)
        val r = w * radiusFactor
        drawCircle(
            Brush.radialGradient(
                0f to color.a(0.05f * flareAlpha),
                0.8f to color.a(0.16f * flareAlpha),
                1f to Color.Transparent,
                center = c,
                radius = r,
            ),
            radius = r,
            center = c,
        )
    }

    // Jadro slnka a anamorfný pruh.
    val coreR = w * 0.16f
    drawCircle(
        Brush.radialGradient(
            0f to Color.White.a(0.95f * env),
            0.25f to SunCore.a(0.7f * env),
            1f to Color.Transparent,
            center = source,
            radius = coreR,
        ),
        radius = coreR,
        center = source,
    )
    drawLine(
        Brush.horizontalGradient(
            0f to Color.Transparent,
            0.5f to SunCore.a(0.55f * env),
            1f to Color.Transparent,
            startX = source.x - w * 0.6f,
            endX = source.x + w * 0.6f,
        ),
        start = Offset(source.x - w * 0.6f, source.y + h * 0.035f),
        end = Offset(source.x + w * 0.6f, source.y + h * 0.035f),
        strokeWidth = 2.2f * density,
    )
}

// ----------------------------------------------------------------------------------- mesiac

private fun DrawScope.drawMoonlight(t: Float, env: Float) {
    val w = size.width
    val h = size.height
    val source = Offset(w * 0.86f, h * 0.06f)
    drawRect(Color(0xFF0A1830).a(0.28f * env))
    drawCircle(
        Brush.radialGradient(
            0f to Color(0xFFDDE8FF).a(0.5f * env),
            0.35f to Color(0xFF9DB7E8).a(0.16f * env),
            1f to Color.Transparent,
            center = source,
            radius = w * 0.9f,
        ),
        radius = w * 0.9f,
        center = source,
    )
    drawCircle(Color(0xFFF4F7FF).a(0.9f * env), w * 0.055f, source)
    for (i in 0 until 70) {
        val x = w * rnd(i, 1)
        val y = h * rnd(i, 2) * 0.62f
        val twinkle = 0.35f + 0.65f * (0.5f + 0.5f * sin(t * (2f + rnd(i, 3) * 4f) + i))
        val r = (0.7f + rnd(i, 4) * 1.6f) * density
        drawCircle(Color.White.a(0.85f * twinkle * env), r, Offset(x, y))
    }
}

// ---------------------------------------------------------------------- oblaky / hmla

private fun DrawScope.drawPartingVeil(t: Float, duration: Float, env: Float, dense: Boolean) {
    val w = size.width
    val h = size.height
    val tone = if (dense) Color(0xFFDCE1E7) else Color(0xFFF2F4F7)
    // 0 → 1: oblaky sa rozostupujú od ~0.3 s až do konca animácie.
    val part = smoothstep(0.25f, duration - 0.35f, t)
    val ease = part * part * (3f - 2f * part)

    // Celoplošný závoj, ktorý rednúce oblaky odhaľujú.
    drawRect(tone.a((if (dense) 0.5f else 0.32f) * (1f - ease) * env))

    val blobs = if (dense) 22 else 16
    for (i in 0 until blobs) {
        val x0 = w * (rnd(i, 1) * 1.2f - 0.1f)
        val y0 = h * (rnd(i, 2) * 1.1f - 0.05f)
        val r = w * (0.32f + rnd(i, 3) * 0.38f)
        // Ľavé oblaky odchádzajú doľava, pravé doprava; vzdialenejšie od stredu rýchlejšie.
        val side = if (x0 < w / 2f) -1f else 1f
        val push = (0.55f + abs(x0 - w / 2f) / w) * w * 0.9f
        val drift = sin(t * 0.6f + i) * w * 0.015f
        val x = x0 + side * push * ease + drift
        val y = y0 - ease * h * 0.04f * rnd(i, 4)
        val alpha = (if (dense) 0.62f else 0.5f) * (1f - ease * 0.65f) * env
        withTransform({ scale(1.6f, 1f, pivot = Offset(x, y)) }) {
            drawCircle(
                Brush.radialGradient(
                    0f to tone.a(alpha),
                    0.55f to tone.a(alpha * 0.55f),
                    1f to Color.Transparent,
                    center = Offset(x, y),
                    radius = r,
                ),
                radius = r,
                center = Offset(x, y),
            )
        }
    }
}

// ------------------------------------------------------------------------------- dážď / búrka

private val RainColor = Color(0xFFE6EEF7)

private fun DrawScope.drawRainScene(t: Float, env: Float, intensity: Float, storm: Boolean) {
    val w = size.width
    val h = size.height

    // Stmavenie atmosféry (pri búrke výrazné, tmavšie hore).
    val dim = if (storm) 0.42f else 0.14f * intensity
    drawRect(
        Brush.verticalGradient(
            listOf(Color(0xFF0B1220).a(dim * 1.25f * env), Color(0xFF0B1220).a(dim * 0.7f * env)),
        ),
    )

    // Padajúce dažďové pruhy.
    val streaks = (130 * intensity).toInt()
    val slant = if (storm) 0.3f else 0.16f
    val span = h * 1.3f
    for (i in 0 until streaks) {
        val depth = rnd(i, 1)
        val speed = h * (1.5f + depth * 1.4f) * if (storm) 1.25f else 1f
        val len = h * (0.035f + depth * 0.06f)
        val y = (rnd(i, 2) * span + speed * t) % span - h * 0.15f
        val x = w * (rnd(i, 3) * 1.2f - 0.1f) - y * slant
        drawLine(
            RainColor.a((0.12f + depth * 0.3f) * env),
            start = Offset(x, y),
            end = Offset(x + len * slant, y + len),
            strokeWidth = (0.8f + depth * 1.4f) * density,
            cap = StrokeCap.Round,
        )
    }

    // Kvapky na skle displeja (refrakcia: tmavý okraj, svetlá kaustika dole, odlesk hore).
    val drops = (if (storm) 30 else 34 * intensity.coerceAtMost(1f)).toInt().coerceAtLeast(10)
    for (i in 0 until drops) {
        val appear = rnd(i, 4) * 1.6f
        val age = t - appear
        if (age <= 0f) continue
        val r = (5f + rnd(i, 5) * 12f) * density
        val x = w * rnd(i, 6)
        val y0 = h * rnd(i, 7) * 0.9f
        // Asi 45 % kvapiek po chvíli začne stekať (zrýchľuje sa ako skutočná kvapka).
        val slides = rnd(i, 8) > 0.55f
        val slideAge = (age - 0.25f - rnd(i, 9) * 0.6f).coerceAtLeast(0f)
        val slide = if (slides) slideAge * slideAge * h * (0.18f + rnd(i, 10) * 0.25f) else 0f
        val y = y0 + slide
        val grow = smoothstep(0f, 0.12f, age)
        if (slide > r) drawDropTrail(x, y0, y, r, env)
        drawGlassDrop(Offset(x, y), r * grow, stretch = if (slide > 0f) 1.18f else 1f, env = env)
    }

    if (storm) drawLightning(t, env)
}

private fun DrawScope.drawDropTrail(x: Float, fromY: Float, toY: Float, r: Float, env: Float) {
    drawLine(
        Brush.verticalGradient(
            listOf(Color.White.a(0.02f * env), Color.White.a(0.12f * env)),
            startY = fromY,
            endY = toY,
        ),
        start = Offset(x, fromY),
        end = Offset(x, toY - r * 0.6f),
        strokeWidth = r * 0.45f,
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawGlassDrop(c: Offset, r: Float, stretch: Float, env: Float) {
    if (r < 0.5f) return
    withTransform({ scale(1f, stretch, pivot = c) }) {
        // Telo kvapky: šošovka láme svetlo → stred jemne svetlý, okraj tmavý.
        drawCircle(
            Brush.radialGradient(
                0f to Color.White.a(0.06f * env),
                0.72f to Color.White.a(0.12f * env),
                0.9f to Color.Black.a(0.22f * env),
                1f to Color.Black.a(0.05f * env),
                center = c + Offset(0f, r * 0.2f),
                radius = r,
            ),
            radius = r,
            center = c,
        )
        // Kaustika – svetlo sústredené pri spodnom okraji.
        drawArc(
            Color.White.a(0.38f * env),
            startAngle = 25f,
            sweepAngle = 130f,
            useCenter = false,
            topLeft = c - Offset(r * 0.72f, r * 0.72f),
            size = Size(r * 1.44f, r * 1.44f),
            style = Stroke(width = r * 0.14f, cap = StrokeCap.Round),
        )
        // Odlesk.
        drawCircle(Color.White.a(0.8f * env), r * 0.2f, c + Offset(-r * 0.34f, -r * 0.4f))
    }
}

/** Dva záblesky (každý s dvojitým „stroboskopom") v pevných časoch. */
private val Strikes = listOf(0.55f, 1.75f)

private fun DrawScope.drawLightning(t: Float, env: Float) {
    val w = size.width
    val h = size.height
    for ((index, start) in Strikes.withIndex()) {
        val dt = t - start
        if (dt < 0f || dt > 0.7f) continue
        val flash = exp(-dt * 9f) + 0.6f * exp(-abs(dt - 0.11f) * 26f)
        val f = (flash * env).coerceIn(0f, 1f)

        // Zosvetlenie celej scény.
        drawRect(Color(0xFFE8EEFF).a(0.38f * f))
        // Osvetlenie okrajov obrazovky.
        val edge = w * 0.22f
        val glow = Color(0xFFCAD8FF).a(0.6f * f)
        drawRect(Brush.horizontalGradient(listOf(glow, Color.Transparent), startX = 0f, endX = edge))
        drawRect(Brush.horizontalGradient(listOf(Color.Transparent, glow), startX = w - edge, endX = w))
        drawRect(Brush.verticalGradient(listOf(glow, Color.Transparent), startY = 0f, endY = edge * 1.2f))

        // Samotný blesk – lomená čiara s odbočkami (deterministická pre daný úder).
        if (dt < 0.32f) drawBolt(index, w, h, f)
    }
}

private fun DrawScope.drawBolt(seed: Int, w: Float, h: Float, f: Float) {
    val main = Path()
    var x = w * (0.25f + rnd(seed, 20) * 0.5f)
    var y = -h * 0.02f
    main.moveTo(x, y)
    val segments = 12
    val branches = mutableListOf<Path>()
    for (s in 1..segments) {
        x += (rnd(seed * 31 + s, 21) - 0.5f) * w * 0.12f
        y += h * 0.6f / segments * (0.7f + rnd(seed * 31 + s, 22) * 0.6f)
        main.lineTo(x, y)
        if (s in 3..8 && rnd(seed * 31 + s, 23) > 0.62f) {
            branches += Path().apply {
                moveTo(x, y)
                var bx = x
                var by = y
                val dir = if (rnd(seed * 31 + s, 24) > 0.5f) 1f else -1f
                repeat(4) { k ->
                    bx += dir * w * (0.03f + rnd(seed * 97 + s * 7 + k, 25) * 0.05f)
                    by += h * (0.025f + rnd(seed * 97 + s * 7 + k, 26) * 0.03f)
                    lineTo(bx, by)
                }
            }
        }
    }
    val glow = Color(0xFFB9CCFF)
    for (path in branches + main) {
        val isMain = path === main
        drawPath(path, glow.a(0.35f * f), style = Stroke(width = (if (isMain) 14f else 7f) * density, join = StrokeJoin.Round, cap = StrokeCap.Round))
        drawPath(path, Color.White.a(0.95f * f), style = Stroke(width = (if (isMain) 2.6f else 1.3f) * density, join = StrokeJoin.Round, cap = StrokeCap.Round))
    }
}

// ----------------------------------------------------------------------------------- sneh

private fun DrawScope.drawSnowScene(t: Float, env: Float) {
    val w = size.width
    val h = size.height
    drawRect(Color(0xFFDDE8FF).a(0.08f * env))
    val wind = w * 0.05f
    // Tri hĺbky: ďaleko (malé, pomalé), stred, popredie (veľké rozostrené bokeh vločky).
    drawFlakeLayer(t, env, count = 90, seed = 0, minR = 1.4f, maxR = 2.8f, speed = 0.12f, wind = wind * 0.5f, alpha = 0.7f, bokeh = false)
    drawFlakeLayer(t, env, count = 45, seed = 300, minR = 3.2f, maxR = 6f, speed = 0.2f, wind = wind, alpha = 0.85f, bokeh = false)
    drawFlakeLayer(t, env, count = 11, seed = 600, minR = 18f, maxR = 38f, speed = 0.34f, wind = wind * 1.8f, alpha = 0.32f, bokeh = true)
}

private fun DrawScope.drawFlakeLayer(
    t: Float,
    env: Float,
    count: Int,
    seed: Int,
    minR: Float,
    maxR: Float,
    speed: Float,
    wind: Float,
    alpha: Float,
    bokeh: Boolean,
) {
    val w = size.width
    val h = size.height
    val span = h * 1.2f
    for (j in 0 until count) {
        val i = seed + j
        val r = (minR + (maxR - minR) * rnd(i, 1)) * density
        val fall = h * speed * (0.75f + rnd(i, 2) * 0.5f)
        val y = (rnd(i, 3) * span + fall * t) % span - h * 0.1f
        val sway = sin(t * (0.9f + rnd(i, 4)) + i * 2.1f) * w * 0.02f
        val x = (w * rnd(i, 5) + wind * t + sway).let { ((it % (w * 1.1f)) + w * 1.1f) % (w * 1.1f) - w * 0.05f }
        val c = Offset(x, y)
        if (bokeh) {
            drawCircle(
                Brush.radialGradient(
                    0f to Color.White.a(alpha * env),
                    0.6f to Color.White.a(alpha * 0.6f * env),
                    1f to Color.Transparent,
                    center = c,
                    radius = r,
                ),
                radius = r,
                center = c,
            )
        } else {
            drawCircle(
                Brush.radialGradient(
                    0f to Color.White.a(alpha * env),
                    0.5f to Color.White.a(alpha * 0.8f * env),
                    1f to Color.Transparent,
                    center = c,
                    radius = r,
                ),
                radius = r,
                center = c,
            )
        }
    }
}

/** Pre testy: koľko „udalostí" (bleskov) obsahuje búrka. */
internal val stormStrikeTimes: List<Float> get() = Strikes
