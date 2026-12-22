package sk.bucala.flipweather.homewidget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.os.Bundle
import android.util.SizeF
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.IdRes
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import sk.bucala.flipweather.WeatherDetailActivity
import sk.bucala.flipweather.BuildConfig
import sk.bucala.flipweather.R
import sk.bucala.flipweather.data.model.DailyForecast
import sk.bucala.flipweather.data.model.WeatherCondition
import sk.bucala.flipweather.data.model.WeatherSnapshot
import sk.bucala.flipweather.settings.ClockAlignment
import sk.bucala.flipweather.settings.NightMode
import sk.bucala.flipweather.settings.WidgetSettings
import sk.bucala.flipweather.settings.WidgetStyle
import sk.bucala.flipweather.ui.homewidget.Area
import sk.bucala.flipweather.ui.homewidget.Backdrop
import sk.bucala.flipweather.ui.homewidget.ClockImageLayout
import sk.bucala.flipweather.ui.homewidget.ClockTones
import sk.bucala.flipweather.ui.homewidget.ColorMath
import sk.bucala.flipweather.ui.homewidget.FlipHomeSpec
import sk.bucala.flipweather.ui.homewidget.Ink
import sk.bucala.flipweather.ui.homewidget.areas
import sk.bucala.flipweather.ui.homewidget.FontMetricsEm
import sk.bucala.flipweather.ui.homewidget.FunAnimation
import sk.bucala.flipweather.ui.homewidget.HomeAnimation
import sk.bucala.flipweather.ui.homewidget.HomeWidgetSpecs
import sk.bucala.flipweather.ui.homewidget.SimpleHomeSpec
import sk.bucala.flipweather.ui.homewidget.WidgetArrangement
import sk.bucala.flipweather.ui.homewidget.WidgetContent
import sk.bucala.flipweather.ui.homewidget.arrangementFor
import sk.bucala.flipweather.ui.homewidget.contentFor
import sk.bucala.flipweather.ui.homewidget.isTablet
import sk.bucala.flipweather.ui.homewidget.minTextDp
import sk.bucala.flipweather.ui.homewidget.drawFlipCardFace
import sk.bucala.flipweather.ui.homewidget.drawFlipCardOverlay
import sk.bucala.flipweather.ui.homewidget.drawGlassPanel
import sk.bucala.flipweather.ui.homewidget.drawStaticWeather
import sk.bucala.flipweather.ui.homewidget.drawWeatherLoopFrame
import sk.bucala.flipweather.ui.homewidget.renderImage
import sk.bucala.flipweather.ui.homewidget.widgetLayoutForHeight
import sk.bucala.flipweather.ui.homewidget.WidgetAppearance
import sk.bucala.flipweather.ui.homewidget.WidgetAppearance.withOpacity
import sk.bucala.flipweather.ui.theme.GlassColors
import sk.bucala.flipweather.ui.theme.WidgetPalettes
import sk.bucala.flipweather.ui.theme.WidgetThemeMode
import sk.bucala.flipweather.ui.weather.isAnimated
import sk.bucala.flipweather.ui.widget.WidgetLayout
import sk.bucala.flipweather.ui.widget.labelRes
import sk.bucala.flipweather.ui.widget.timeParts
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Zostaví RemoteViews widgetu pre všetky veľkosti, ktoré launcher môže použiť.
 *
 * - API 31+: mapa veľkosť → RemoteViews (launcher si vyberie presnú podľa aktuálnej mriežky),
 * - staršie: dvojica na šírku / na výšku.
 *
 * Čas jednoduchého dizajnu je bitmapa vo zvolenom fonte (každú minútu čiastočná aktualizácia),
 * preklápacie karty majú TextClock. Grafika (karty, sklo, ikony počasia) je predrenderovaná do bitmáp; celková pamäť bitmáp v jednom RemoteViews je
 * obmedzená, preto sa pri veľkých widgetoch sklo renderuje v polovičnom rozlíšení.
 */
internal object HomeWidgetRenderer {

    private const val MAX_SIZES = 4

    /** Výška živej snímky GIF-u (px) – jedna bitmapa na aktualizáciu, launcher ju zväčší. */
    private const val MAX_LIVE_FRAME_PX = 420

