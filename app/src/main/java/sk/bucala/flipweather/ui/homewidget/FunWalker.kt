package sk.bucala.flipweather.ui.homewidget

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * „Ferko" – vlastná postavička aplikácie pre hodinové prekvapenie na widgete.
 * Oranžový účes, tyrkysové sako, okrúhle okuliare a klobúčik. Príde z kraja voľného miesta,
 * lúskne prstami (záblesk), smekne klobúčik, poskočí a odkráča do diaľky (zmenšuje sa a mizne).
 *
 * Všetko je čistá funkcia priebehu p ∈ [0, 1] → snímky sa dajú predrenderovať do ViewFlipperu.
 */
object FunWalker {

    /** Dĺžka vystúpenia v sekundách. */
    const val DURATION_S = 7f

    /** Snímky vystúpenia (bez prázdneho chvosta). */
    const val FRAMES = 36

    /** Prázdne snímky na konci – ak by koncová aktualizácia meškala, slučka sa nezopakuje hneď. */
    const val TAIL_FRAMES = 20

    /** Pomer šírky snímky k výške (postavička + miesto na záblesk). */
    const val SPRITE_ASPECT = 0.9f

    fun frameMs(): Int = (DURATION_S * 1000 / FRAMES).toInt()

    /** Celková doba ViewFlipperu (vystúpenie + chvost) v ms. */
    fun totalMs(): Long = frameMs().toLong() * (FRAMES + TAIL_FRAMES)

    /** Poloha a stav postavičky v čase p. */
    data class Pose(
        /** Stred postavičky v rámci pásu 0..1 (môže byť mimo pri vstupe). */
        val x: Float,
        /** Zdvih nad zemou ako podiel výšky postavičky (poskok). */
        val lift: Float,
        val scale: Float,
        val alpha: Float,
        /** Fáza chôdze (radiány) – nohy a ruky; NaN = stojí. */
        val walk: Float,
        /** 0..1 – zdvihnutá ruka s lúsknutím. */
        val snap: Float,
        /** 0..1 – záblesk pri prstoch. */
        val spark: Float,
        /** 0..1 – smeknutý klobúčik. */
        val hat: Float,
        /** Natočenie k divákovi (0 = profil v smere chôdze, 1 = spredu). */
        val face: Float,
    )

    private fun seg(p: Float, a: Float, b: Float) = ((p - a) / (b - a)).coerceIn(0f, 1f)
    private fun ease(t: Float) = t * t * (3 - 2 * t)
    private fun bell(t: Float) = sin(t * PI).toFloat().coerceAtLeast(0f)

    fun pose(p: Float): Pose {
        val walkIn = seg(p, 0f, 0.3f)
        val walkOut = seg(p, 0.66f, 1f)
        val stage = p in 0.3f..0.66f
        val x = when {
            p < 0.3f -> -0.12f + 0.52f * ease(walkIn)
            p < 0.66f -> 0.4f
            else -> 0.4f + 0.5f * walkOut
        }
        val snap = bell(seg(p, 0.32f, 0.46f))
        val spark = bell(seg(p, 0.37f, 0.47f))
        val hat = bell(seg(p, 0.46f, 0.6f))
        val hop = bell(seg(p, 0.585f, 0.66f))
        val face = when {
            p < 0.3f -> 0f
            p < 0.34f -> ease(seg(p, 0.3f, 0.34f))
            p < 0.63f -> 1f
            else -> 1f - ease(seg(p, 0.63f, 0.68f))
        }
        return Pose(
            x = x,
            lift = 0.22f * hop,
            scale = 1f - 0.72f * ease(walkOut),
            alpha = 1f - ease(seg(p, 0.8f, 1f)),
            walk = if (stage) Float.NaN else p * 2f * PI.toFloat() * 9f,
            snap = snap,
            spark = spark,
            hat = hat,
            face = face,
        )
    }

    private val Skin = Color(0xFFF2C29B)
    private val Hair = Color(0xFFFF7A1A)
    private val Jacket = Color(0xFF14B8A6)
    private val JacketDark = Color(0xFF0E8C7F)
    private val Pants = Color(0xFF2B2F45)
    private val Shoe = Color(0xFF1B1B22)
    private val HatColor = Color(0xFF6D4AFF)
    private val Glass = Color(0xFF1B1B22)
    private val Spark = Color(0xFFFFE066)

