package sk.bucala.flipweather.settings

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import sk.bucala.flipweather.ui.theme.WidgetThemeMode
import sk.bucala.flipweather.ui.widget.WidgetLayout

/** Vizuálny štýl widgetu. */
enum class WidgetStyle {
    /** Preklápacie karty na sklenenej doske. */
    FLIP,

    /** Bez skla a kariet: veľký čas vo fonte zamykacej obrazovky, počasie priamo na tapete. */
    SIMPLE,
}

/**
 * Font času v jednoduchom dizajne.
 * [defaultWidth] = odporúčané horizontálne zúženie (1.0 = pôvodná šírka).
 */
enum class ClockFont(val defaultWidth: Float) {
    /** Anton zúžený – najbližšia voľná náhrada úzkeho tučného fontu zamykacej obrazovky. */
    LOCKSCREEN(0.58f),
    ANTON(1f),
    BEBAS_NEUE(1f),
    LEAGUE_GOTHIC(1f),
    BIG_SHOULDERS(1f),
    SYSTEM_CONDENSED(1f),
    OSWALD(1f),
    TEKO(1f),
    BARLOW_CONDENSED(1f),
    SAIRA_CONDENSED(1f),

    /** Technický „digitálny" vzhľad – široký, preto predvolene zúžený. */
    ORBITRON(0.8f),

    /** Vlastný súbor .ttf/.otf vybraný používateľom. */
    CUSTOM(1f),
}

/** Rozloženie času v jednoduchom dizajne. */
enum class ClockAlignment {
    /** Iba čas na stred. */
    CENTER,

    /** Iba čas vľavo. */
    START,

    /** Čas vľavo, vpravo menším písmom deň a dátum. */
    START_WITH_DATE,

    /** Hodiny nad minútami (vľavo), ako veľké hodiny na zamykacej obrazovke. */
    STACKED,
}

/** Zobrazenie doplnku pod hodinami / pod počasím. */
enum class ExtraVisibility {
    /** Podľa veľkosti widgetu (4×2 / 4×3 / 4×4). */
    AUTO,
    SHOW,
    HIDE;

    fun resolve(auto: Boolean): Boolean = when (this) {
        AUTO -> auto
        SHOW -> true
        HIDE -> false
    }
}

/** Pre aké zariadenie sa widget rozvrhuje. */
/** Kde sa na widgete objaví hodinové prekvapenie. */
enum class FunPosition {
    BOTTOM_END,
    BOTTOM_CENTER,
    BOTTOM_START,
    TOP_END,
}

/** Sada ikon počasia vo widgete aj v okne s počasím. */
enum class IconSet {
    /** Pôvodné priestorové ikony (jediné animované). */
    CURRENT,

    /** Ploché farebné tvary bez tieňov. */
    FLAT,

    /** Tenké biele obrysy. */
    LINE,

    /** Lesklé retro ikony v duchu starých telefónov (vlastná kresba). */
    RETRO,
}

/** Nočný režim widgetu: od západu do východu slnka. */
enum class NightMode {
    OFF,

    /** Celý widget stlmený. */
    DIM,

    /** Červený odtieň (nerozbije nočné videnie) a mierne stlmenie. */
    RED,
}

enum class DeviceMode {
    /** Tablet, ak má displej najkratšiu stranu aspoň 600 dp. */
    AUTO,
    PHONE,

    /** Široký widget: hodiny vľavo, počasie a predpoveď vpravo vedľa nich. */
    TABLET,
}

