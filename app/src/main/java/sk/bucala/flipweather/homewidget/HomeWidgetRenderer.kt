package sk.bucala.flipweather.homewidget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.provider.AlarmClock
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
import sk.bucala.flipweather.MainActivity
import sk.bucala.flipweather.R
import sk.bucala.flipweather.data.model.DailyForecast
import sk.bucala.flipweather.data.model.WeatherSnapshot
import sk.bucala.flipweather.settings.ClockAlignment
import sk.bucala.flipweather.settings.WidgetSettings
import sk.bucala.flipweather.settings.WidgetStyle
import sk.bucala.flipweather.ui.homewidget.FlipHomeSpec
import sk.bucala.flipweather.ui.homewidget.HomeWidgetSpecs
import sk.bucala.flipweather.ui.homewidget.SimpleHomeSpec
import sk.bucala.flipweather.ui.homewidget.drawFlipCardFace
import sk.bucala.flipweather.ui.homewidget.drawFlipCardOverlay
import sk.bucala.flipweather.ui.homewidget.drawGlassPanel
import sk.bucala.flipweather.ui.homewidget.drawStaticWeather
import sk.bucala.flipweather.ui.homewidget.renderImage
import sk.bucala.flipweather.ui.homewidget.widgetLayoutForHeight
import sk.bucala.flipweather.ui.theme.WidgetPalettes
import sk.bucala.flipweather.ui.widget.WidgetLayout
import sk.bucala.flipweather.ui.widget.labelRes
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Zostaví RemoteViews widgetu pre všetky veľkosti, ktoré launcher môže použiť.
 *
 * - API 31+: mapa veľkosť → RemoteViews (launcher si vyberie presnú podľa aktuálnej mriežky),
 * - staršie: dvojica na šírku / na výšku.
 *
 * Čas a dátum kreslí systémový TextClock (presný, bez budíkov). Grafika (karty, sklo, ikony
 * počasia) je predrenderovaná do bitmáp; celková pamäť bitmáp v jednom RemoteViews je
 * obmedzená, preto sa pri veľkých widgetoch sklo renderuje v polovičnom rozlíšení.
 */
internal object HomeWidgetRenderer {

    private const val MAX_SIZES = 4