    /**
     * Nakreslí postavičku do celej plochy DrawScope (snímka pre sprite). Výška postavičky pri
     * scale 1 = 72 % výšky plochy; [Pose.x] tu neplatí – posun rieši rozloženie widgetu.
     */
    fun DrawScope.drawFunWalker(pose: Pose) {
        if (pose.alpha <= 0.01f) return
        // Postavička zaberá ~72 % výšky – nad ňou je miesto na klobúčik a poskok.
        val full = size.height * 0.72f
        val h = full * pose.scale
        val cx = size.width * 0.5f
        // Pri odchode do diaľky „stúpa" k horizontu.
        val ground = size.height * 0.97f - pose.lift * full - (1f - pose.scale) * size.height * 0.22f
        drawFigure(Offset(cx, ground), h, pose)
    }

    private fun DrawScope.drawFigure(feet: Offset, h: Float, pose: Pose) {
        val a = pose.alpha
        val u = h / 100f // jednotka: postavička je 100 jednotiek vysoká
        fun pt(x: Float, y: Float) = Offset(feet.x + x * u, feet.y - y * u)
        val walking = !pose.walk.isNaN()
        val swing = if (walking) sin(pose.walk) else 0f
        val bob = if (walking) abs(cos(pose.walk)) * 1.5f else 0f
        val limb = Stroke(width = 7f * u, cap = StrokeCap.Round)
        val thin = Stroke(width = 5.5f * u, cap = StrokeCap.Round)

        // Tieň pod nohami (pri poskoku menší).
        val shadowW = 30f * u * (1f - pose.lift)
        drawOval(
            Color.Black.copy(alpha = 0.22f * a),
            topLeft = Offset(feet.x - shadowW / 2, feet.y + pose.lift * h - 2.5f * u),
            size = Size(shadowW, 5f * u),
        )

        // Nohy.
        val hip = pt(0f, 44f + bob)
        for (side in listOf(-1f, 1f)) {
            val step = swing * side * 14f
            val knee = pt(step * 0.5f + side * 3f * pose.face, 22f + bob)
            val foot = pt(step + side * 5f * pose.face, 3f)
            drawLine(Pants.copy(alpha = a), hip, knee, limb.width, StrokeCap.Round)
            drawLine(Pants.copy(alpha = a), knee, foot, limb.width, StrokeCap.Round)
            drawOval(Shoe.copy(alpha = a), topLeft = Offset(foot.x - 3f * u, foot.y - 3f * u), size = Size(9f * u, 5.5f * u))
        }

        // Trup – sako.
        val torso = Path().apply {
            moveTo(pt(-11f, 42f + bob).x, pt(-11f, 42f + bob).y)
            lineTo(pt(-12f, 68f + bob).x, pt(-12f, 68f + bob).y)
            quadraticBezierTo(pt(0f, 74f + bob).x, pt(0f, 74f + bob).y, pt(12f, 68f + bob).x, pt(12f, 68f + bob).y)
            lineTo(pt(11f, 42f + bob).x, pt(11f, 42f + bob).y)
            close()
        }
        drawPath(torso, Jacket.copy(alpha = a))
        // Klopy a gombík.
        drawLine(JacketDark.copy(alpha = a), pt(0f, 70f + bob), pt(-4f, 56f + bob), 2.2f * u)
        drawLine(JacketDark.copy(alpha = a), pt(0f, 70f + bob), pt(4f, 56f + bob), 2.2f * u)
        drawCircle(Color.White.copy(alpha = 0.85f * a), 1.4f * u, pt(0f, 50f + bob))

        // Ľavá ruka (pri chôdzi kýve, inak pri tele).
        val shoulderL = pt(-11f, 66f + bob)
        val handL = if (walking) pt(-swing * 12f - 4f, 44f + bob) else pt(-15f, 46f + bob)
        drawLine(Jacket.copy(alpha = a), shoulderL, handL, thin.width, StrokeCap.Round)
        drawCircle(Skin.copy(alpha = a), 3f * u, handL)

        // Pravá ruka: chôdza / lúsknutie (hore vpravo) / smeknutie klobúka (k hlave).
        val shoulderR = pt(11f, 66f + bob)
        val rest = if (walking) pt(swing * 12f + 4f, 44f + bob) else pt(15f, 46f + bob)
        val snapHand = pt(26f, 84f)
        val hatHand = pt(6f, 96f)
        val handR = lerp(lerp(rest, snapHand, pose.snap), hatHand, pose.hat)
        drawLine(Jacket.copy(alpha = a), shoulderR, handR, thin.width, StrokeCap.Round)
        drawCircle(Skin.copy(alpha = a), 3.2f * u, handR)

        // Hlava.
        val head = pt(1.5f * (1f - pose.face), 82f + bob)
        drawCircle(Skin.copy(alpha = a), 10.5f * u, head)
        // Účes – oranžová vlna dopredu.
        val dir = if (pose.face > 0.5f) 0f else 1f
        val quiff = Path().apply {
            moveTo(head.x - 10.5f * u, head.y - 1f * u)
            quadraticBezierTo(head.x - 11f * u, head.y - 12f * u, head.x, head.y - 11.5f * u)
            quadraticBezierTo(head.x + (12f + 4f * dir) * u, head.y - 16f * u, head.x + (11f + 3f * dir) * u, head.y - 5f * u)
            quadraticBezierTo(head.x + 4f * u, head.y - 8f * u, head.x - 10.5f * u, head.y - 1f * u)
            close()
        }
        drawPath(quiff, Hair.copy(alpha = a))
        // Okrúhle okuliare (spredu dve, z profilu jedno).
        val eyeY = head.y - 0.5f * u
        val glass = Stroke(width = 1.6f * u)
        if (pose.face > 0.5f) {
            drawCircle(Glass.copy(alpha = a), 3.4f * u, Offset(head.x - 4f * u, eyeY), style = glass)
            drawCircle(Glass.copy(alpha = a), 3.4f * u, Offset(head.x + 4f * u, eyeY), style = glass)
            drawLine(Glass.copy(alpha = a), Offset(head.x - 0.8f * u, eyeY), Offset(head.x + 0.8f * u, eyeY), 1.4f * u)
            // Úsmev.
            drawArc(
                Glass.copy(alpha = a), 20f, 140f, false,
                topLeft = Offset(head.x - 4f * u, head.y + 1.5f * u), size = Size(8f * u, 5f * u),
                style = Stroke(width = 1.4f * u, cap = StrokeCap.Round),
            )
        } else {
            drawCircle(Glass.copy(alpha = a), 3.4f * u, Offset(head.x + 5f * u, eyeY), style = glass)
            drawArc(
                Glass.copy(alpha = a), 10f, 100f, false,
                topLeft = Offset(head.x + 2f * u, head.y + 2f * u), size = Size(7f * u, 4f * u),
                style = Stroke(width = 1.4f * u, cap = StrokeCap.Round),
            )
        }

        // Klobúčik: pri smeknutí ho ruka zdvihne a nakloní.
        val hatBase = lerp(pt(1f * (1f - pose.face), 92f + bob), Offset(handR.x, handR.y - 3f * u), pose.hat)
        withTransform({ rotate(-25f * pose.hat, pivot = hatBase) }) {
            drawRoundRect(
                HatColor.copy(alpha = a),
                topLeft = Offset(hatBase.x - 12f * u, hatBase.y - 2f * u),
                size = Size(24f * u, 3.5f * u),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(1.5f * u),
            )
            drawRoundRect(
                HatColor.copy(alpha = a),
                topLeft = Offset(hatBase.x - 7.5f * u, hatBase.y - 11f * u),
                size = Size(15f * u, 10f * u),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(3f * u),
            )
            drawRect(Spark.copy(alpha = a), topLeft = Offset(hatBase.x - 7.5f * u, hatBase.y - 4.5f * u), size = Size(15f * u, 2.2f * u))
        }

        // Záblesk pri lúsknutí.
        if (pose.spark > 0.02f) drawSpark(Offset(snapHand.x + 6f * u, snapHand.y - 6f * u), 13f * u * pose.spark, a * pose.spark)
    }

