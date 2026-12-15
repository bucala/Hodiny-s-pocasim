package sk.bucala.flipweather.ui.widget

/** Responzívne rozloženia podľa počtu riadkov domovskej obrazovky. */
@kotlinx.serialization.Serializable
enum class WidgetLayout {
    /** 4×2 – iba sklenená karta s hodinami, ikonou, mestom a teplotou. */
    COMPACT,

    /** 4×3 – plný layout + dock s 3-dňovou predpoveďou. */
    STANDARD,

    /** 4×4 / 5×4 – väčšie karty, výraznejšia ikona, detaily a vzdušnejší dock. */
    MAX_AREA;

    companion object {
        fun forRows(rows: Int): WidgetLayout = when {
            rows <= 2 -> COMPACT
            rows == 3 -> STANDARD
            else -> MAX_AREA
        }
    }
}