@Serializable
data class WidgetSettings(
    val style: WidgetStyle = WidgetStyle.SIMPLE,
    val layout: WidgetLayout = WidgetLayout.STANDARD,
    val theme: WidgetThemeMode = WidgetThemeMode.GLASS,
    val use24h: Boolean = true,
    val clockFont: ClockFont = ClockFont.LOCKSCREEN,
    /** Horizontálne zúženie písma času (0.45–1.0). */
    val fontWidth: Float = ClockFont.LOCKSCREEN.defaultWidth,
    val customFontPath: String? = null,
    /** ARGB farba hodín. */
    val hourColor: Long = WHITE,
    /** ARGB farba minút. */
    val minuteColor: Long = PEACH,
    val showSeparator: Boolean = false,
    val alignment: ClockAlignment = ClockAlignment.START_WITH_DATE,
    val refreshIntervalMinutes: Int = 30,
    /** Fullscreen animácia počasia pri odomknutí (vyžaduje povolenie „Zobrazovať cez iné aplikácie"). */
    val unlockAnimation: Boolean = false,
    /**
     * Okamžitý čas po rozsvietení: malá služba drží proces pripravený, takže jednoduchý dizajn
     * má správny čas skôr, než sa plocha odomkne (inak čaká, kým systém aplikáciu zobudí).
     */
    val instantClock: Boolean = true,
    /** Aktuálne počasie pod hodinami (ikona, teplota, stav, miesto). */
    val showWeather: ExtraVisibility = ExtraVisibility.AUTO,
    /** Predpoveď na 3 dni. */
    val showForecast: ExtraVisibility = ExtraVisibility.AUTO,
    /** Pocitová teplota, vietor, vlhkosť. */
    val showDetails: ExtraVisibility = ExtraVisibility.AUTO,
    /** Iba hodiny – skryje všetky doplnky, hodiny vyplnia celý widget. */
    val clockOnly: Boolean = false,
    /** Veľkosť hodín voči najväčšej, aká sa zmestí (0.4–1.0). */
    val clockSize: Float = 1f,
    val deviceMode: DeviceMode = DeviceMode.AUTO,
    /**
     * Animácie aj vo widgete na ploche: živá ikona počasia a blikajúca dvojbodka.
     * Beží iba kým je plocha na displeji – launcher ich pri zhasnutí sám zastaví.
     */
    val homeAnimation: Boolean = false,
    /**
     * Hodinové prekvapenie: raz za hodinu sa vo voľnom mieste widgetu objaví animácia
     * (objavenie 2 s, 6 cyklov, zmiznutie 2 s). Iba pri zapnutom displeji.
     */
    val funAnimation: Boolean = true,
    val funPosition: FunPosition = FunPosition.BOTTOM_END,
    /** Výška animácie voči výške widgetu. */
    val funSize: Float = 0.55f,
    /** Dĺžka objavenia aj zmiznutia v sekundách. */
    val funFadeS: Float = 2f,
    val funCycles: Int = 6,
    /** Ako často sa prekvapenie prehrá (minúty, zarovnané na celé hodiny). */
    val funIntervalMin: Int = 60,
    /** Easter egg: [funTapCount] rýchlych ťuknutí na widget (mimo počasia) prehrá GIF hneď. */
    val funEasterEgg: Boolean = true,
    /** Počet rýchlych ťuknutí pre easter egg ([MIN_FUN_TAPS]–[MAX_FUN_TAPS]). */
    val funTapCount: Int = 3,
    /** Sada ikon počasia. */
    val iconSet: IconSet = IconSet.CURRENT,
    /** Doska (sklo) pod jednoduchým štýlom – preklápací štýl ju má vždy. */
    val simplePanel: Boolean = false,
    /** Farba dosky podľa počasia a dennej doby (svitanie, deň, západ, noc) – iba sklo. */
    val skyBackground: Boolean = false,
    /** Zaoblenie dosky voči predvolenému (0 = hranatá, 2 = dvojnásobné). */
    val panelCorner: Float = 1f,
    /** Krytie dosky voči predvolenému (0 = neviditeľná, 2 = dvojnásobne nepriehľadná). */
    val panelOpacity: Float = 1f,
    /** Farby hodín a minút z tapety (Material You, Android 12+). */
    val materialYou: Boolean = false,
    /**
     * Farby podľa tapety za widgetom: na svetlej tapete tmavé texty, farby hodín s dostatočným
     * kontrastom (ako hodiny na zamknutej obrazovke). Vypnuté = farby presne podľa nastavení.
     */
    val adaptToWallpaper: Boolean = true,
    val nightMode: NightMode = NightMode.OFF,
    /** Okno s počasím: farba pozadia (ARGB). Spoločné pre všetky widgety. */
    val detailBackground: Long = 0xFF000000,
    /** Okno s počasím: farba textu a čiar (ARGB). */
    val detailText: Long = 0xFFFFFFFF,
    /** Okno s počasím: krytie pozadia ([MIN_DETAIL_OPACITY]–1). */
    val detailOpacity: Float = 1f,
    /** Okno s počasím: rozmazanie plochy za oknom (0–1, Android 12+). */
    val detailBlur: Float = 0f,
    /**
     * Frekvencia animácií v aplikácii a pri odomknutí: 0 = Auto (podľa systému; ikony najviac
     * 60 snímok/s), inak pevná frekvencia v Hz, ktorú si okná vyžiadajú aj od displeja.
     */
    val animationHz: Int = 0,
) {
    /**
     * Vzhľad widgetu (štýl, font, farby, obsah…) prevzatý z [from]; správanie (aktualizácie,
     * GIF, animácia po odomknutí) ostáva z tohto objektu. Widget s vlastným nastavením má
     * vzhľad svoj a správanie spoločné.
     */
    fun withAppearanceOf(from: WidgetSettings) = copy(
        style = from.style,
        layout = from.layout,
        theme = from.theme,
        use24h = from.use24h,
        clockFont = from.clockFont,
        fontWidth = from.fontWidth,
        customFontPath = from.customFontPath,
        hourColor = from.hourColor,
        minuteColor = from.minuteColor,
        showSeparator = from.showSeparator,
        alignment = from.alignment,
        showWeather = from.showWeather,
        showForecast = from.showForecast,
        showDetails = from.showDetails,
        clockOnly = from.clockOnly,
        clockSize = from.clockSize,
        deviceMode = from.deviceMode,
        iconSet = from.iconSet,
        simplePanel = from.simplePanel,
        skyBackground = from.skyBackground,
        panelCorner = from.panelCorner,
        panelOpacity = from.panelOpacity,
        materialYou = from.materialYou,
        adaptToWallpaper = from.adaptToWallpaper,
        nightMode = from.nightMode,
    )

    /**
     * Iba to, čo ovplyvňuje widget na ploche: okno s počasím, interval sťahovania, animácia pri
     * odomknutí a frekvencia animácií sa vynulujú. Ich zmena tak widget neprekreslí (celé
     * prekreslenie ho na HyperOS vytvorí nanovo – zbytočné bliknutie a práca).
     */
    fun widgetRelevant() = copy(
        refreshIntervalMinutes = 0,
        unlockAnimation = false,
        instantClock = false,
        detailBackground = 0,
        detailText = 0,
        detailOpacity = 0f,
        detailBlur = 0f,
        animationHz = 0,
    )

    fun withFont(font: ClockFont, customPath: String? = customFontPath) =
        copy(clockFont = font, fontWidth = font.defaultWidth, customFontPath = customPath)

    companion object {
        const val WHITE = 0xFFFFFAF7L
        const val PEACH = 0xFFFFAD80L
        val REFRESH_INTERVALS = listOf(15, 20, 30)
        const val MIN_FONT_WIDTH = 0.45f
        const val MAX_FONT_WIDTH = 1f
        const val MIN_CLOCK_SIZE = 0.4f
        const val MAX_CLOCK_SIZE = 1f
        const val MIN_FUN_SIZE = 0.3f
        const val MAX_FUN_SIZE = 1f
        const val MIN_FUN_FADE_S = 0.5f
        const val MAX_FUN_FADE_S = 4f
        const val MIN_FUN_CYCLES = 1
        const val MAX_FUN_CYCLES = 10
        val FUN_INTERVALS = listOf(30, 60, 120, 180)
        const val MIN_FUN_TAPS = 2
        const val MAX_FUN_TAPS = 6
        const val MIN_PANEL_CORNER = 0f
        const val MAX_PANEL_CORNER = 2f
        const val MIN_PANEL_OPACITY = 0f
        const val MAX_PANEL_OPACITY = 2f
        const val MIN_DETAIL_OPACITY = 0.2f
        /** Najväčší polomer rozmazania za oknom s počasím (px pri detailBlur = 1). */
        const val MAX_DETAIL_BLUR_PX = 120

        private val json = Json { ignoreUnknownKeys = true }

        fun encode(settings: WidgetSettings): String = json.encodeToString(serializer(), settings)

        /** Neznáme/poškodené hodnoty → predvolené nastavenia. */
        fun decode(raw: String?): WidgetSettings =
            raw?.let { runCatching { json.decodeFromString(serializer(), it) }.getOrNull() } ?: WidgetSettings()
    }
}