    private fun DrawScope.drawSpark(c: Offset, r: Float, a: Float) {
        for (i in 0 until 8) {
            val ang = i * PI.toFloat() / 4f
            val len = if (i % 2 == 0) r else r * 0.55f
            drawLine(
                Spark.copy(alpha = a),
                Offset(c.x + cos(ang) * r * 0.25f, c.y + sin(ang) * r * 0.25f),
                Offset(c.x + cos(ang) * len, c.y + sin(ang) * len),
                max(1f, r * 0.14f),
                StrokeCap.Round,
            )
        }
        drawCircle(Color.White.copy(alpha = a), r * 0.18f, c)
    }

    private fun lerp(a: Offset, b: Offset, t: Float) = Offset(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)

    /** Pás pre postavičku: dolné voľné miesto widgetu, inak aspoň [minPx] pri spodnom okraji. */
    fun band(widgetHeightPx: Float, contentHeightPx: Float, minPx: Float, maxFraction: Float = 0.45f): Rect {
        val free = max(0f, (widgetHeightPx - contentHeightPx) / 2f)
        val h = min(widgetHeightPx * maxFraction, max(free * 0.92f, minPx)).coerceAtMost(widgetHeightPx)
        return Rect(0f, widgetHeightPx - h, 0f, widgetHeightPx)
    }
}