    fun build(
        context: Context,
        manager: AppWidgetManager,
        appWidgetId: Int,
        settings: WidgetSettings,
        snapshot: WeatherSnapshot?,
        today: LocalDate,
    ): RemoteViews {
        val options = manager.getAppWidgetOptions(appWidgetId)
        val sizes = sizesDp(options)
        val budget = bitmapBudgetBytes(context) / sizes.size
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && sizes.size > 1) {
            return RemoteViews(sizes.associateWith { build(context, settings, snapshot, today, it, budget) })
        }
        if (sizes.size == 2) {
            // Pred API 31: konštruktor (na šírku, na výšku).
            return RemoteViews(
                build(context, settings, snapshot, today, sizes[1], budget),
                build(context, settings, snapshot, today, sizes[0], budget),
            )
        }
        return build(context, settings, snapshot, today, sizes.first(), budget)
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
    ): RemoteViews {
        val dm = context.resources.displayMetrics
        val widthPx = sizeDp.width * dm.density
        val heightPx = sizeDp.height * dm.density
        val layout = widgetLayoutForHeight(sizeDp.height)
        val locale = context.resources.configuration.locales[0] ?: Locale.getDefault()
        val ctx = RenderContext(context, settings, snapshot, today, locale, budgetBytes)
        return when (settings.style) {
            WidgetStyle.SIMPLE -> ctx.simple(widthPx, heightPx, layout)
            WidgetStyle.FLIP -> ctx.flip(widthPx, heightPx, layout)
        }
    }

    private class RenderContext(
        val context: Context,
        val settings: WidgetSettings,
        val snapshot: WeatherSnapshot?,
        val today: LocalDate,
        val locale: Locale,
        val budgetBytes: Long,
    ) {
        val density = Density(context.resources.displayMetrics.density)
        val densityDpi = context.resources.displayMetrics.densityDpi
        val hourPattern = if (settings.use24h) "HH" else "hh"

        /** Najbližšie dni po dnešku – po polnoci je prvý deň z cache už „dnes". */
        val upcoming: List<DailyForecast> = snapshot?.forecast.orEmpty().filter { it.date.isAfter(today) }.take(3)

        // ------------------------------------------------------------------------- jednoduchý

        fun simple(widthPx: Float, heightPx: Float, layout: WidgetLayout): RemoteViews {
            val rv = RemoteViews(context.packageName, WidgetFonts.simpleLayout(settings.clockFont))
            val datePattern = android.text.format.DateFormat.getBestDateTimePattern(locale, "dM")
            val canCrop = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            val spec = HomeWidgetSpecs.simple(
                widthPx = widthPx,
                heightPx = heightPx,
                layout = layout,
                alignment = settings.alignment,
                showSeparator = settings.showSeparator,
                widthScale = settings.fontWidth,
                metrics = WidgetFonts.simpleMetrics(context, settings.clockFont, locale, datePattern),
                canCrop = canCrop,
                minTextPx = MIN_TEXT_DP * context.resources.displayMetrics.density,
            )
            val hourColor = settings.hourColor.toInt()
            val minuteColor = settings.minuteColor.toInt()
            val center = settings.alignment == ClockAlignment.CENTER

            val edge = (widthPx * HomeWidgetSpecs.EDGE_FRACTION).roundToInt()
            rv.setViewPadding(R.id.widget_root, edge, 0, edge, 0)
            rv.setInt(
                R.id.widget_root,
                "setGravity",
                Gravity.CENTER_VERTICAL or if (center) Gravity.CENTER_HORIZONTAL else Gravity.START,
            )

            // Čas: hodiny a minúty vo vlastnej farbe, rovnaké zúženie ako v aplikácii.
            rv.clock(R.id.clock_hours, hourPattern)
            rv.clock(R.id.clock_minutes, "mm")
            for ((id, color) in listOf(R.id.clock_hours to hourColor, R.id.clock_separator to hourColor, R.id.clock_minutes to minuteColor)) {
                rv.textPx(id, spec.fontPx)
                rv.setTextColor(id, color)
                rv.setFloat(id, "setTextScaleX", spec.widthScale)
                rv.crop(id, spec.cropTopPx, spec.cropBottomPx)
            }
            rv.setViewVisibility(R.id.clock_separator, if (settings.showSeparator) View.VISIBLE else View.GONE)
            rv.setViewVisibility(R.id.clock_ampm, if (settings.use24h) View.GONE else View.VISIBLE)
            rv.clock(R.id.clock_ampm, "a")
            rv.textPx(R.id.clock_ampm, spec.fontPx * 0.22f)
            rv.setTextColor(R.id.clock_ampm, minuteColor)

            // Deň a dátum vpravo od času (dva riadky = výška číslic).
            rv.setViewVisibility(R.id.date_column, if (spec.dateVisible) View.VISIBLE else View.GONE)
            if (spec.dateVisible) {
                rv.setViewPadding(R.id.date_column, spec.dateGapPx.roundToInt(), 0, 0, 0)
                rv.clock(R.id.clock_day, "EEEE")
                rv.clock(R.id.clock_date, datePattern)
                for (id in listOf(R.id.clock_day, R.id.clock_date)) {
                    rv.textPx(id, spec.dateLinePx)
                    rv.setTextColor(id, hourColor)
                    rv.setFloat(id, "setTextScaleX", spec.widthScale)
                    rv.crop(id, spec.cropTopPx * spec.dateLinePx / spec.fontPx, spec.cropBottomPx * spec.dateLinePx / spec.fontPx)
                }
                rv.setViewPadding(R.id.clock_date, 0, spec.dateLineGapPx.roundToInt(), 0, 0)
            }
            rv.setOnClickPendingIntent(R.id.clock_row, clockIntent())

            // Aktuálne počasie.
            rv.setViewPadding(R.id.weather_row, 0, spec.gapAfterTimePx.roundToInt(), 0, 0)
            rv.textPx(R.id.weather_temp, spec.tempPx)
            rv.setFloat(R.id.weather_temp, "setTextScaleX", spec.widthScale)
            rv.crop(R.id.weather_temp, spec.cropTopPx * 0.3f, spec.cropBottomPx * 0.3f)
            rv.textPx(R.id.weather_label, spec.labelPx)
            val current = snapshot?.current
            if (current != null) {
                rv.image(R.id.weather_icon, spec.iconPx, spec.iconPx) { drawStaticWeather(current.condition, current.isDay) }
                rv.setViewPadding(R.id.weather_icon, 0, 0, (spec.iconPx * 0.12f).roundToInt(), 0)
                rv.setTextViewText(R.id.weather_temp, "${current.temperatureC.roundToInt()}°C")
                rv.setTextViewText(R.id.weather_label, "${context.getString(current.condition.labelRes())} · ${placeName()}")
            } else {
                rv.setViewVisibility(R.id.weather_icon, View.GONE)
                rv.setViewVisibility(R.id.weather_temp, View.GONE)
                rv.setTextViewText(R.id.weather_label, context.getString(R.string.widget_no_weather))
            }

            // Predpoveď (Standard / Max).
            val showForecast = layout != WidgetLayout.COMPACT && upcoming.isNotEmpty()
            rv.setViewVisibility(R.id.forecast_row, if (showForecast) View.VISIBLE else View.GONE)
            if (showForecast) {
                rv.setViewPadding(R.id.forecast_row, 0, spec.gapAfterWeatherPx.roundToInt(), 0, 0)
                FORECAST.forEachIndexed { i, ids ->
                    val day = upcoming.getOrNull(i)
                    rv.setViewVisibility(ids.column, if (day != null) View.VISIBLE else View.INVISIBLE)
                    if (day == null) return@forEachIndexed
                    rv.image(ids.icon, spec.forecastIconPx, spec.forecastIconPx) { drawStaticWeather(day.condition, isDay = true) }
                    rv.setViewPadding(ids.icon, 0, 0, (spec.forecastIconPx * 0.1f).roundToInt(), 0)
                    rv.setTextViewText(ids.day, shortDay(day))
                    rv.setTextViewText(
                        ids.temp,
                        if (layout == WidgetLayout.MAX_AREA) "${day.minC.roundToInt()}° / ${day.maxC.roundToInt()}°" else "${day.maxC.roundToInt()}°C",
                    )
                    rv.textPx(ids.day, spec.forecastTextPx)
                    rv.textPx(ids.temp, spec.forecastTextPx * 1.1f)
                }
            }
            details(rv, visible = layout == WidgetLayout.MAX_AREA, textPx = spec.detailsTextPx, paddingTop = spec.gapAfterForecastPx)
            rv.setOnClickPendingIntent(R.id.widget_root, appIntent())
            return rv
        }

        // ------------------------------------------------------------------------- preklápací

        fun flip(widthPx: Float, heightPx: Float, layout: WidgetLayout): RemoteViews {
            val rv = RemoteViews(context.packageName, R.layout.widget_flip)
            val spec = HomeWidgetSpecs.flip(widthPx, heightPx, layout, WidgetFonts.flipMetrics(locale))
            val palette = WidgetPalettes.of(settings.theme)
            val cardWpx = spec.cardW.roundToInt()
            val cardHpx = spec.cardH.roundToInt()

            // Sklenená doska (pri nedostatku pamäte v polovičnom rozlíšení, ImageView ju roztiahne).
            val fullBytes = (widthPx * (spec.glassH + spec.dockH) * 4).toLong()
            val glassScale = if (fullBytes > budgetBytes / 2) 0.5f else 1f
            rv.image(R.id.glass_bg, spec.widthPx, spec.glassH, glassScale) { drawGlassPanel(palette.glass, spec.glassCorner * glassScale) }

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
                rv.setTextColor(clock, palette.card.digit.toArgb())
                rv.setViewPadding(clock, 0, spec.digitPaddingTop.roundToInt(), 0, 0)
            }
            rv.setInt(R.id.cards_gap, "setWidth", spec.cardGap.roundToInt())
            rv.setViewVisibility(R.id.clock_ampm, if (settings.use24h) View.GONE else View.VISIBLE)
            rv.clock(R.id.clock_ampm, "a")
            rv.textPx(R.id.clock_ampm, spec.cardH * 0.1f)
            rv.setTextColor(R.id.clock_ampm, palette.card.digit.toArgb())
            rv.setViewPadding(
                R.id.clock_ampm,
                (spec.cardW * 0.1f).roundToInt(), 0, 0, (spec.cardH * 0.1f).roundToInt(),
            )
            rv.setOnClickPendingIntent(R.id.cards_row, clockIntent())

            // Hero ikona – nakreslená PO kartách, prekrýva ich spodnú tretinu.
            val current = snapshot?.current
            if (current != null) {
                rv.image(R.id.weather_icon, spec.heroSize, spec.heroSize) { drawStaticWeather(current.condition, current.isDay) }
                rv.setViewPadding(R.id.weather_icon, 0, spec.heroTop.roundToInt(), 0, 0)
            } else {
                rv.setViewVisibility(R.id.weather_icon, View.GONE)
            }

            // Ľavý stĺpec: mesto + stav; pravý: dátum, deň, teplota.
            val glass = palette.glass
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
            for (id in listOf(R.id.weather_city, R.id.clock_date, R.id.clock_day)) rv.setTextColor(id, glass.secondaryText.toArgb())
            for (id in listOf(R.id.weather_condition, R.id.weather_temp)) rv.setTextColor(id, glass.text.toArgb())

            details(
                rv,
                visible = layout == WidgetLayout.MAX_AREA,
                textPx = spec.detailsPx,
                paddingTop = spec.detailsTop,
                horizontal = spec.pad,
                color = glass.secondaryText.toArgb(),
            )

            // Dock s 3-dňovou predpoveďou.
            val showDock = spec.dockH > 0f && upcoming.isNotEmpty()
            rv.setViewVisibility(R.id.dock, if (showDock) View.VISIBLE else View.GONE)
            if (showDock) {
                rv.setViewPadding(R.id.dock, 0, (spec.dockTop - spec.glassH).roundToInt(), 0, 0)
                rv.image(R.id.dock_bg, spec.widthPx, spec.dockH, glassScale) { drawGlassPanel(palette.glass, spec.glassCorner * 0.8f * glassScale) }
                FORECAST.forEachIndexed { i, ids ->
                    val day = upcoming.getOrNull(i)
                    rv.setViewVisibility(ids.column, if (day != null) View.VISIBLE else View.INVISIBLE)
                    if (day == null) return@forEachIndexed
                    rv.setTextViewText(ids.day, shortDay(day))
                    rv.image(ids.icon, spec.dockIconPx, spec.dockIconPx) { drawStaticWeather(day.condition, isDay = true) }
                    rv.setViewPadding(ids.icon, 0, 0, (spec.dockIconPx * 0.08f).roundToInt(), 0)
                    rv.setTextViewText(
                        ids.temp,
                        if (layout == WidgetLayout.MAX_AREA) "${day.minC.roundToInt()}° / ${day.maxC.roundToInt()}°C" else "${day.maxC.roundToInt()}°C",
                    )
                    rv.textPx(ids.day, spec.dockTextPx)
                    rv.textPx(ids.temp, spec.dockTextPx * 1.15f)
                    rv.setTextColor(ids.day, glass.secondaryText.toArgb())
                    rv.setTextColor(ids.temp, glass.text.toArgb())
                }
            }
            rv.setOnClickPendingIntent(R.id.widget_root, appIntent())
            return rv
        }

        // ------------------------------------------------------------------------- spoločné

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
                color?.let { rv.setTextColor(id, it) }
            }
        }

        private fun placeName(): String =
            snapshot?.locationName?.takeIf { it.isNotBlank() } ?: context.getString(R.string.current_location)

        private fun shortDay(day: DailyForecast): String =
            day.date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale).trimEnd('.').uppercase(locale)

        /** Bitmapa s hustotou aktuálneho displeja (inak by ju launcher pri zmenenej „veľkosti zobrazenia" preškáloval). */
        fun bitmap(widthPx: Float, heightPx: Float, scale: Float = 1f, block: DrawScope.() -> Unit): Bitmap =
            renderImage(
                (widthPx * scale).roundToInt(),
                (heightPx * scale).roundToInt(),
                Density(density.density * scale),
                block,
            ).asAndroidBitmap().also { it.density = (densityDpi * scale).roundToInt().coerceAtLeast(1) }

        fun RemoteViews.image(@IdRes id: Int, widthPx: Float, heightPx: Float, scale: Float = 1f, block: DrawScope.() -> Unit) {
            setImageViewBitmap(id, bitmap(widthPx, heightPx, scale, block))
            // Istota presného rozmeru aj pri zníženom rozlíšení (ImageView má scaleType fitXY).
            setInt(id, "setMinimumWidth", widthPx.roundToInt())
            setInt(id, "setMinimumHeight", heightPx.roundToInt())
            setViewVisibility(id, View.VISIBLE)
        }

        fun RemoteViews.clock(@IdRes id: Int, pattern: String) {
            // Rovnaký formát pre 12 aj 24 h systém – rozhoduje nastavenie widgetu, nie systému.
            setCharSequence(id, "setFormat12Hour", pattern)
            setCharSequence(id, "setFormat24Hour", pattern)
        }

        fun RemoteViews.textPx(@IdRes id: Int, px: Float) =
            setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_PX, px.coerceAtLeast(1f))

        /** Oreže prázdny priestor nad a pod číslicami (záporné okraje; API 31+). */
        fun RemoteViews.crop(@IdRes id: Int, topPx: Float, bottomPx: Float) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
            setViewLayoutMargin(id, RemoteViews.MARGIN_TOP, topPx, TypedValue.COMPLEX_UNIT_PX)
            setViewLayoutMargin(id, RemoteViews.MARGIN_BOTTOM, bottomPx, TypedValue.COMPLEX_UNIT_PX)
        }

        fun appIntent(): PendingIntent = PendingIntent.getActivity(
            context,
            REQUEST_APP,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        /** Ťuk na čas otvorí budíky (ako systémové hodiny); ak ich nič nevie zobraziť, aplikáciu. */
        fun clockIntent(): PendingIntent {
            val alarms = Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return if (alarms.resolveActivity(context.packageManager) != null) {
                PendingIntent.getActivity(context, REQUEST_ALARMS, alarms, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            } else {
                appIntent()
            }
        }
    }

    private data class CardIds(@IdRes val face: Int, @IdRes val overlay: Int)

    private data class ForecastIds(@IdRes val column: Int, @IdRes val icon: Int, @IdRes val day: Int, @IdRes val temp: Int)

    private val FORECAST = listOf(
        ForecastIds(R.id.forecast_0, R.id.forecast_0_icon, R.id.forecast_0_day, R.id.forecast_0_temp),
        ForecastIds(R.id.forecast_1, R.id.forecast_1_icon, R.id.forecast_1_day, R.id.forecast_1_temp),
        ForecastIds(R.id.forecast_2, R.id.forecast_2_icon, R.id.forecast_2_day, R.id.forecast_2_temp),
    )

    /** Najmenšie písmo drobných textov (popis počasia, predpoveď). */
    private const val MIN_TEXT_DP = 11f

    private const val REQUEST_APP = 1
    private const val REQUEST_ALARMS = 2
}
