package sk.bucala.flipweather.wear

import androidx.concurrent.futures.CallbackToFutureAdapter
import androidx.wear.protolayout.ColorBuilders.argb
import androidx.wear.protolayout.DimensionBuilders.dp
import androidx.wear.protolayout.DimensionBuilders.expand
import androidx.wear.protolayout.DimensionBuilders.sp
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.ResourceBuilders
import androidx.wear.protolayout.TimelineBuilders
import androidx.wear.protolayout.TypeBuilders
import androidx.wear.protolayout.expression.DynamicBuilders.DynamicInstant
import androidx.wear.protolayout.expression.DynamicBuilders.DynamicInt32
import androidx.wear.tiles.EventBuilders
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import com.google.android.gms.wearable.Wearable
import com.google.common.util.concurrent.ListenableFuture
import java.time.LocalDate
import java.time.ZoneId

/**
 * Dlaždica „Hodiny a počasie" v štýle widgetu: veľké hodiny (farby z telefónu), pod nimi ikona,
 * teplota, min/max a miesto. Čas tiká priamo na hodinkách (dynamický výraz), počasie dodáva
 * telefón; dlaždica sa preto nemusí obnovovať každú minútu.
 */
class WeatherTileService : TileService() {

    override fun onTileRequest(requestParams: RequestBuilders.TileRequest): ListenableFuture<TileBuilders.Tile> =
        immediate {
            val weather = WearStore.weather(this)
            TileBuilders.Tile.Builder()
                .setResourcesVersion(resourcesVersion())
                .setFreshnessIntervalMillis(FRESHNESS_MS)
                .setTileTimeline(TimelineBuilders.Timeline.fromLayoutElement(layout(weather)))
                .build()
        }

    override fun onTileResourcesRequest(requestParams: RequestBuilders.ResourcesRequest): ListenableFuture<ResourceBuilders.Resources> =
        immediate {
            val builder = ResourceBuilders.Resources.Builder().setVersion(resourcesVersion())
            WearStore.icon(this)?.let { png ->
                builder.addIdToImageMapping(
                    ICON_ID,
                    ResourceBuilders.ImageResource.Builder()
                        .setInlineResource(
                            ResourceBuilders.InlineImageResource.Builder()
                                .setData(png)
                                .setWidthPx(ICON_PX)
                                .setHeightPx(ICON_PX)
                                .build(),
                        )
                        .build(),
                )
            }
            builder.build()
        }

    /** Po pridaní dlaždice si vyžiada počasie z telefónu (ak ho ešte nemá). */
    override fun onTileAddEvent(requestParams: EventBuilders.TileAddEvent) {
        val messages = Wearable.getMessageClient(this)
        Wearable.getNodeClient(this).connectedNodes.addOnSuccessListener { nodes ->
            nodes.forEach { messages.sendMessage(it.id, WatchListener.REQUEST_PATH, ByteArray(0)) }
        }
    }

    private fun resourcesVersion(): String = (WearStore.weather(this)?.fetchedAt ?: 0L).toString()

    private fun layout(weather: WearWeather?): LayoutElementBuilders.LayoutElement {
        val column = LayoutElementBuilders.Column.Builder()
            .setWidth(expand())
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .addContent(clock(weather))
        if (weather == null) {
            column.addContent(spacer(6f)).addContent(text(getString(R.string.tile_no_data), 13f, 0xCCFFFFFF.toInt()))
        } else {
            val row = LayoutElementBuilders.Row.Builder()
                .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
            if (WearStore.icon(this) != null) {
                row.addContent(
                    LayoutElementBuilders.Image.Builder()
                        .setResourceId(ICON_ID)
                        .setWidth(dp(34f))
                        .setHeight(dp(34f))
                        .build(),
                ).addContent(LayoutElementBuilders.Spacer.Builder().setWidth(dp(6f)).build())
            }
            row.addContent(text("${weather.temperature}°", 26f, 0xFFFFFFFF.toInt(), bold = true))
            column.addContent(spacer(4f)).addContent(row.build())
            val range = if (weather.min != null && weather.max != null) "  ${weather.max}° / ${weather.min}°" else ""
            column.addContent(text(weather.condition + range, 13f, 0xEEFFFFFF.toInt()))
            if (weather.place.isNotBlank()) column.addContent(text(weather.place, 12f, 0x99FFFFFF.toInt()))
        }
        return LayoutElementBuilders.Box.Builder()
            .setWidth(expand())
            .setHeight(expand())
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
            .addContent(column.build())
            .build()
    }

    /** Hodiny a minúty ako dynamický text – hodinky ich prepínajú samy každú minútu. */
    private fun clock(weather: WearWeather?): LayoutElementBuilders.LayoutElement {
        // Čas od dnešnej miestnej polnoci (schéma 1.200 – funguje aj na starších hodinkách;
        // zónový čas DynamicZonedDateTime vyžaduje renderer 1.300). Kotva sa obnoví s dlaždicou.
        val midnight = LocalDate.now(ZoneId.systemDefault()).atStartOfDay(ZoneId.systemDefault()).toInstant()
        val sinceMidnight = DynamicInstant.withSecondsPrecision(midnight)
            .durationUntil(DynamicInstant.platformTimeWithSecondsPrecision())
        val hour24 = sinceMidnight.hoursPart
        val minute = sinceMidnight.minutesPart
        val hour = if (weather?.use24h == false) hour24.plus(11).rem(12).plus(1) else hour24
        val twoDigits = DynamicInt32.IntFormatter.Builder().setMinIntegerDigits(2).build()
        val hourColor = (weather?.hourColor ?: 0xFFFFFAF7L).toInt()
        val minuteColor = (weather?.minuteColor ?: 0xFFFFAD80L).toInt()
        return LayoutElementBuilders.Row.Builder()
            .addContent(dynamicText(hour.format(twoDigits), hourColor))
            .addContent(dynamicText(minute.format(twoDigits), minuteColor))
            .build()
    }

    private fun dynamicText(value: androidx.wear.protolayout.expression.DynamicBuilders.DynamicString, color: Int) =
        LayoutElementBuilders.Text.Builder()
            .setText(TypeBuilders.StringProp.Builder("--").setDynamicValue(value).build())
            .setLayoutConstraintsForDynamicText(TypeBuilders.StringLayoutConstraint.Builder("00").build())
            .setFontStyle(
                LayoutElementBuilders.FontStyle.Builder()
                    .setSize(sp(54f))
                    .setWeight(LayoutElementBuilders.FONT_WEIGHT_BOLD)
                    .setColor(argb(color))
                    .build(),
            )
            .build()

    private fun text(value: String, size: Float, color: Int, bold: Boolean = false) =
        LayoutElementBuilders.Text.Builder()
            .setText(value)
            .setMaxLines(1)
            .setFontStyle(
                LayoutElementBuilders.FontStyle.Builder()
                    .setSize(sp(size))
                    .setColor(argb(color))
                    .setWeight(if (bold) LayoutElementBuilders.FONT_WEIGHT_BOLD else LayoutElementBuilders.FONT_WEIGHT_NORMAL)
                    .build(),
            )
            .build()

    private fun spacer(height: Float) = LayoutElementBuilders.Spacer.Builder().setHeight(dp(height)).build()

    private fun <T : Any> immediate(block: () -> T): ListenableFuture<T> =
        CallbackToFutureAdapter.getFuture { completer ->
            completer.set(block())
            "tile"
        }

    private companion object {
        const val ICON_ID = "weather_icon"
        const val ICON_PX = 96
        const val FRESHNESS_MS = 30 * 60_000L
    }
}
