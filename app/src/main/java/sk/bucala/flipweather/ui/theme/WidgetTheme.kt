package sk.bucala.flipweather.ui.theme

import androidx.compose.ui.graphics.Color

@kotlinx.serialization.Serializable
enum class WidgetThemeMode { LIGHT, DARK, GLASS }

/** Farby jednej preklápacej karty. */
data class FlipCardColors(
    /** Gradient hornej polovice (zhora nadol). */
    val upperFace: List<Color>,
    /** Gradient spodnej polovice (zhora nadol). */
    val lowerFace: List<Color>,
    val digit: Color,
    val digitShadow: Color,
    /** Farba stredovej štrbiny. */
    val splitGap: Color,
    /** Jemný odlesk tesne pod štrbinou. */
    val splitHighlight: Color,
    /** Tmavý kovový valček pántu: tieň – svetlo – tieň. */
    val hinge: List<Color>,
    val hingeOutline: Color,
    val edgeHighlight: Color,
)

/** Farby skleneného kontajnera a textov. */
data class GlassColors(
    val fill: List<Color>,
    val borderTop: Color,
    val borderBottom: Color,
    val innerShadow: Color,
    val text: Color,
    val secondaryText: Color,
    val textShadow: Color,
)

data class WidgetPalette(
    val mode: WidgetThemeMode,
    val card: FlipCardColors,
    val glass: GlassColors,
)

private val MetalHinge = listOf(
    Color(0xFF1B1D20), Color(0xFF5A5F66), Color(0xFF9AA0A8), Color(0xFF3A3E44), Color(0xFF15171A),
)

object WidgetPalettes {

    val Light = WidgetPalette(
        mode = WidgetThemeMode.LIGHT,
        card = FlipCardColors(
            upperFace = listOf(Color(0xFFFFFFFF), Color(0xFFEDEFF2)),
            lowerFace = listOf(Color(0xFFE4E7EB), Color(0xFFD2D6DC)),
            digit = Color(0xFF22252A),
            digitShadow = Color(0x55FFFFFF),
            splitGap = Color(0xFF3C4046),
            splitHighlight = Color(0x66FFFFFF),
            hinge = MetalHinge,
            hingeOutline = Color(0xFF0E0F11),
            edgeHighlight = Color(0xCCFFFFFF),
        ),
        glass = GlassColors(
            fill = listOf(Color(0x66FFFFFF), Color(0x33FFFFFF)),
            borderTop = Color(0xCCFFFFFF),
            borderBottom = Color(0x22FFFFFF),
            innerShadow = Color(0x22000000),
            text = Color(0xFFFFFFFF),
            secondaryText = Color(0xE6FFFFFF),
            textShadow = Color(0x99000000),
        ),
    )

    val Dark = WidgetPalette(
        mode = WidgetThemeMode.DARK,
        card = FlipCardColors(
            upperFace = listOf(Color(0xFF3A3D42), Color(0xFF2A2C30)),
            lowerFace = listOf(Color(0xFF232528), Color(0xFF17181B)),
            digit = Color(0xFFF4F5F7),
            digitShadow = Color(0xAA000000),
            splitGap = Color(0xFF050506),
            splitHighlight = Color(0x22FFFFFF),
            hinge = MetalHinge,
            hingeOutline = Color(0xFF000000),
            edgeHighlight = Color(0x33FFFFFF),
        ),
        glass = GlassColors(
            fill = listOf(Color(0x99202226), Color(0x7710121A)),
            borderTop = Color(0x55FFFFFF),
            borderBottom = Color(0x11FFFFFF),
            innerShadow = Color(0x44000000),
            text = Color(0xFFFFFFFF),
            secondaryText = Color(0xCCFFFFFF),
            textShadow = Color(0xCC000000),
        ),
    )

    val Glass = WidgetPalette(
        mode = WidgetThemeMode.GLASS,
        card = FlipCardColors(
            upperFace = listOf(Color(0xE6FFFFFF), Color(0xB3F2F5FA)),
            lowerFace = listOf(Color(0xA6E6EBF2), Color(0x8CD5DCE6)),
            digit = Color(0xFF1E2228),
            digitShadow = Color(0x66FFFFFF),
            splitGap = Color(0xCC2A2E35),
            splitHighlight = Color(0x80FFFFFF),
            hinge = MetalHinge,
            hingeOutline = Color(0xFF0E0F11),
            edgeHighlight = Color(0xFFFFFFFF),
        ),
        glass = GlassColors(
            fill = listOf(Color(0x40FFFFFF), Color(0x14FFFFFF)),
            borderTop = Color(0xB3FFFFFF),
            borderBottom = Color(0x1AFFFFFF),
            innerShadow = Color(0x1A000000),
            text = Color(0xFFFFFFFF),
            secondaryText = Color(0xEEFFFFFF),
            textShadow = Color(0xB3000000),
        ),
    )

    fun of(mode: WidgetThemeMode): WidgetPalette = when (mode) {
        WidgetThemeMode.LIGHT -> Light
        WidgetThemeMode.DARK -> Dark
        WidgetThemeMode.GLASS -> Glass
    }
}
