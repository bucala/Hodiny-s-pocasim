@file:OptIn(ExperimentalTextApi::class)

package sk.bucala.flipweather.ui.settings

import android.content.Context
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.res.ResourcesCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import sk.bucala.flipweather.R
import sk.bucala.flipweather.settings.ClockFont
import sk.bucala.flipweather.ui.flipclock.FlipDigitFontFamily
import java.io.File

/** Všetko, čo jednoduchý dizajn potrebuje vedieť o fonte času. */
data class ClockFontSpec(
    val family: FontFamily,
    val weight: FontWeight,
    /** Výška číslic v em, zmeraná zo skutočného fontu. */
    val digitHeightEm: Float,
)

@Composable
fun rememberClockFont(font: ClockFont, customPath: String?): ClockFontSpec {
    val context = LocalContext.current
    return remember(font, customPath) { ClockFonts.spec(context, font, customPath) }
}

object ClockFonts {

    private const val CUSTOM_FONT_DIR = "fonts"

    fun spec(context: Context, font: ClockFont, customPath: String?): ClockFontSpec {
        val custom = customPath?.let(::File)?.takeIf { font == ClockFont.CUSTOM && it.exists() }
        return when {
            custom != null -> ClockFontSpec(
                FontFamily(Font(custom)),
                FontWeight.Normal,
                runCatching { digitHeightEm(Typeface.createFromFile(custom)) }.getOrDefault(0.72f),
            )
            font == ClockFont.BIG_SHOULDERS -> variable(context, R.font.big_shoulders_display, 900)
            font == ClockFont.OSWALD -> variable(context, R.font.oswald, 700)
            font == ClockFont.TEKO -> variable(context, R.font.teko, 600)
            font == ClockFont.ORBITRON -> variable(context, R.font.orbitron, 800)
            font == ClockFont.SYSTEM_CONDENSED -> ClockFontSpec(
                FlipDigitFontFamily,
                FontWeight.Bold,
                digitHeightEm(Typeface.create("sans-serif-condensed", Typeface.BOLD)),
            )
            else -> {
                val res = when (font) {
                    ClockFont.BEBAS_NEUE -> R.font.bebas_neue_regular
                    ClockFont.LEAGUE_GOTHIC -> R.font.league_gothic
                    ClockFont.BARLOW_CONDENSED -> R.font.barlow_condensed_bold
                    ClockFont.SAIRA_CONDENSED -> R.font.saira_extra_condensed_bold
                    // LOCKSCREEN, ANTON a CUSTOM bez súboru
                    else -> R.font.anton_regular
                }
                ClockFontSpec(FontFamily(Font(res)), FontWeight.Normal, resourceDigitHeight(context, res))
            }
        }
    }

    /** Variabilný font s pevnou hrúbkou (rovnakou ako v XML fonte widgetu na ploche). */
    private fun variable(context: Context, res: Int, weight: Int): ClockFontSpec = ClockFontSpec(
        FontFamily(Font(res, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))),
        FontWeight(weight),
        resourceDigitHeight(context, res),
    )

    private fun resourceDigitHeight(context: Context, res: Int): Float =
        ResourcesCompat.getFont(context, res)?.let(::digitHeightEm) ?: 0.72f

    /** Zmeria skutočnú výšku číslic 0–9 (od účiarie po vrchol) v em. */
    fun digitHeightEm(typeface: Typeface): Float {
        val paint = Paint().apply {
            this.typeface = typeface
            textSize = 1000f
        }
        val bounds = Rect()
        paint.getTextBounds("0123456789", 0, 10, bounds)
        return (-bounds.top / 1000f).takeIf { it in 0.3f..1.2f } ?: 0.72f
    }

    /**
     * Skopíruje vybraný súbor fontu do súkromného úložiska (prístup k URI môže vypršať)
     * a overí, že ide o platný font. Vracia cestu alebo null.
     */
    suspend fun importCustomFont(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, CUSTOM_FONT_DIR).apply { mkdirs() }
        val target = File(dir, "custom_clock_font_${System.currentTimeMillis()}")
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { input.copyTo(it) }
            } ?: return@withContext null
            val typeface = Typeface.createFromFile(target)
            // Neplatný súbor Android ticho nahradí predvoleným fontom.
            check(typeface != Typeface.DEFAULT)
            dir.listFiles()?.filter { it != target }?.forEach(File::delete)
            target.absolutePath
        }.getOrElse {
            target.delete()
            null
        }
    }
}
