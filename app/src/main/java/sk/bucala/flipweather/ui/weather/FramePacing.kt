package sk.bucala.flipweather.ui.weather

import androidx.compose.runtime.compositionLocalOf
import kotlin.math.min
import kotlin.math.roundToInt

/*
 * Rýchlosť animácií podľa obnovovacej frekvencie displeja (nastavenie „Frekvencia animácií").
 *
 * Widget na ploche sa mení iba niekoľkokrát za sekundu (ikona ~6 snímok/s, GIF 10 snímok/s)
 * a skladá ho launcher – frekvencia displeja ho nezaťažuje. Tu ide o animácie, ktoré kreslí
 * aplikácia: ikony počasia v aplikácii a v okne s počasím, animácia pri odomknutí a jej ukážka.
 * Čistý Kotlin (bez Androidu) → testovateľné na JVM.
 */

/** Koľko snímok za sekundu kreslia animácie a akú frekvenciu si okno vyžiada od systému. */
data class FramePacing(
    /** Permanentné pomalé animácie (ikony počasia): 60 snímok/s stačí aj na 120 Hz displeji. */
    val ambientFps: Float,
    /** Krátke efekty cez celú obrazovku (animácia pri odomknutí): pri Auto plná frekvencia displeja. */
    val effectFps: Float,
    /** Želaná obnovovacia frekvencia okna v Hz; 0 = rozhoduje systém (dynamicky). */
    val windowHz: Float,
) {
    companion object {
        /** Hodnota nastavenia „podľa systému". */
        const val AUTO = 0

        /** Bez obmedzenia: kreslí sa každý vsync displeja. */
        const val UNLIMITED_FPS = 1000f

        /** Pri Auto: permanentné animácie najviac 60 snímok/s (na 90 Hz → 45, na 30 Hz → 30). */
        const val AMBIENT_AUTO_FPS = 60f

        /** Pevné voľby, ktoré dávajú zmysel na každom displeji (30 = úspora / TV, 60 = štandard). */
        private val BASE_CHOICES = listOf(30, 60)

        /** Najnižšia frekvencia, ktorú berieme vážne (TV režimy 24/25 Hz sa ignorujú). */
        private const val MIN_DISPLAY_HZ = 29.5f

        val DEFAULT = FramePacing(AMBIENT_AUTO_FPS, UNLIMITED_FPS, 0f)

        /** [animationHz] z nastavení: 0 = Auto, inak pevná frekvencia pre okná aj animácie. */
        fun of(animationHz: Int): FramePacing = if (animationHz <= AUTO) {
            DEFAULT
        } else {
            val hz = animationHz.toFloat()
            FramePacing(ambientFps = hz, effectFps = hz, windowHz = hz)
        }

        /**
         * Voľby v nastaveniach: Auto, 30, 60 a vyššie frekvencie, ktoré displej podporuje
         * (TV 60 Hz → Auto/30/60, tablet 90 Hz → …/90, telefón 120 Hz → …/90/120).
         */
        fun choices(supportedHz: Collection<Float>): List<Int> {
            val rates = supportedHz.filter { it >= MIN_DISPLAY_HZ }.map { it.roundToInt() }.distinct().sorted()
            val max = rates.maxOrNull() ?: BASE_CHOICES.last()
            val base = BASE_CHOICES.filter { it <= max + 1 }
            return listOf(AUTO) + (base + rates.filter { it > BASE_CHOICES.last() }).distinct().sorted()
        }

        /** Uložená hodnota, ktorú tento displej nepodporuje (iné zariadenie) → Auto. */
        fun sanitize(animationHz: Int, supportedHz: Collection<Float>): Int =
            if (animationHz in choices(supportedHz)) animationHz else AUTO
    }
}

/** Pacing pre animácie v kompozícii; aktivita ho nastaví podľa nastavení. */
val LocalFramePacing = compositionLocalOf { FramePacing.DEFAULT }

/**
 * Rozhodne, či na danom vsync nakresliť novú snímku animácie s cieľom [fps].
 *
 * Snímky sa iba vynechávajú (nikdy nekreslia mimo vsync), takže výsledná rýchlosť je deliteľ
 * frekvencie displeja: cieľ 60 na 120 Hz = 60, na 90 Hz = 45, na 60 Hz = 60. Vynechaný snímok
 * nič neprekreslí → GPU stojí a systém môže displej s premenlivou frekvenciou spomaliť.
 */
class FrameGate(fps: Float) {

    val intervalNs: Long = (1_000_000_000.0 / fps.coerceIn(1f, FramePacing.UNLIMITED_FPS)).toLong()

    /** Rezerva na nerovnomerné vsync: menej ako jeden vsync aj pri 120 Hz. */
    private val toleranceNs = min(intervalNs * 3 / 10, MAX_TOLERANCE_NS)

    private var lastNs = Long.MIN_VALUE
    private var drewLast = false

    /** true = na tomto vsync kresliť (a zapamätať si ho). */
    fun shouldDraw(nowNs: Long): Boolean {
        drewLast = lastNs == Long.MIN_VALUE || nowNs < lastNs || nowNs - lastNs >= intervalNs - toleranceNs
        if (drewLast) lastNs = nowNs
        return drewLast
    }

    /**
     * Koľko ms možno po nakreslenej snímke spať, kým sa oplatí znova čakať na vsync (pri nízkej
     * frekvencii menej zbytočných prebudení). 0 = čakať hneď na ďalší vsync.
     */
    fun sleepMs(): Long =
        if (drewLast && intervalNs >= SLEEP_FROM_NS) (intervalNs - SLEEP_MARGIN_NS) / 1_000_000 else 0L

    private companion object {
        const val MAX_TOLERANCE_NS = 4_000_000L

        /** Spať iba pri intervale aspoň 25 ms (≤ 40 snímok/s). */
        const val SLEEP_FROM_NS = 25_000_000L

        /** Prebudiť sa ~12 ms pred cieľom – stihne sa najbližší vsync aj pri 60 Hz. */
        const val SLEEP_MARGIN_NS = 12_000_000L
    }
}
