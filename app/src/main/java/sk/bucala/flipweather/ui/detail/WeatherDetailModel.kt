package sk.bucala.flipweather.ui.detail

import sk.bucala.flipweather.data.model.DayDetail
import sk.bucala.flipweather.data.model.HourlyForecast
import sk.bucala.flipweather.data.model.WeatherSnapshot
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

enum class DetailTab { TODAY, TOMORROW, WEEK, RADAR }

/**
 * Čistá logika okna s detailom počasia (bez Androidu) – výber dní a hodín pre záložky,
 * náhradné dáta pre staršiu cache bez [WeatherSnapshot.details] a pomocné prepočty.
 */
object WeatherDetailModel {

    /** Dnešný dátum miesta: z detailných dní / predpovede, inak z času stiahnutia v pásme zariadenia. */
    fun today(snapshot: WeatherSnapshot, zone: ZoneId = ZoneId.systemDefault()): LocalDate =
        snapshot.details?.days?.firstOrNull()?.date
            ?: snapshot.details?.hourly?.firstOrNull()?.time?.toLocalDate()
            ?: snapshot.forecast.firstOrNull()?.date?.minusDays(1)
            ?: Instant.ofEpochMilli(snapshot.fetchedAtEpochMs).atZone(zone).toLocalDate()

    /** Dni pre záložku „7 dní" (vrátane dneška); bez detailov aspoň 3-dňová predpoveď widgetu. */
    fun week(snapshot: WeatherSnapshot): List<DayDetail> =
        snapshot.details?.days?.takeIf { it.isNotEmpty() }
            ?: snapshot.forecast.map { DayDetail(it.date, it.condition, it.minC, it.maxC) }

    fun day(snapshot: WeatherSnapshot, tab: DetailTab): DayDetail? {
        val today = today(snapshot)
        val date = if (tab == DetailTab.TOMORROW) today.plusDays(1) else today
        return week(snapshot).firstOrNull { it.date == date }
    }

    /** Hodiny pre graf: „Dnes" = najbližších 24 h, „Zajtra" = hodiny zajtrajšieho dňa. */
    fun hours(snapshot: WeatherSnapshot, tab: DetailTab): List<HourlyForecast> {
        val hourly = snapshot.details?.hourly.orEmpty()
        return when (tab) {
            DetailTab.TODAY -> hourly.take(24)
            DetailTab.TOMORROW -> {
                val tomorrow = today(snapshot).plusDays(1)
                hourly.filter { it.time.toLocalDate() == tomorrow }
            }
            DetailTab.WEEK, DetailTab.RADAR -> emptyList()
        }
    }

    /** Index svetovej strany (0 = S/N, 1 = SV/NE … 7 = SZ/NW) zo smeru vetra v stupňoch. */
    fun compassIndex(degrees: Int): Int = (((degrees % 360 + 360) % 360) / 45.0).roundToInt() % 8

    /**
     * Zvislé pozície bodov grafu teplôt v intervale [top, bottom] (vyššia teplota = menšie y).
     * Pri konštantnej teplote ostane krivka v strede.
     */
    fun chartY(temps: List<Double>, top: Float, bottom: Float): List<Float> {
        if (temps.isEmpty()) return emptyList()
        val min = temps.min()
        val max = temps.max()
        val span = max - min
        return temps.map { t ->
            if (span < 1e-6) (top + bottom) / 2f else (bottom - (t - min) / span * (bottom - top)).toFloat()
        }
    }

    /** Relatívna poloha min–max pruhu dňa v rámci celého týždňa (0..1). */
    fun rangeFraction(day: DayDetail, week: List<DayDetail>): Pair<Float, Float> {
        val lo = week.minOf { it.minC }
        val hi = week.maxOf { it.maxC }
        val span = (hi - lo).takeIf { it > 1e-6 } ?: return 0f to 1f
        return ((day.minC - lo) / span).toFloat() to ((day.maxC - lo) / span).toFloat()
    }
}