    fun build(
        context: Context,
        manager: AppWidgetManager,
        appWidgetId: Int,
        settings: WidgetSettings,
        snapshot: WeatherSnapshot?,
        today: LocalDate,
        funActive: Boolean = false,
        alt: Boolean = false,
        funLive: Boolean = false,
    ): RemoteViews {
        val options = manager.getAppWidgetOptions(appWidgetId)
        val sizes = sizesDp(options)
        if (settings.style == WidgetStyle.SIMPLE) {
            // Čas sa každú minútu obnovuje čiastočnou aktualizáciou ([clockTick]), ktorá sa spoľahlivo
            // zlúči iba s jednoduchým RemoteViews → jedno rozloženie pre aktuálnu orientáciu.
            return build(
                context, settings, snapshot, today, currentSize(context, sizes), bitmapBudgetBytes(context), funActive, alt, funLive,
                appWidgetId, landscape(context),
            )
        }
        val budget = bitmapBudgetBytes(context) / sizes.size
        // Každá veľkosť patrí jednej orientácii – pod widgetom je po otočení iná časť tapety.
        val landscape = orientations(context, sizes)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && sizes.size > 1) {
            return RemoteViews(
                sizes.associateWith { build(context, settings, snapshot, today, it, budget, funActive, alt, appWidgetId = appWidgetId, landscape = landscape.getValue(it)) },
            )
        }
        if (sizes.size == 2) {
            // Pred API 31: konštruktor (na šírku, na výšku).
            return RemoteViews(
                build(context, settings, snapshot, today, sizes[1], budget, funActive, alt, appWidgetId = appWidgetId, landscape = true),
                build(context, settings, snapshot, today, sizes[0], budget, funActive, alt, appWidgetId = appWidgetId, landscape = false),
            )
        }
        return build(context, settings, snapshot, today, sizes.first(), budget, funActive, alt, appWidgetId = appWidgetId, landscape = landscape(context))
    }

    /** Displej je práve na šírku. */
    private fun landscape(context: Context): Boolean =
        context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    /**
     * Orientácia každej veľkosti z mapy: najširšie patria k displeju na šírku, najužšie na výšku
     * (rovnako ako [currentSize]). Jediná veľkosť = aktuálna orientácia.
     */
    private fun orientations(context: Context, sizes: List<SizeF>): Map<SizeF, Boolean> {
        val aspects = sizes.map { it.width / it.height }
        val min = aspects.min()
        val max = aspects.max()
        if (max - min < 0.05f) return sizes.associateWith { landscape(context) }
        val mid = (min + max) / 2f
        return sizes.associateWith { it.width / it.height > mid }
    }

    /**
     * Widget pre pevnú veľkosť [sizeDp] bez ťukov – skutočný náhľad v nastaveniach, pri pridaní
     * widgetu a v šetriči obrazovky (RemoteViews sa aplikujú priamo v aplikácii).
     */
    fun buildPreview(
        context: Context,
        settings: WidgetSettings,
        snapshot: WeatherSnapshot?,
        sizeDp: SizeF,
        today: LocalDate = LocalDate.now(),
        /** Tapeta za widgetom (nastavenia); null = farby presne podľa nastavení (šetrič obrazovky). */
        backdrop: BackdropSampler? = null,
    ): RemoteViews {
        val ctx = renderContext(context, settings, snapshot, today, sizeDp, bitmapBudgetBytes(context), interactive = false, backdrop = backdrop)
        return when (settings.style) {
            WidgetStyle.SIMPLE -> ctx.simple(sizeDp)
            WidgetStyle.FLIP -> ctx.flip(sizeDp)
        }
    }

    /**
     * Čiastočná aktualizácia jednoduchého dizajnu s novým časom (volá sa každú minútu).
     * Null, ak widget nemá jednoduchý dizajn alebo sa medzitým zmenila jeho veľkosť/orientácia
     * oproti poslednému úplnému vykresleniu – vtedy treba widget prekresliť celý.
     */
    fun clockTick(
        context: Context,
        manager: AppWidgetManager,
        appWidgetId: Int,
        settings: WidgetSettings,
        snapshot: WeatherSnapshot?,
        today: LocalDate,
        renderedSize: SizeF?,
        alt: Boolean,
        /** Rozloženie posledného úplného vykreslenia (null = neznáme). */
        renderedLayout: Int? = null,
    ): RemoteViews? {
        if (settings.style != WidgetStyle.SIMPLE) return null
        val size = currentSize(context, sizesDp(manager.getAppWidgetOptions(appWidgetId)))
        if (size != renderedSize) return null
        return renderContext(context, settings, snapshot, today, size, 0L, alt = alt, appWidgetId = appWidgetId, landscape = landscape(context))
            .simpleClockOnly(size, renderedLayout)
    }

    /** Kam a v akej veľkosti posielať živé snímky GIF-u (jednoduchý dizajn), null = nedá sa. */
    data class FunLivePlan(
        val layoutId: Int,
        val heightPx: Int,
        val size: SizeF,
        val left: Int,
        val top: Int,
        val widthPx: Float,
        val boxHeightPx: Float,
    )

    fun funLivePlan(
        context: Context,
        manager: AppWidgetManager,
        appWidgetId: Int,
        settings: WidgetSettings,
        snapshot: WeatherSnapshot?,
        today: LocalDate,
        alt: Boolean,
    ): FunLivePlan? {
        if (settings.style != WidgetStyle.SIMPLE || FunFrames.count(context) == 0) return null
        val size = currentSize(context, sizesDp(manager.getAppWidgetOptions(appWidgetId)))
        return renderContext(context, settings, snapshot, today, size, 0L, alt = alt, appWidgetId = appWidgetId, landscape = landscape(context))
            .funLivePlan(size)
    }

    /**
     * Čiastočná aktualizácia, ktorá pripraví vrstvu živých snímok (miesto, rozmer, zatiaľ
     * neviditeľná) – bez celého prekreslenia, takže launcher widget nevytvára nanovo a nebliká.
     */
    fun funLiveSetup(context: Context, plan: FunLivePlan): RemoteViews =
        RemoteViews(context.packageName, plan.layoutId).apply {
            val w = plan.widthPx.roundToInt().coerceAtLeast(1)
            val h = plan.boxHeightPx.roundToInt().coerceAtLeast(1)
            setViewPadding(R.id.fun_live_holder, plan.left, plan.top, 0, 0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setViewLayoutWidth(R.id.fun_live, w.toFloat(), TypedValue.COMPLEX_UNIT_PX)
                setViewLayoutHeight(R.id.fun_live, h.toFloat(), TypedValue.COMPLEX_UNIT_PX)
            }
            setBoolean(R.id.fun_live, "setAdjustViewBounds", true)
            setInt(R.id.fun_live, "setMinimumWidth", w)
            setInt(R.id.fun_live, "setMinimumHeight", h)
            setInt(R.id.fun_live, "setMaxWidth", w)
            setInt(R.id.fun_live, "setMaxHeight", h)
            setInt(R.id.fun_live, "setImageAlpha", 0)
            setViewVisibility(R.id.fun_live_holder, View.VISIBLE)
        }

    /** Koniec živých snímok: vrstva preč (bez celého prekreslenia). */
    fun funLiveHide(context: Context, plan: FunLivePlan): RemoteViews =
        RemoteViews(context.packageName, plan.layoutId).apply {
            setInt(R.id.fun_live, "setImageAlpha", 0)
            setViewVisibility(R.id.fun_live_holder, View.GONE)
        }

    /** Čiastočná aktualizácia s jednou snímkou GIF-u (bitmapa + priehľadnosť 0..255). */
    fun funLiveFrame(context: Context, plan: FunLivePlan, bitmap: android.graphics.Bitmap?, alpha: Int): RemoteViews =
        RemoteViews(context.packageName, plan.layoutId).apply {
            if (bitmap != null) setImageViewBitmap(R.id.fun_live, bitmap)
            setInt(R.id.fun_live, "setImageAlpha", alpha.coerceIn(0, 255))
        }

    /** Veľkosť, pre ktorú [build] vykreslí jednoduchý dizajn. */
    fun renderedSize(context: Context, manager: AppWidgetManager, appWidgetId: Int): SizeF =
        currentSize(context, sizesDp(manager.getAppWidgetOptions(appWidgetId)))

    /**
     * Pre čo je widget vykreslený: veľkosti od launchera, orientácia, štart zariadenia a verzia.
     * Iný kľúč = treba ho vykresliť celý. (Po reštarte zariadenia systém obsah widgetu zahodí –
     * čiastočná aktualizácia s časom by sa stala celým jeho obsahom.)
     */
    fun sizesKey(context: Context, manager: AppWidgetManager, appWidgetId: Int): String {
        val boot = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, 0)
        return "$boot|${BuildConfig.VERSION_CODE}|${landscape(context)}|${sizesDp(manager.getAppWidgetOptions(appWidgetId))}"
    }

    /** Na výšku najužšia, na šírku najširšia z veľkostí, ktoré launcher hlási. */
    private fun currentSize(context: Context, sizes: List<SizeF>): SizeF {
        val landscape = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        return if (landscape) sizes.maxBy { it.width / it.height } else sizes.minBy { it.width / it.height }
    }

    /** Veľkosti widgetu v dp. Prvá = na výšku. */
    private fun sizesDp(options: Bundle?): List<SizeF> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val exact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                options?.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF::class.java)
            } else {
                @Suppress("DEPRECATION")
                options?.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES)
            }
            if (!exact.isNullOrEmpty()) return exact.filter { it.width > 0 && it.height > 0 }.distinct().take(MAX_SIZES)
        }
        val minW = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) ?: 0
        val maxW = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH) ?: 0
        val minH = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT) ?: 0
        val maxH = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT) ?: 0
        if (minW <= 0 || maxH <= 0) return listOf(SizeF(DEFAULT_WIDTH_DP, DEFAULT_HEIGHT_DP))
        // Konvencia launcherov: na výšku = (minWidth × maxHeight), na šírku = (maxWidth × minHeight).
        return listOf(SizeF(minW.toFloat(), maxH.toFloat()), SizeF(maxW.toFloat(), minH.toFloat())).distinct()
    }

    private const val DEFAULT_WIDTH_DP = 320f
    private const val DEFAULT_HEIGHT_DP = 200f

    /** Limit launchera: 1.5 × plocha displeja × 4 B; necháme si rezervu. */
    private fun bitmapBudgetBytes(context: Context): Long {
        val dm = context.resources.displayMetrics
        return (dm.widthPixels.toLong() * dm.heightPixels * 4 * 1.5 * 0.7).toLong()
    }

    private fun build(
        context: Context,
        settings: WidgetSettings,
        snapshot: WeatherSnapshot?,
        today: LocalDate,
        sizeDp: SizeF,
        budgetBytes: Long,
        funActive: Boolean,
        alt: Boolean,
        funLive: Boolean = false,
        appWidgetId: Int? = null,
        landscape: Boolean = false,
    ): RemoteViews {
        val ctx = renderContext(
            context, settings, snapshot, today, sizeDp, budgetBytes, funActive, alt,
            funLive = funLive, appWidgetId = appWidgetId, landscape = landscape,
        )
        return when (settings.style) {
            WidgetStyle.SIMPLE -> ctx.simple(sizeDp)
            WidgetStyle.FLIP -> ctx.flip(sizeDp)
        }
    }

    private fun renderContext(
        context: Context,
        settings: WidgetSettings,
        snapshot: WeatherSnapshot?,
        today: LocalDate,
        sizeDp: SizeF,
        budgetBytes: Long,
        funActive: Boolean = false,
        alt: Boolean = false,
        interactive: Boolean = true,
        funLive: Boolean = false,
        appWidgetId: Int? = null,
        landscape: Boolean = false,
        backdrop: BackdropSampler? = null,
    ): RenderContext {
        val dm = context.resources.displayMetrics
        val config = context.resources.configuration
        val tablet = isTablet(settings.deviceMode, config.smallestScreenWidthDp)
        val locale = config.locales[0] ?: Locale.getDefault()
        val sampler = when {
            !settings.adaptToWallpaper -> null
            backdrop != null -> backdrop
            appWidgetId != null -> runCatching { BackdropSampler.of(context, appWidgetId, sizeDp, landscape) }.getOrNull()
            else -> null
        }
        return RenderContext(
            context,
            WidgetColors.resolve(context, settings),
            snapshot,
            today,
            locale,
            budgetBytes,
            minTextDp(tablet) * dm.density,
            tablet,
            funActive,
            alt,
            interactive,
            funLive,
            appWidgetId,
            sampler,
        )
    }

    private class RenderContext(
        val context: Context,
        val settings: WidgetSettings,
        val snapshot: WeatherSnapshot?,
        val today: LocalDate,
        val locale: Locale,
        val budgetBytes: Long,
        val minTextPx: Float,
        val tablet: Boolean,
        /** Práve prebieha hodinové prekvapenie → pridať jeho snímky. */
        val funActive: Boolean,
        /** Ktorá z dvoch identických kópií rozloženia (viď HomeWidgets.update). */
        val alt: Boolean,
        /** False = náhľad v aplikácii: bez ťukov (nič sa neotvára). */
        val interactive: Boolean,
        /** GIF neprehráva ViewFlipper, ale aplikácia posiela snímky do `fun_live` ([funLiveFrame]). */
        val funLive: Boolean = false,
        /** Widget na ploche (null = náhľad). */
        val appWidgetId: Int? = null,
        /** Tapeta za widgetom; null = farby presne podľa nastavení. */
        val sampler: BackdropSampler? = null,
    ) {
        val now: LocalDateTime = LocalDateTime.now()
        val sun = WidgetAppearance.sunTimes(snapshot, now.toLocalDate())

        /** Nočný režim, ak práve platí (inak null). */
        val night: NightMode? = settings.nightMode.takeIf { WidgetAppearance.nightActive(settings, now.toLocalTime(), sun) }
        private val red = night == NightMode.RED

        /** Farba textu (v červenom nočnom režime prefarbená). */
        fun tc(argb: Int): Int = if (red) WidgetAppearance.redTint(argb) else argb

        /** Sklo dosky: téma, prípadne farba oblohy, a krytie z nastavení. */
        fun glass(theme: WidgetThemeMode, forceSky: Boolean = false): GlassColors {
            val base = WidgetPalettes.of(theme).glass
            val sky = settings.skyBackground && (theme == WidgetThemeMode.GLASS || forceSky)
            val colored = if (sky) {
                WidgetAppearance.skyGlass(base, WidgetAppearance.skyColors(snapshot?.current?.condition, now.toLocalTime(), sun))
            } else {
                base
            }
            return colored.withOpacity(settings.panelOpacity)
        }

        /** Ťuk iba mimo náhľadu. */
        fun RemoteViews.click(@IdRes id: Int, intent: PendingIntent?) {
            if (interactive) setOnClickPendingIntent(id, intent)
        }

        /** Nočný režim na koreni widgetu (stlmenie celého obsahu). */
        fun RemoteViews.nightRoot(@IdRes root: Int) {
            setFloat(root, "setAlpha", night?.let(WidgetAppearance::nightAlpha) ?: 1f)
        }

        /** Červený nočný režim: obrázok prefarbený podľa jasu do červenej. */
        fun tint(bitmap: Bitmap): Bitmap {
            if (!red) return bitmap
            val out = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
            val matrix = ColorMatrix(
                floatArrayOf(
                    0.30f, 0.59f, 0.11f, 0f, 40f,
                    0.03f, 0.06f, 0.01f, 0f, 0f,
                    0.015f, 0.03f, 0.005f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f,
                ),
            )
            android.graphics.Canvas(out).drawBitmap(bitmap, 0f, 0f, Paint().apply { colorFilter = ColorMatrixColorFilter(matrix) })
            out.density = bitmap.density
            return out
        }

        val density = Density(context.resources.displayMetrics.density)
        val densityDpi = context.resources.displayMetrics.densityDpi
        val hourPattern = if (settings.use24h) "HH" else "hh"

        /** Najbližšie dni po dnešku – po polnoci je prvý deň z cache už „dnes". */
        val upcoming: List<DailyForecast> = snapshot?.forecast.orEmpty().filter { it.date.isAfter(today) }.take(3)

        // ------------------------------------------------------------------------- jednoduchý

        private class SimpleFrame(
            val spec: SimpleHomeSpec,
            val layout: WidgetLayout,
            val widthPx: Float,
            val metrics: FontMetricsEm,
            val datePattern: String,
            val look: SimpleLook,
            /** Rozloženie: tmavá varianta (svetlý tieň textov) na svetlej tapete. */
            val layoutId: Int,
        )

        /** Farby jednoduchého dizajnu na tapete za ním. */
        private class SimpleLook(val hour: Int, val minute: Int, val clockShadow: Int, val ink: Ink)

        /**
         * Čo je za hodinami a za doplnkami: vzorka tapety (pod voliteľnou doskou) → farby hodín
         * s dostatočným kontrastom a svetlé alebo tmavé texty. Bez tapety farby z nastavení.
         */
        private fun simpleLook(spec: SimpleHomeSpec, widthPx: Float, heightPx: Float): SimpleLook {
            val s = sampler ?: return SimpleLook(settings.hourColor.toInt(), settings.minuteColor.toInt(), ClockTones.DARK_SHADOW, Ink.LIGHT)
            val areas = spec.areas(widthPx, heightPx)
            val panel = if (settings.simplePanel) panelFill(glass(settings.theme, forceSky = true)) else null
            fun backdrop(area: Area): Backdrop = s.at(area).let { if (panel != null) it.under(panel) else it }
            val clock = backdrop(areas.clock)
            val extras = areas.extras?.let(::backdrop) ?: clock
            val (hour, minute) = clockColors(clock)
            return SimpleLook(hour, minute, ClockTones.shadowFor(hour), Ink.on(extras))
        }

        /** Priemerná farba skla dosky (prechod dvoch farieb). */
        private fun panelFill(glass: GlassColors): Int = ColorMath.mix(glass.fill.map { it.toArgb() })

        /** Farby hodín čitateľné na [backdrop]; Material You na svetlom pozadí berie tmavšie tóny palety. */
        private fun clockColors(backdrop: Backdrop): Pair<Int, Int> {
            val tones = if (backdrop.light) WidgetColors.lightBackdropTones(context, settings) else null
            val hour = tones?.first ?: settings.hourColor.toInt()
            val minute = tones?.second ?: settings.minuteColor.toInt()
            return ClockTones.readable(hour, backdrop) to ClockTones.readable(minute, backdrop)
        }

        /** Farby textov preklápacích kariet: na doske ([glass]) a v docku s predpoveďou. */
        private class FlipLook(val glass: Ink, val dock: Ink)

        private fun flipLook(spec: FlipHomeSpec, widthPx: Float, heightPx: Float, glass: GlassColors): FlipLook {
            val themed = Ink(glass.text.toArgb(), glass.secondaryText.toArgb(), dark = false)
            val s = sampler ?: return FlipLook(themed, themed)
            val fill = panelFill(glass)
            val areas = spec.areas(widthPx, heightPx)
            // Svetlé texty ostávajú vo farbách témy; tmavé iba tam, kde je doska na tapete svetlá.
            fun ink(area: Area) = Ink.on(s.at(area).under(fill)).let { if (it.dark) it else themed }
            val top = ink(areas.clock)
            return FlipLook(top, areas.extras?.let(::ink) ?: top)
        }

        private fun simpleFrame(sizeDp: SizeF): SimpleFrame {
            val dm = context.resources.displayMetrics
            val widthPx = sizeDp.width * dm.density
            val heightPx = sizeDp.height * dm.density
            val layout = widgetLayoutForHeight(sizeDp.height, tablet)
            val content = settings.contentFor(layout)
            val arrangement = arrangementFor(tablet, sizeDp.width, sizeDp.height, content)
            val datePattern = android.text.format.DateFormat.getBestDateTimePattern(locale, "dM")
            val metrics = WidgetFonts.simpleMetrics(context, settings.clockFont, settings.customFontPath, locale, datePattern)
            val spec = HomeWidgetSpecs.simple(
                widthPx = widthPx,
                heightPx = heightPx,
                layout = layout,
                alignment = settings.alignment,
                showSeparator = settings.showSeparator,
                widthScale = settings.fontWidth,
                metrics = metrics,
                // Čas je bitmapa orezaná na výšku číslic na každej verzii Androidu.
                canCrop = true,
                minTextPx = minTextPx,
                content = content,
                arrangement = arrangement,
                clockSize = settings.clockSize,
                tablet = tablet,
            )
            val look = simpleLook(spec, widthPx, heightPx)
            val layoutId = WidgetFonts.simpleLayout(wide = spec.arrangement == WidgetArrangement.ROW, alt = alt, dark = look.ink.dark)
            return SimpleFrame(spec, layout, widthPx, metrics, datePattern, look, layoutId)
        }

        /**
         * Iba nový čas (čiastočná aktualizácia každú minútu). Null, ak by mal widget teraz iné
         * rozloženie ako pri poslednom úplnom vykreslení (napr. svetlé ↔ tmavé texty podľa tapety) –
         * čiastočná aktualizácia s iným rozložením by launcher prinútila nafúknuť prázdny widget.
         */
        fun simpleClockOnly(sizeDp: SizeF, renderedLayout: Int? = null): RemoteViews? {
            val frame = simpleFrame(sizeDp)
            if (renderedLayout != null && renderedLayout != frame.layoutId) return null
            val rv = RemoteViews(context.packageName, frame.layoutId)
            clockImage(rv, frame)
            return rv
        }

        fun funLivePlan(sizeDp: SizeF): FunLivePlan {
            val frame = simpleFrame(sizeDp)
            val place = funPlace(frame.widthPx, sizeDp.height * context.resources.displayMetrics.density)
            return FunLivePlan(
                frame.layoutId,
                // Jedna snímka na aktualizáciu – stačí rozumné rozlíšenie, ImageView ju roztiahne.
                place.height.roundToInt().coerceIn(1, MAX_LIVE_FRAME_PX),
                sizeDp,
                place.left.roundToInt().coerceAtLeast(0),
                place.top.roundToInt().coerceAtLeast(0),
                place.width,
                place.height,
            )
        }

        private fun funPlace(widthPx: Float, heightPx: Float): androidx.compose.ui.geometry.Rect {
            val edge = widthPx * HomeWidgetSpecs.EDGE_FRACTION
            return FunAnimation.placement(widthPx, heightPx, FunFrames.aspect(context), settings.funPosition, settings.funSize, edge)
        }

        /** Čas, deň a dátum ako bitmapy; dvojbodka zvlášť vo ViewFlipperi (blikanie). */
        private fun clockImage(rv: RemoteViews, frame: SimpleFrame) {
            val spec = frame.spec
            val now = LocalDateTime.now()
            val time = timeParts(now.toLocalTime(), settings.use24h, secondsDemo = false)
            val texts = ClockImages.ClockTexts(
                hours = time.left,
                minutes = time.right,
                amPm = time.amPm,
                day = now.dayOfWeek.getDisplayName(TextStyle.FULL, locale).uppercase(locale),
                date = now.format(DateTimeFormatter.ofPattern(frame.datePattern, locale)),
            )
            val rendered = ClockImages.clock(
                spec = spec,
                typeface = WidgetFonts.simpleTypeface(context, settings.clockFont, settings.customFontPath),
                capHeightEm = frame.metrics.capHeight,
                texts = texts,
                hourColor = frame.look.hour,
                minuteColor = frame.look.minute,
                showSeparator = settings.showSeparator,
                center = settings.alignment == ClockAlignment.CENTER,
                shadow = frame.look.clockShadow,
            )
            val l = rendered.layout
            rv.bitmapExact(R.id.clock_image, rendered.clock)
            // Okraje bitmapy (tieň, diakritika) presahujú do okolia → obsah zaberá presne výšku hodín.
            val crop = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            if (crop) rv.margins(R.id.clock_image, -l.padStart, -l.padTop, -l.padEnd, -l.padBottom)

            val separator = rendered.separator
            val blink = separator != null && settings.homeAnimation
            rv.setViewVisibility(R.id.clock_separator_blink, if (separator != null) View.VISIBLE else View.GONE)
            if (separator != null && l.separatorX != null) {
                rv.bitmapExact(R.id.clock_separator, separator)
                rv.bitmapExact(R.id.clock_separator_off, separator)
                val left = l.separatorX - ClockImageLayout.SHADOW_PAD - if (crop) l.padStart else 0f
                rv.setViewPadding(R.id.clock_separator_blink, left.roundToInt().coerceAtLeast(0), 0, 0, 0)
                if (crop) rv.margins(R.id.clock_separator_blink, 0f, -l.padTop, 0f, -l.padBottom)
            }
            // Bez animácií sú obe kópie viditeľné, takže ani oneskorené prepnutie nič nezmení.
            rv.setFloat(R.id.clock_separator_off, "setAlpha", if (blink) 0f else 1f)
            rv.setInt(R.id.clock_separator_blink, "setFlipInterval", if (blink) HomeAnimation.BLINK_MS else HomeAnimation.NEVER_MS)
        }

        fun simple(sizeDp: SizeF): RemoteViews {
            val frame = simpleFrame(sizeDp)
            val spec = frame.spec
            val layout = frame.layout
            val widthPx = frame.widthPx
            val row = spec.arrangement == WidgetArrangement.ROW
            val rv = RemoteViews(context.packageName, frame.layoutId)
            val ink = frame.look.ink
            val center = settings.alignment == ClockAlignment.CENTER
            val horizontal = if (center) Gravity.CENTER_HORIZONTAL else Gravity.START

            val edge = (widthPx * HomeWidgetSpecs.EDGE_FRACTION).roundToInt()
            rv.setViewPadding(R.id.widget_root, edge, 0, edge, 0)
            rv.setInt(R.id.widget_root, "setGravity", Gravity.CENTER_VERTICAL or if (row) Gravity.START else horizontal)
            rv.setInt(R.id.clock_block, "setGravity", horizontal)
            if (row) {
                // Stĺpec hodín má pevnú šírku, aby sa doplnky vpravo nehýbali s časom.
                rv.setInt(R.id.clock_block, "setMinimumWidth", spec.clockColumnPx.roundToInt())
                rv.setViewPadding(R.id.extras_column, spec.columnGapPx.roundToInt(), 0, 0, 0)
            }
            simplePanel(rv, sizeDp)
            clockImage(rv, frame)
            rv.setDisplayedChild(R.id.clock_separator_blink, 0)
            // Ťuk na hodiny prejde na koreň widgetu (bez vlastného ťuku): systém tak k nemu pridá
            // obdĺžnik celého widgetu – z neho sa učí poloha widgetu na ploche (farby podľa tapety).

            // Aktuálne počasie.
            rv.setViewVisibility(R.id.weather_row, if (spec.weatherVisible) View.VISIBLE else View.GONE)
            if (spec.weatherVisible) {
                rv.setViewPadding(R.id.weather_row, 0, spec.weatherTopPx.roundToInt(), 0, 0)
                rv.textPx(R.id.weather_label, spec.labelPx)
                val current = snapshot?.current
                if (current != null) {
                    rv.weatherIcon(spec.iconPx, current.condition, current.isDay, right = (spec.iconPx * 0.12f).roundToInt())
                    val (temp, tempLayout) = ClockImages.text(
                        "${current.temperatureC.roundToInt()}°C",
                        WidgetFonts.simpleTypeface(context, settings.clockFont, settings.customFontPath),
                        spec.tempPx,
                        spec.widthScale,
                        frame.metrics.capHeight,
                        ink.text,
                        ClockTones.shadowFor(ink.text),
                    )
                    rv.bitmapExact(R.id.weather_temp, temp)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val p = tempLayout.pad
                        rv.margins(R.id.weather_temp, -p, -p, -p, -p)
                    }
                    val separator = if (spec.labelLines > 1) "\n" else " · "
                    rv.setInt(R.id.weather_label, "setMaxLines", spec.labelLines)
                    rv.setTextViewText(R.id.weather_label, "${context.getString(current.condition.labelRes())}$separator${placeName()}")
                } else {
                    rv.noWeatherIcon()
                    rv.setViewVisibility(R.id.weather_temp, View.GONE)
                    rv.setTextViewText(R.id.weather_label, context.getString(R.string.widget_no_weather))
                }
            }

            // Predpoveď.
            val showForecast = spec.forecastVisible && upcoming.isNotEmpty()
            rv.setViewVisibility(R.id.forecast_row, if (showForecast) View.VISIBLE else View.GONE)
            if (showForecast) {
                rv.setViewPadding(R.id.forecast_row, 0, spec.forecastTopPx.roundToInt(), 0, 0)
                FORECAST.forEachIndexed { i, ids ->
                    val day = upcoming.getOrNull(i)
                    rv.setViewVisibility(ids.column, if (day != null) View.VISIBLE else View.INVISIBLE)
                    if (day == null) return@forEachIndexed
                    val gap = (spec.forecastIconPx * 0.1f).roundToInt()
                    rv.image(
                        ids.icon, spec.forecastIconPx, spec.forecastIconPx,
                        padEnd = if (spec.forecastStacked) 0 else gap,
                        padBottom = if (spec.forecastStacked) gap else 0,
                    ) {
                        drawStaticWeather(day.condition, isDay = true, set = settings.iconSet)
                    }
                    rv.setTextViewText(ids.day, shortDay(day))
                    rv.setTextViewText(ids.temp, dayTemperature(day, layout))
                    rv.textPx(ids.day, spec.forecastTextPx)
                    rv.textPx(ids.temp, spec.forecastTextPx * 1.1f)
                }
            }
            details(rv, visible = spec.detailsVisible, textPx = spec.detailsTextPx, paddingTop = spec.detailsTopPx, color = ink.secondary)
            // Biele alebo tmavé podľa tapety za doplnkami (v červenom nočnom režime prefarbené).
            rv.setTextColor(R.id.weather_label, tc(ink.text))
            FORECAST.forEach { ids ->
                rv.setTextColor(ids.day, tc(ink.secondary))
                rv.setTextColor(ids.temp, tc(ink.text))
            }
            // Ťuk kdekoľvek mimo počasia = easter egg (aplikácia sa z widgetu neotvára).
            rv.click(R.id.widget_root, clockIntent())
            rv.funAnimation(frame.widthPx, sizeDp.height * context.resources.displayMetrics.density)
            // Ťuk na počasie / predpoveď otvorí okno s kompletným počasím.
            rv.click(R.id.weather_row, weatherIntent())
            rv.click(R.id.forecast_row, weatherIntent())
            rv.nightRoot(R.id.widget_frame)
            return rv
        }

        /** Voliteľná doska (sklo) pod jednoduchým štýlom – cez celý widget. */
        private fun simplePanel(rv: RemoteViews, sizeDp: SizeF) {
            if (!settings.simplePanel) {
                rv.setViewVisibility(R.id.simple_panel, View.GONE)
                return
            }
            val dm = context.resources.displayMetrics
            val w = sizeDp.width * dm.density
            val h = sizeDp.height * dm.density
            val scale = if (w * h * 4 > budgetBytes / 3) 0.5f else 1f
            val glass = glass(settings.theme, forceSky = true)
            val corner = minOf(w, h) * 0.12f * settings.panelCorner
            rv.image(R.id.simple_panel, w, h, scale) { drawGlassPanel(glass, corner * scale) }
        }

        // ------------------------------------------------------------------------- preklápací

        fun flip(sizeDp: SizeF): RemoteViews {
            val scale = context.resources.displayMetrics.density
            val widthPx = sizeDp.width * scale
            val heightPx = sizeDp.height * scale
            val layout = widgetLayoutForHeight(sizeDp.height, tablet)
            val content = settings.contentFor(layout)
            val arrangement = arrangementFor(tablet, sizeDp.width, sizeDp.height, content)
            val spec = HomeWidgetSpecs.flip(widthPx, heightPx, layout, WidgetFonts.flipMetrics(locale), content, arrangement, settings.clockSize)
            val row = spec.dockRows
            val palette = WidgetPalettes.of(settings.theme)
            val glass = glass(settings.theme)
            val look = flipLook(spec, widthPx, heightPx, glass)
            val rv = RemoteViews(context.packageName, WidgetFonts.flipLayout(wide = row, alt = alt, dark = look.glass.dark))
            val corner = spec.glassCorner * settings.panelCorner
            val cardWpx = spec.cardW.roundToInt()
            val cardHpx = spec.cardH.roundToInt()

            // Sklenená doska (pri nedostatku pamäte v polovičnom rozlíšení, ImageView ju roztiahne).
            val fullBytes = ((spec.glassW * spec.glassH + spec.dockW * spec.dockH) * 4).toLong()
            val glassScale = if (fullBytes > budgetBytes / 2) 0.5f else 1f
            rv.image(R.id.glass_bg, spec.glassW, spec.glassH, glassScale) { drawGlassPanel(glass, corner * glassScale) }

            // Karty: spodná vrstva, TextClock s číslicami, horná vrstva so štrbinou a pántmi.
            rv.setViewPadding(R.id.cards_row, 0, spec.pad.roundToInt(), 0, 0)
            val face = bitmap(spec.cardW, spec.cardH) { drawFlipCardFace(palette.card) }
            val overlay = bitmap(spec.cardW, spec.cardH) { drawFlipCardOverlay(palette.card) }
            for ((card, clock, pattern) in listOf(
                Triple(CardIds(R.id.card_hours_face, R.id.card_hours_overlay), R.id.clock_hours, hourPattern),
                Triple(CardIds(R.id.card_minutes_face, R.id.card_minutes_overlay), R.id.clock_minutes, "mm"),
            )) {
                rv.setImageViewBitmap(card.face, face)
                rv.setImageViewBitmap(card.overlay, overlay)
                rv.clock(clock, pattern)
                rv.setInt(clock, "setWidth", cardWpx)
                rv.setInt(clock, "setHeight", cardHpx)
                rv.textPx(clock, spec.digitFontPx)
                rv.setTextColor(clock, tc(palette.card.digit.toArgb()))
                rv.setViewPadding(clock, 0, spec.digitPaddingTop.roundToInt(), 0, 0)
            }
            rv.setInt(R.id.cards_gap, "setWidth", spec.cardGap.roundToInt())
            rv.setViewVisibility(R.id.clock_ampm, if (settings.use24h) View.GONE else View.VISIBLE)
            rv.clock(R.id.clock_ampm, "a")
            rv.textPx(R.id.clock_ampm, spec.cardH * 0.1f)
            rv.setTextColor(R.id.clock_ampm, tc(palette.card.digit.toArgb()))
            rv.setViewPadding(
                R.id.clock_ampm,
                (spec.cardW * 0.1f).roundToInt(), 0, 0, (spec.cardH * 0.1f).roundToInt(),
            )
            // Ťuk na karty prejde na koreň widgetu (obdĺžnik celého widgetu → poloha na ploche).

            // Hero ikona – nakreslená PO kartách, prekrýva ich spodnú tretinu – a texty pod kartami.
            val current = snapshot?.current
            val weather = if (spec.heroVisible) View.VISIBLE else View.GONE
            rv.setViewVisibility(R.id.info_left, weather)
            rv.setViewVisibility(R.id.info_right, weather)
            if (spec.heroVisible && current != null) {
                rv.weatherIcon(spec.heroSize, current.condition, current.isDay, top = spec.heroTop.roundToInt())
            } else {
                rv.noWeatherIcon()
            }
            if (spec.heroVisible) {
                // Ľavý stĺpec: mesto + stav; pravý: dátum, deň, teplota.
                val side = spec.sideColumnW.roundToInt()
                rv.setViewPadding(R.id.info_left, spec.pad.roundToInt(), (spec.infoTop + spec.cardH * 0.06f).roundToInt(), 0, 0)
                rv.setViewPadding(R.id.info_right, 0, spec.infoTop.roundToInt(), spec.pad.roundToInt(), 0)
                rv.setTextViewText(R.id.weather_city, if (snapshot != null) placeName() else "")
                rv.setTextViewText(
                    R.id.weather_condition,
                    current?.let { context.getString(it.condition.labelRes()) } ?: context.getString(R.string.widget_no_weather),
                )
                rv.setTextViewText(R.id.weather_temp, current?.let { "${it.temperatureC.roundToInt()}°C" } ?: "--°")
                rv.textPx(R.id.weather_city, spec.cityPx)
                rv.textPx(R.id.weather_condition, spec.conditionPx)
                rv.textPx(R.id.clock_date, spec.datePx)
                rv.textPx(R.id.clock_day, spec.datePx)
                rv.textPx(R.id.weather_temp, spec.tempPx)
                rv.clock(R.id.clock_date, android.text.format.DateFormat.getBestDateTimePattern(locale, "dMMMM"))
                rv.clock(R.id.clock_day, "EEEE")
                for (id in listOf(R.id.weather_city, R.id.weather_condition, R.id.clock_date, R.id.clock_day, R.id.weather_temp)) {
                    rv.setInt(id, "setMaxWidth", side)
                }
                for (id in listOf(R.id.weather_city, R.id.clock_date, R.id.clock_day)) rv.setTextColor(id, tc(look.glass.secondary))
                for (id in listOf(R.id.weather_condition, R.id.weather_temp)) rv.setTextColor(id, tc(look.glass.text))
            }

            details(
                rv,
                visible = spec.detailsVisible,
                textPx = spec.detailsPx,
                paddingTop = spec.detailsTop,
                horizontal = spec.pad,
                color = look.glass.secondary,
            )

            // Dock s 3-dňovou predpoveďou: pod doskou, na tablete vpravo od nej.
            val showDock = spec.dockVisible && upcoming.isNotEmpty()
            rv.setViewVisibility(R.id.dock, if (showDock) View.VISIBLE else View.GONE)
            if (showDock) {
                if (row) {
                    rv.setViewPadding(R.id.dock, (spec.dockLeft - spec.glassLeft - spec.glassW).roundToInt(), 0, 0, 0)
                    rv.setViewPadding(R.id.dock_items, 0, spec.pad.roundToInt(), 0, spec.pad.roundToInt())
                } else {
                    rv.setViewPadding(R.id.dock, 0, (spec.dockTop - spec.glassH).roundToInt(), 0, 0)
                }
                rv.image(R.id.dock_bg, spec.dockW, spec.dockH, glassScale) { drawGlassPanel(glass, corner * 0.8f * glassScale) }
                FORECAST.forEachIndexed { i, ids ->
                    val day = upcoming.getOrNull(i)
                    rv.setViewVisibility(ids.column, if (day != null) View.VISIBLE else View.INVISIBLE)
                    if (day == null) return@forEachIndexed
                    rv.setTextViewText(ids.day, shortDay(day))
                    rv.image(ids.icon, spec.dockIconPx, spec.dockIconPx, padEnd = (spec.dockIconPx * 0.08f).roundToInt()) {
                        drawStaticWeather(day.condition, isDay = true, set = settings.iconSet)
                    }
                    rv.setTextViewText(ids.temp, dayTemperature(day, layout))
                    rv.textPx(ids.day, spec.dockTextPx)
                    rv.textPx(ids.temp, spec.dockTextPx * 1.15f)
                    rv.setTextColor(ids.day, tc(look.dock.secondary))
                    rv.setTextColor(ids.temp, tc(look.dock.text))
                }
            }
            rv.click(R.id.widget_root, clockIntent())
            rv.funAnimation(widthPx, heightPx)
            rv.click(R.id.info_right, weatherIntent())
            rv.click(R.id.dock, weatherIntent())
            rv.nightRoot(R.id.widget_root)
            return rv
        }

        // ------------------------------------------------------------------------- spoločné

        /**
         * Ikona počasia: statická bitmapa, alebo pri „Animácie na ploche" slučka snímok
         * vo ViewFlipperi. Launcher ju prehráva sám a iba kým je plocha viditeľná.
         */
        private fun RemoteViews.weatherIcon(sizePx: Float, condition: WeatherCondition, isDay: Boolean, top: Int = 0, right: Int = 0) {
            val animate = settings.homeAnimation && !funActive && settings.iconSet.isAnimated && night == null
            val frames = if (animate) HomeAnimation.framesFor(sizePx, budgetBytes) else 0
            if (frames == 0) {
                image(R.id.weather_icon, sizePx, sizePx, padTop = top, padEnd = right) { drawStaticWeather(condition, isDay, settings.iconSet) }
                // Skrytý flipper by inak každú sekundu preklápal snímky a launcher zbytočne
                // prepočítaval rozloženie. Animácia sa vracia vždy novým rozložením (autoStart).
                setInt(R.id.weather_anim, "setFlipInterval", HomeAnimation.NEVER_MS)
                setViewVisibility(R.id.weather_anim, View.GONE)
                return
            }
            setViewVisibility(R.id.weather_icon, View.GONE)
            val scale = HomeAnimation.frameScale(sizePx)
            // Pevné snímky v layoute (nie vnorené RemoteViews, ktoré HyperOS pri prepoužití
            // stratil). Pri menšom rozpočte pamäte sa rovnaká bitmapa použije pre viac snímok –
            // RemoteViews ju prenesie iba raz.
            // Snímky sa pamätajú (IconFrameCache) – pri ďalšom prekreslení s rovnakým počasím sa nekreslia znova.
            val distinct = IconFrameCache.frames(condition, isDay, sizePx, scale, frames, densityDpi) {
                List(frames) { i -> bitmap(sizePx, sizePx, scale) { drawWeatherLoopFrame(condition, isDay, i, frames) } }
            }
            ANIM_FRAME_IDS.forEachIndexed { i, id ->
                setImageViewBitmap(id, distinct[i * frames / ANIM_FRAME_IDS.size])
                exactSize(id, sizePx, sizePx)
            }
            setViewPadding(R.id.weather_anim, 0, top, right, 0)
            // Prepoužitý flipper prevezme interval pri najbližšom nečinnom preklopení (≤ 1 s).
            setInt(R.id.weather_anim, "setFlipInterval", HomeAnimation.frameMs(ANIM_FRAME_IDS.size))
            setViewVisibility(R.id.weather_anim, View.VISIBLE)
        }

        /**
         * Hodinové prekvapenie: animácia zo snímok v dolnom voľnom mieste widgetu. Každý krok
         * ViewFlipperu odkazuje na zdieľanú bitmapu snímky a má vlastnú priehľadnosť (objavenie
         * a miznutie); na konci sú prázdne kroky, kým príde koncová aktualizácia.
         */
        private fun RemoteViews.funAnimation(widthPx: Float, heightPx: Float) {
            removeAllViews(R.id.fun_anim)
            val count = if (funActive && settings.funAnimation) FunFrames.count(context) else 0
            if (count == 0 || funLive) {
                setInt(R.id.fun_anim, "setFlipInterval", HomeAnimation.IDLE_MS)
                setViewVisibility(R.id.fun_anim, View.GONE)
            }
            if (count == 0) {
                setViewVisibility(R.id.fun_live_holder, View.GONE)
                setImageViewBitmap(R.id.fun_live, null)
                return
            }
            val place = funPlace(widthPx, heightPx)
            if (funLive) {
                // Snímky pošle aplikácia (HomeWidgets.pushFunFrames); tu iba miesto, zatiaľ neviditeľné.
                setViewPadding(R.id.fun_live_holder, place.left.roundToInt().coerceAtLeast(0), place.top.roundToInt().coerceAtLeast(0), 0, 0)
                exactSize(R.id.fun_live, place.width, place.height)
                setInt(R.id.fun_live, "setImageAlpha", 0)
                setViewVisibility(R.id.fun_live_holder, View.VISIBLE)
                return
            }
            setViewVisibility(R.id.fun_live_holder, View.GONE)
            // Snímky zaberú najviac ~55 % pamäťového limitu launchera (ikona počasia je počas
            // prekvapenia statická); väčšie sa zmenšia a ImageView ich roztiahne.
            val fullBytes = place.width * place.height * 4f * count
            val scale = kotlin.math.sqrt((budgetBytes * 0.55f / fullBytes).coerceAtMost(1f))
            val bitmaps = FunFrames.load(context, (place.height * scale).roundToInt())
            val frameMs = FunFrames.frameMs(context)
            val steps = FunAnimation.steps(bitmaps.size, frameMs, (settings.funFadeS * 1000).roundToInt(), settings.funCycles)
            val left = place.left.roundToInt().coerceAtLeast(0)
            val top = place.top.roundToInt().coerceAtLeast(0)
            for (step in steps) {
                val frame = RemoteViews(context.packageName, R.layout.widget_fun_frame)
                frame.setImageViewBitmap(R.id.fun_sprite, bitmaps[step.frame])
                frame.exactSize(R.id.fun_sprite, place.width, place.height)
                frame.setInt(R.id.fun_sprite, "setImageAlpha", step.alpha)
                frame.setViewPadding(R.id.fun_holder, left, top, 0, 0)
                addView(R.id.fun_anim, frame)
            }
            repeat(FunAnimation.TAIL_STEPS) { addView(R.id.fun_anim, RemoteViews(context.packageName, R.layout.widget_fun_frame)) }
            // Launcher ViewFlipper prepoužije a nový interval prevezme pri najbližšom nečinnom
            // preklopení (HomeAnimation.IDLE_MS) – preto nie „nikdy", inak by GIF nenaštartoval.
            setInt(R.id.fun_anim, "setFlipInterval", frameMs)
            setDisplayedChild(R.id.fun_anim, 0)
            setViewVisibility(R.id.fun_anim, View.VISIBLE)
        }

        private fun RemoteViews.noWeatherIcon() {
            setViewVisibility(R.id.weather_icon, View.GONE)
            setInt(R.id.weather_anim, "setFlipInterval", HomeAnimation.NEVER_MS)
            setViewVisibility(R.id.weather_anim, View.GONE)
        }

        private fun details(
            rv: RemoteViews,
            visible: Boolean,
            textPx: Float,
            paddingTop: Float,
            horizontal: Float = 0f,
            color: Int? = null,
        ) {
            val current = snapshot?.current
            val show = visible && current != null
            rv.setViewVisibility(R.id.details_row, if (show) View.VISIBLE else View.GONE)
            if (!show || current == null) return
            val h = horizontal.roundToInt()
            rv.setViewPadding(R.id.details_row, h, paddingTop.roundToInt(), h, 0)
            rv.setTextViewText(R.id.detail_feels, context.getString(R.string.detail_feels_like, current.apparentTemperatureC.roundToInt()))
            rv.setTextViewText(R.id.detail_wind, context.getString(R.string.detail_wind, current.windSpeedKmh.roundToInt()))
            rv.setTextViewText(R.id.detail_humidity, context.getString(R.string.detail_humidity, current.humidityPercent))
            for (id in listOf(R.id.detail_feels, R.id.detail_wind, R.id.detail_humidity)) {
                rv.textPx(id, textPx)
                color?.let { rv.setTextColor(id, tc(it)) }
            }
        }

        private fun placeName(): String =
            snapshot?.locationName?.takeIf { it.isNotBlank() } ?: context.getString(R.string.current_location)

        /** 4×4: min / max, inak max. */
        private fun dayTemperature(day: DailyForecast, layout: WidgetLayout): String =
            if (layout == WidgetLayout.MAX_AREA) "${day.minC.roundToInt()}° / ${day.maxC.roundToInt()}°" else "${day.maxC.roundToInt()}°C"

        private fun shortDay(day: DailyForecast): String =
            day.date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale).trimEnd('.').uppercase(locale)

        /** Bitmapa s hustotou aktuálneho displeja (inak by ju launcher pri zmenenej „veľkosti zobrazenia" preškáloval). */
        fun bitmap(widthPx: Float, heightPx: Float, scale: Float = 1f, block: DrawScope.() -> Unit): Bitmap =
            renderImage(
                (widthPx * scale).roundToInt(),
                (heightPx * scale).roundToInt(),
                Density(density.density * scale),
                block,
            ).asAndroidBitmap().let(::tint).also { it.density = (densityDpi * scale).roundToInt().coerceAtLeast(1) }

        fun RemoteViews.image(
            @IdRes id: Int,
            widthPx: Float,
            heightPx: Float,
            scale: Float = 1f,
            padTop: Int = 0,
            padEnd: Int = 0,
            padBottom: Int = 0,
            block: DrawScope.() -> Unit,
        ) {
            setImageViewBitmap(id, bitmap(widthPx, heightPx, scale, block))
            // Rozmer view zahŕňa odsadenie, obrázok tak ostane presne widthPx × heightPx.
            setViewPadding(id, 0, padTop, padEnd, padBottom)
            exactSize(id, widthPx + padEnd, heightPx + padTop + padBottom)
            setViewVisibility(id, View.VISIBLE)
        }

        /** Bitmapa zobrazená 1:1 v pixeloch displeja (bez ohľadu na hustotu, ktorú používa launcher). */
        fun RemoteViews.bitmapExact(@IdRes id: Int, source: Bitmap) {
            val bitmap = tint(source)
            bitmap.density = densityDpi
            setImageViewBitmap(id, bitmap)
            exactSize(id, bitmap.width.toFloat(), bitmap.height.toFloat())
            setViewVisibility(id, View.VISIBLE)
        }

        /**
         * Presný rozmer ImageView v px. Nespolieha sa na prepočet hustoty bitmapy v launcheri
         * (niektoré launchery majú vlastnú hustotu → obrázky by boli väčšie či menšie).
         */
        fun RemoteViews.exactSize(@IdRes id: Int, widthPx: Float, heightPx: Float) {
            val w = widthPx.roundToInt().coerceAtLeast(1)
            val h = heightPx.roundToInt().coerceAtLeast(1)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setViewLayoutWidth(id, w.toFloat(), TypedValue.COMPLEX_UNIT_PX)
                setViewLayoutHeight(id, h.toFloat(), TypedValue.COMPLEX_UNIT_PX)
            }
            setBoolean(id, "setAdjustViewBounds", true)
            setInt(id, "setMinimumWidth", w)
            setInt(id, "setMinimumHeight", h)
            setInt(id, "setMaxWidth", w)
            setInt(id, "setMaxHeight", h)
        }

        /** Okraje v px (API 31+; záporné „orežú" priehľadný okraj bitmapy). */
        fun RemoteViews.margins(@IdRes id: Int, left: Float, top: Float, right: Float, bottom: Float) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
            setViewLayoutMargin(id, RemoteViews.MARGIN_LEFT, left, TypedValue.COMPLEX_UNIT_PX)
            setViewLayoutMargin(id, RemoteViews.MARGIN_TOP, top, TypedValue.COMPLEX_UNIT_PX)
            setViewLayoutMargin(id, RemoteViews.MARGIN_RIGHT, right, TypedValue.COMPLEX_UNIT_PX)
            setViewLayoutMargin(id, RemoteViews.MARGIN_BOTTOM, bottom, TypedValue.COMPLEX_UNIT_PX)
        }

        fun RemoteViews.clock(@IdRes id: Int, pattern: String) {
            // Rovnaký formát pre 12 aj 24 h systém – rozhoduje nastavenie widgetu, nie systému.
            setCharSequence(id, "setFormat12Hour", pattern)
            setCharSequence(id, "setFormat24Hour", pattern)
        }

        fun RemoteViews.textPx(@IdRes id: Int, px: Float) =
            setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_PX, px.coerceAtLeast(1f))

        /** Ťuk na počasie: vyskakovacie okno s kompletným počasím (nie nastavenia aplikácie). */
        fun weatherIntent(): PendingIntent = PendingIntent.getActivity(
            context,
            REQUEST_WEATHER,
            Intent(context, WeatherDetailActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        /**
         * Ťuk mimo počasia: broadcast pre easter egg (počet ťuknutí v extra) a pre farby podľa
         * tapety – systém k nemu pridá obdĺžnik widgetu na obrazovke ([Intent.getSourceBounds]),
         * z ktorého sa učí poloha widgetu. Inak nerobí nič (aplikácia sa z widgetu neotvára).
         */
        fun clockIntent(): PendingIntent? {
            val egg = settings.funAnimation && settings.funEasterEgg && FunFrames.count(context) > 0
            val id = appWidgetId
            val learn = settings.adaptToWallpaper && id != null
            if (!egg && !learn) return null
            val intent = Intent(context, ClockWeatherWidgetProvider::class.java)
                .setAction(HomeWidgets.ACTION_CLOCK_TAP)
                .putExtra(HomeWidgets.EXTRA_TAPS, settings.funTapCount)
                .putExtra(HomeWidgets.EXTRA_EGG, egg)
            if (id != null) {
                // Vlastný PendingIntent pre každý widget (iné data) – inak by si prepisovali extra.
                intent.setData(Uri.parse("flipweather://widget/$id")).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            }
            // Obdĺžnik ťuku systém doplní iba do meniteľného PendingIntentu (explicitný, len pre tento receiver).
            val mutable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
            return PendingIntent.getBroadcast(context, REQUEST_CLOCK_TAP, intent, PendingIntent.FLAG_UPDATE_CURRENT or mutable)
        }
    }

    private data class CardIds(@IdRes val face: Int, @IdRes val overlay: Int)

    private data class ForecastIds(@IdRes val column: Int, @IdRes val icon: Int, @IdRes val day: Int, @IdRes val temp: Int)

    private val FORECAST = listOf(
        ForecastIds(R.id.forecast_0, R.id.forecast_0_icon, R.id.forecast_0_day, R.id.forecast_0_temp),
        ForecastIds(R.id.forecast_1, R.id.forecast_1_icon, R.id.forecast_1_day, R.id.forecast_1_temp),
        ForecastIds(R.id.forecast_2, R.id.forecast_2_icon, R.id.forecast_2_day, R.id.forecast_2_temp),
    )

    private const val REQUEST_WEATHER = 3
    private const val REQUEST_CLOCK_TAP = 4
}
