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
import sk.bucala.flipweather.data.model.WeatherCondition
import sk.bucala.flipweather.data.model.WeatherSnapshot
import sk.bucala.flipweather.settings.ClockAlignment
import sk.bucala.flipweather.settings.WidgetSettings
import sk.bucala.flipweather.settings.WidgetStyle
import sk.bucala.flipweather.ui.homewidget.HomeAnimation
import sk.bucala.flipweather.ui.homewidget.HomeWidgetSpecs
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
        val config = context.resources.configuration
        val tablet = isTablet(settings.deviceMode, config.smallestScreenWidthDp)
        val layout = widgetLayoutForHeight(sizeDp.height, tablet)
        val content = settings.contentFor(layout)
        val arrangement = arrangementFor(tablet, sizeDp.width, sizeDp.height, content)
        val locale = config.locales[0] ?: Locale.getDefault()
        val ctx = RenderContext(context, settings, snapshot, today, locale, budgetBytes, minTextDp(tablet) * dm.density)
        return when (settings.style) {
            WidgetStyle.SIMPLE -> ctx.simple(widthPx, heightPx, layout, content, arrangement)
            WidgetStyle.FLIP -> ctx.flip(widthPx, heightPx, layout, content, arrangement)
        }
    }

    private class RenderContext(
        val context: Context,
        val settings: WidgetSettings,
        val snapshot: WeatherSnapshot?,
        val today: LocalDate,
        val locale: Locale,
        val budgetBytes: Long,
        val minTextPx: Float,
    ) {
        val density = Density(context.resources.displayMetrics.density)
        val densityDpi = context.resources.displayMetrics.densityDpi
        val hourPattern = if (settings.use24h) "HH" else "hh"

        /** Najbližšie dni po dnešku – po polnoci je prvý deň z cache už „dnes". */
        val upcoming: List<DailyForecast> = snapshot?.forecast.orEmpty().filter { it.date.isAfter(today) }.take(3)

        // ------------------------------------------------------------------------- jednoduchý

        fun simple(widthPx: Float, heightPx: Float, layout: WidgetLayout, content: WidgetContent, arrangement: WidgetArrangement): RemoteViews {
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
                minTextPx = minTextPx,
                content = content,
                arrangement = arrangement,
                clockSize = settings.clockSize,
            )
            val row = spec.arrangement == WidgetArrangement.ROW
            val rv = RemoteViews(context.packageName, WidgetFonts.simpleLayout(settings.clockFont, wide = row))
            val hourColor = settings.hourColor.toInt()
            val minuteColor = settings.minuteColor.toInt()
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

            // Čas: hodiny a minúty vo vlastnej farbe, rovnaké zúženie ako v aplikácii.
            val minutesId = if (spec.stacked) R.id.clock_minutes_stacked else R.id.clock_minutes
            rv.clock(R.id.clock_hours, hourPattern)
            rv.clock(minutesId, "mm")
            val clockViews = listOf(
                R.id.clock_hours to hourColor,
                R.id.clock_separator to hourColor,
                R.id.clock_separator_off to hourColor,
                minutesId to minuteColor,
            )
            for ((id, color) in clockViews) {
                rv.textPx(id, spec.fontPx)
                rv.setTextColor(id, color)
                rv.setFloat(id, "setTextScaleX", spec.widthScale)
                rv.crop(id, spec.cropTopPx, spec.cropBottomPx)
            }
            rv.setViewVisibility(R.id.clock_minutes, if (spec.stacked) View.GONE else View.VISIBLE)
            rv.setViewVisibility(R.id.clock_minutes_stacked, if (spec.stacked) View.VISIBLE else View.GONE)
            if (spec.stacked) rv.setViewPadding(R.id.clock_minutes_stacked, 0, spec.stackGapPx.roundToInt(), 0, 0)
            separator(rv, settings.showSeparator && !spec.stacked)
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
            rv.setOnClickPendingIntent(R.id.clock_block, clockIntent())

            // Aktuálne počasie.
            rv.setViewVisibility(R.id.weather_row, if (spec.weatherVisible) View.VISIBLE else View.GONE)
            if (spec.weatherVisible) {
                rv.setViewPadding(R.id.weather_row, 0, spec.weatherTopPx.roundToInt(), 0, 0)
                rv.textPx(R.id.weather_temp, spec.tempPx)
                rv.setFloat(R.id.weather_temp, "setTextScaleX", spec.widthScale)
                rv.crop(R.id.weather_temp, spec.cropTopPx * spec.tempPx / spec.fontPx, spec.cropBottomPx * spec.tempPx / spec.fontPx)
                rv.textPx(R.id.weather_label, spec.labelPx)
                val current = snapshot?.current
                if (current != null) {
                    rv.weatherIcon(spec.iconPx, current.condition, current.isDay, right = (spec.iconPx * 0.12f).roundToInt())
                    rv.setViewVisibility(R.id.weather_temp, View.VISIBLE)
                    rv.setTextViewText(R.id.weather_temp, "${current.temperatureC.roundToInt()}°C")
                    rv.setTextViewText(R.id.weather_label, "${context.getString(current.condition.labelRes())} · ${placeName()}")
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
                    rv.image(ids.icon, spec.forecastIconPx, spec.forecastIconPx) { drawStaticWeather(day.condition, isDay = true) }
                    rv.setViewPadding(ids.icon, 0, 0, (spec.forecastIconPx * 0.1f).roundToInt(), 0)
                    rv.setTextViewText(ids.day, shortDay(day))
                    rv.setTextViewText(ids.temp, dayTemperature(day, layout))
                    rv.textPx(ids.day, spec.forecastTextPx)
                    rv.textPx(ids.temp, spec.forecastTextPx * 1.1f)
                }
            }
            details(rv, visible = spec.detailsVisible, textPx = spec.detailsTextPx, paddingTop = spec.detailsTopPx)
            rv.setOnClickPendingIntent(R.id.widget_root, appIntent())
            return rv
        }

        // ------------------------------------------------------------------------- preklápací

        fun flip(widthPx: Float, heightPx: Float, layout: WidgetLayout, content: WidgetContent, arrangement: WidgetArrangement): RemoteViews {
            val spec = HomeWidgetSpecs.flip(widthPx, heightPx, layout, WidgetFonts.flipMetrics(locale), content, arrangement, settings.clockSize)
            val row = spec.dockRows
            val rv = RemoteViews(context.packageName, if (row) R.layout.widget_flip_wide else R.layout.widget_flip)
            val palette = WidgetPalettes.of(settings.theme)
            val cardWpx = spec.cardW.roundToInt()
            val cardHpx = spec.cardH.roundToInt()

            // Sklenená doska (pri nedostatku pamäte v polovičnom rozlíšení, ImageView ju roztiahne).
            val fullBytes = ((spec.glassW * spec.glassH + spec.dockW * spec.dockH) * 4).toLong()
            val glassScale = if (fullBytes > budgetBytes / 2) 0.5f else 1f
            rv.image(R.id.glass_bg, spec.glassW, spec.glassH, glassScale) { drawGlassPanel(palette.glass, spec.glassCorner * glassScale) }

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
            }

            details(
                rv,
                visible = spec.detailsVisible,
                textPx = spec.detailsPx,
                paddingTop = spec.detailsTop,
                horizontal = spec.pad,
                color = palette.glass.secondaryText.toArgb(),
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
                val glass = palette.glass
                rv.image(R.id.dock_bg, spec.dockW, spec.dockH, glassScale) { drawGlassPanel(glass, spec.glassCorner * 0.8f * glassScale) }
                FORECAST.forEachIndexed { i, ids ->
                    val day = upcoming.getOrNull(i)
                    rv.setViewVisibility(ids.column, if (day != null) View.VISIBLE else View.INVISIBLE)
                    if (day == null) return@forEachIndexed
                    rv.setTextViewText(ids.day, shortDay(day))
                    rv.image(ids.icon, spec.dockIconPx, spec.dockIconPx) { drawStaticWeather(day.condition, isDay = true) }
                    rv.setViewPadding(ids.icon, 0, 0, (spec.dockIconPx * 0.08f).roundToInt(), 0)
                    rv.setTextViewText(ids.temp, dayTemperature(day, layout))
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

        /**
         * Ikona počasia: statická bitmapa, alebo pri „Animácie na ploche" slučka snímok
         * vo ViewFlipperi. Launcher ju prehráva sám a iba kým je plocha viditeľná.
         */
        private fun RemoteViews.weatherIcon(sizePx: Float, condition: WeatherCondition, isDay: Boolean, top: Int = 0, right: Int = 0) {
            val frames = if (settings.homeAnimation) HomeAnimation.framesFor(sizePx, budgetBytes) else 0
            removeAllViews(R.id.weather_anim)
            if (frames == 0) {
                image(R.id.weather_icon, sizePx, sizePx) { drawStaticWeather(condition, isDay) }
                setViewPadding(R.id.weather_icon, 0, top, right, 0)
                setInt(R.id.weather_anim, "setFlipInterval", HomeAnimation.NEVER_MS)
                setViewVisibility(R.id.weather_anim, View.GONE)
                return
            }
            setViewVisibility(R.id.weather_icon, View.GONE)
            val scale = HomeAnimation.frameScale(sizePx)
            for (i in 0 until frames) {
                val frame = RemoteViews(context.packageName, R.layout.widget_anim_frame)
                frame.image(R.id.anim_frame, sizePx, sizePx, scale) { drawWeatherLoopFrame(condition, isDay, i, frames) }
                addView(R.id.weather_anim, frame)
            }
            setViewPadding(R.id.weather_anim, 0, top, right, 0)
            setInt(R.id.weather_anim, "setFlipInterval", HomeAnimation.frameMs(frames))
            setViewVisibility(R.id.weather_anim, View.VISIBLE)
        }

        private fun RemoteViews.noWeatherIcon() {
            setViewVisibility(R.id.weather_icon, View.GONE)
            removeAllViews(R.id.weather_anim)
            setInt(R.id.weather_anim, "setFlipInterval", HomeAnimation.NEVER_MS)
            setViewVisibility(R.id.weather_anim, View.GONE)
        }

        /**
         * Dvojbodka: ViewFlipper s viditeľnou a priehľadnou kópiou – pri animáciách bliká raz
         * za sekundu. Bez animácií sú obe kópie viditeľné, takže ani oneskorené prepnutie nič nezmení.
         */
        private fun separator(rv: RemoteViews, visible: Boolean) {
            val blink = visible && settings.homeAnimation
            rv.setViewVisibility(R.id.clock_separator_blink, if (visible) View.VISIBLE else View.GONE)
            rv.setFloat(R.id.clock_separator_off, "setAlpha", if (blink) 0f else 1f)
            rv.setInt(R.id.clock_separator_blink, "setFlipInterval", if (blink) HomeAnimation.BLINK_MS else HomeAnimation.NEVER_MS)
            rv.setDisplayedChild(R.id.clock_separator_blink, 0)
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
                color?.let { rv.setTextColor(id, it) }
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

    private const val REQUEST_APP = 1
    private const val REQUEST_ALARMS = 2
}
