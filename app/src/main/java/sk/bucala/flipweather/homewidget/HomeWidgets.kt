package sk.bucala.flipweather.homewidget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.util.Log
import android.util.SizeF
import android.graphics.Bitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import sk.bucala.flipweather.FlipWeatherApp
import sk.bucala.flipweather.data.model.WeatherSnapshot
import sk.bucala.flipweather.settings.WidgetSettings
import sk.bucala.flipweather.settings.WidgetStyle
import sk.bucala.flipweather.ui.homewidget.WidgetAppearance
import sk.bucala.flipweather.ui.homewidget.FunAnimation
import sk.bucala.flipweather.ui.homewidget.TapCounter
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.ConcurrentHashMap

/**
 * Aktualizácia widgetov na ploche.
 *
 * Celý widget sa prekreslí, keď sa zmení počasie, nastavenia, veľkosť widgetu, jazyk/časové
 * pásmo alebo dátum (polnoc → posun predpovede). Preklápací dizajn má čas v TextClock, ktorý
 * sa prekresľuje sám. Jednoduchý dizajn má čas ako bitmapu vo zvolenom fonte, ktorú raz za
 * minútu obnoví [ClockTicker] čiastočnou aktualizáciou – iba keď zariadenie nespí.
 */
object HomeWidgets {

    const val ACTION_REFRESH = "sk.bucala.flipweather.action.REFRESH_WIDGETS"

    /** Ťuk na widget mimo počasia (easter egg: niekoľko rýchlych ťuknutí prehrá GIF). */
    const val ACTION_CLOCK_TAP = "sk.bucala.flipweather.action.CLOCK_TAP"

    /** Počet ťuknutí pre easter egg – nesie ho priamo intent ťuku (bez čítania nastavení). */
    const val EXTRA_TAPS = "sk.bucala.flipweather.extra.TAPS"
    private const val TAG = "HomeWidgets"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Do kedy (epoch ms) práve hrá hodinové prekvapenie; 0 = nehrá. */
    @Volatile
    private var funUntilMs = 0L

    /** Veľkosť, pre ktorú bol widget naposledy celý vykreslený (iba v pamäti procesu). */
    private val renderedSizes = ConcurrentHashMap<Int, SizeF>()

    /**
     * Kópia rozloženia, ktorou bol widget naposledy celý vykreslený. Pri každom plnom prekreslení
     * sa prepne: launcher pri rovnakom rozložení iba prepoužije existujúce pohľady a na niektorých
     * (napr. Xiaomi/HyperOS) sa pridané snímky GIF-u ani animovanej ikony potom nerozbehnú –
     * ukázali sa až v režime úprav plochy, keď sa widget vytvoril nanovo. Iné rozloženie =
     * launcher widget vždy vytvorí nanovo a ViewFlippery sa rozbehnú samé (autoStart).
     */
    private val layoutAlt = ConcurrentHashMap<Int, Boolean>()

    /**
     * Widgety jednoduchého dizajnu, do ktorých počas prekvapenia posiela snímky aplikácia
     * (čiastočné aktualizácie ako pri čase). Launcher HyperOS ViewFlipper so snímkami GIF-u na
     * ploche nerozbehol (v náhľade v aplikácii hral) – tento spôsob od ViewFlipperu nezávisí.
     */
    private val livePlans = ConcurrentHashMap<Int, HomeWidgetRenderer.FunLivePlan>()

    @Volatile
    private var liveJob: Job? = null

    private const val LAYOUT_PREFS = "widget_layout"

    /** Posledná kópia rozloženia widgetu – aj po reštarte procesu (inak by sa nemusela prepnúť). */
    private fun lastAlt(context: Context, id: Int): Boolean? = layoutAlt[id]
        ?: context.getSharedPreferences(LAYOUT_PREFS, Context.MODE_PRIVATE)
            .takeIf { it.contains("alt_$id") }
            ?.getBoolean("alt_$id", false)
            ?.also { layoutAlt[id] = it }

    private fun rememberAlt(context: Context, id: Int, alt: Boolean) {
        layoutAlt[id] = alt
        context.getSharedPreferences(LAYOUT_PREFS, Context.MODE_PRIVATE).edit().putBoolean("alt_$id", alt).apply()
    }

    fun component(context: Context) = ComponentName(context, ClockWeatherWidgetProvider::class.java)

    fun widgetIds(context: Context): IntArray =
        AppWidgetManager.getInstance(context).getAppWidgetIds(component(context))

    /** Prekreslí všetky widgety (z aplikácie, Workera alebo receivera). */
    suspend fun updateAll(context: Context) {
        val ids = widgetIds(context)
        if (ids.isEmpty()) {
            cancelMidnight(context)
            ClockTicker.cancel(context)
            FunScheduler.cancel(context)
            renderedSizes.clear()
            layoutAlt.clear()
            livePlans.clear()
            return
        }
        update(context, ids)
    }

    /** Nastavenia každého widgetu: spoločné, alebo s vlastným vzhľadom. */
    private suspend fun settingsById(context: Context, ids: IntArray): Map<Int, WidgetSettings> {
        val store = (context.applicationContext as FlipWeatherApp).container.settingsStore
        val global = store.settings.first()
        val own = store.perWidget.first()
        return ids.associateWith { id -> own[id]?.let(global::withAppearanceOf) ?: global }
    }

    suspend fun update(context: Context, ids: IntArray) {
        val app = context.applicationContext as FlipWeatherApp
        val global = app.container.settingsStore.settings.first()
        val byId = settingsById(context, ids)
        val snapshot = app.container.repository.snapshot.first()
        val manager = AppWidgetManager.getInstance(context)
        val today = LocalDate.now(ZoneId.systemDefault())
        val funNow = global.funAnimation && System.currentTimeMillis() < funUntilMs
        withContext(Dispatchers.Default) {
            for (id in ids) {
                val settings = byId.getValue(id)
                renderedSizes.remove(id)
                val alt = lastAlt(context, id) != true
                val live = funNow && settings.style == WidgetStyle.SIMPLE
                runCatching {
                    manager.updateAppWidget(id, HomeWidgetRenderer.build(context, manager, id, settings, snapshot, today, funNow, alt, funLive = live))
                    rememberAlt(context, id, alt)
                    val plan = if (live) HomeWidgetRenderer.funLivePlan(context, manager, id, settings, snapshot, today, alt) else null
                    if (plan != null) livePlans[id] = plan else livePlans.remove(id)
                    if (funNow) FunDiagnostics.recordResult(context, FunDiagnostics.Result.SHOWN)
                    renderedSizes[id] = HomeWidgetRenderer.renderedSize(context, manager, id)
                }.recoverCatching { error ->
                    // Snímky animácie môžu prekročiť limit launchera/Binderu → aspoň statický widget.
                    if (!settings.homeAnimation && !funNow) throw error
                    Log.w(TAG, "Widget $id s animáciou sa nezmestil, kreslím statický", error)
                    if (funNow) FunDiagnostics.recordResult(context, FunDiagnostics.Result.FALLBACK_STATIC, error.javaClass.simpleName + ": " + error.message?.take(120))
                    livePlans.remove(id)
                    val still = settings.copy(homeAnimation = false)
                    manager.updateAppWidget(id, HomeWidgetRenderer.build(context, manager, id, still, snapshot, today, funActive = false, alt = alt))
                    rememberAlt(context, id, alt)
                    renderedSizes[id] = HomeWidgetRenderer.renderedSize(context, manager, id)
                }.onFailure { Log.w(TAG, "Widget $id sa nepodarilo vykresliť", it) }
            }
        }
        // Budíky platia pre všetky widgety, nielen pre práve prekreslené.
        val all = settingsById(context, widgetIds(context)).values
        scheduleRefresh(context, all, snapshot)
        if (all.any { it.style == WidgetStyle.SIMPLE }) ClockTicker.scheduleNext(context) else ClockTicker.cancel(context)
        if (global.funAnimation) FunScheduler.scheduleNext(context, global.funIntervalMin) else FunScheduler.cancel(context)
    }

    /**
     * Hodinové prekvapenie: [start] = prekreslí widgety so snímkami animácie (iba pri svietiacom
     * displeji, ak nejde o [force] z aplikácie) a naplánuje koniec; inak widgety vráti do pokoja.
     */
    suspend fun playFun(context: Context, start: Boolean, force: Boolean = false) {
        val app = context.applicationContext as FlipWeatherApp
        val settings = app.container.settingsStore.settings.first()
        if (start && settings.funAnimation && (force || FunScheduler.screenOn(context)) && FunFrames.count(context) > 0) {
            val now = System.currentTimeMillis()
            // Koniec tesne po poslednej snímke; prázdny chvost pokryje prípadné meškanie budíka.
            funUntilMs = now + FunAnimation.durationMs(
                FunFrames.count(context),
                FunFrames.frameMs(context),
                (settings.funFadeS * 1000).toInt(),
                settings.funCycles,
            ) + FUN_END_MARGIN_MS
            liveJob?.cancel()
            updateAll(context)
            FunScheduler.scheduleEnd(context, funUntilMs)
            // Volajúci (receiver s goAsync) počká, kým snímky dobehnú – inak by systém proces
            // po skončení broadcastu mohol zmraziť uprostred animácie. Celé je to ~16 s (< 60 s).
            playLive(context, settings, funUntilMs)
        } else {
            liveJob?.cancel()
            val wasPlaying = funUntilMs != 0L || !start
            funUntilMs = 0L
            if (wasPlaying) updateAll(context) else if (settings.funAnimation) FunScheduler.scheduleNext(context, settings.funIntervalMin)
        }
    }

    /** Pre BroadcastReceiver (budíky [FunScheduler]). */
    fun funAsync(context: Context, pending: BroadcastReceiver.PendingResult, start: Boolean) {
        val appContext = context.applicationContext
        scope.launch {
            try {
                playFun(appContext, start)
            } finally {
                pending.finish()
            }
        }
    }

    /** Tlačidlo „Prehrať teraz" v nastaveniach – aplikácia je v popredí. */
    fun playFunNow(context: Context) {
        val appContext = context.applicationContext
        scope.launch { playFun(appContext, start = true, force = true) }
    }

    private const val FUN_END_MARGIN_MS = 400L

    /** Pošle snímky GIF-u do widgetov z [livePlans] v rytme `fun_frame_ms` a počká na koniec. */
    private suspend fun playLive(context: Context, settings: WidgetSettings, untilMs: Long) {
        if (livePlans.isEmpty()) return
        val job = scope.launch { pushFunFrames(context, settings, untilMs) }
        liveJob = job
        job.join()
    }

    private suspend fun pushFunFrames(context: Context, settings: WidgetSettings, untilMs: Long) {
        val manager = AppWidgetManager.getInstance(context)
        val stepMs = FunFrames.frameMs(context).coerceAtLeast(MIN_LIVE_STEP_MS).toLong()
        val steps = FunAnimation.steps(
            FunFrames.count(context),
            FunFrames.frameMs(context),
            (settings.funFadeS * 1000).toInt(),
            settings.funCycles,
        )
        val bitmaps = HashMap<Int, List<Bitmap>>()
        fun frames(height: Int) = bitmaps.getOrPut(height) { FunFrames.load(context, height) }
        val start = SystemClock.elapsedRealtime()
        var last = -1
        var pushed = 0
        try {
            while (scope.isActive) {
                val elapsed = SystemClock.elapsedRealtime() - start
                // Pri meškaní sa snímky preskočia – animácia drží tempo, nespomalí sa.
                val index = (elapsed / stepMs).toInt()
                if (index >= steps.size || System.currentTimeMillis() > untilMs || livePlans.isEmpty()) break
                if (index != last) {
                    last = index
                    if (index % SCREEN_CHECK_STEPS == 0 && !FunScheduler.screenOn(context)) break
                    val step = steps[index]
                    for ((id, plan) in livePlans) {
                        val bitmap = frames(plan.heightPx).getOrNull(step.frame) ?: continue
                        runCatching { manager.partiallyUpdateAppWidget(id, HomeWidgetRenderer.funLiveFrame(context, plan, bitmap, step.alpha)) }
                            .onSuccess { pushed++ }
                            .onFailure { Log.w(TAG, "Snímka GIF-u pre widget $id neprešla", it) }
                    }
                }
                delay((stepMs - (SystemClock.elapsedRealtime() - start) % stepMs).coerceAtLeast(1))
            }
        } finally {
            // Skryť poslednú snímku hneď; plné prekreslenie na konci (budík) vrstvu odstráni.
            for ((id, plan) in livePlans) {
                runCatching { manager.partiallyUpdateAppWidget(id, HomeWidgetRenderer.funLiveFrame(context, plan, null, 0)) }
            }
            FunDiagnostics.recordLiveFrames(context, pushed)
        }
    }

    /** Častejšie ako 10× za sekundu launcher aj tak nestíha prekresľovať. */
    private const val MIN_LIVE_STEP_MS = 100

    /** Displej sa kontroluje raz za ~1 s (pri zhasnutí sa posielanie zastaví). */
    private const val SCREEN_CHECK_STEPS = 10

    private val clockTaps = TapCounter()

    /**
     * Ťuk na widget (broadcast – nič neprekrýva plochu, takže launcher doručí aj rýchle klikanie).
     * Posledný z [taps] rýchlych ťuknutí prehrá GIF hneď, ak je easter egg zapnutý.
     */
    fun clockTapAsync(context: Context, pending: BroadcastReceiver.PendingResult, taps: Int) {
        val appContext = context.applicationContext
        val triggered = clockTaps.tap(SystemClock.elapsedRealtime(), taps)
        FunDiagnostics.recordTap(appContext, if (triggered) taps else clockTaps.count, taps)
        if (!triggered) {
            pending.finish()
            return
        }
        scope.launch {
            try {
                val app = appContext as FlipWeatherApp
                val settings = app.container.settingsStore.settings.first()
                when {
                    !(settings.funAnimation && settings.funEasterEgg) ->
                        FunDiagnostics.recordResult(appContext, FunDiagnostics.Result.DISABLED)
                    FunFrames.count(appContext) == 0 ->
                        FunDiagnostics.recordResult(appContext, FunDiagnostics.Result.NO_FRAMES)
                    else -> playFun(appContext, start = true, force = true)
                }
            } finally {
                pending.finish()
            }
        }
    }

    /**
     * Nová minúta: jednoduchý dizajn dostane iba nový obrázok času (čiastočná aktualizácia).
     * Widget, ktorý sa medzitým zmenil (alebo ho tento proces ešte nevykreslil), sa prekreslí celý.
     */
    suspend fun tick(context: Context) {
        val ids = widgetIds(context)
        if (ids.isEmpty()) {
            ClockTicker.cancel(context)
            return
        }
        val app = context.applicationContext as FlipWeatherApp
        val byId = settingsById(context, ids)
        if (byId.values.none { it.style == WidgetStyle.SIMPLE }) {
            ClockTicker.cancel(context)
            return
        }
        val snapshot = app.container.repository.snapshot.first()
        val manager = AppWidgetManager.getInstance(context)
        val today = LocalDate.now(ZoneId.systemDefault())
        val stale = mutableListOf<Int>()
        withContext(Dispatchers.Default) {
            for (id in ids) {
                val settings = byId.getValue(id)
                if (settings.style != WidgetStyle.SIMPLE) continue
                runCatching {
                    val alt = lastAlt(context, id)
                    val partial = if (alt == null) null
                    else HomeWidgetRenderer.clockTick(context, manager, id, settings, snapshot, today, renderedSizes[id], alt)
                    if (partial == null) stale += id else manager.partiallyUpdateAppWidget(id, partial)
                }.onFailure {
                    Log.w(TAG, "Čas widgetu $id sa nepodarilo obnoviť", it)
                    stale += id
                }
            }
        }
        if (stale.isNotEmpty()) update(context, stale.toIntArray()) else ClockTicker.scheduleNext(context)
    }

    /** Pre BroadcastReceiver: obnoví čas na pozadí a potom uvoľní [pending]. */
    fun tickAsync(context: Context, pending: BroadcastReceiver.PendingResult) {
        val appContext = context.applicationContext
        scope.launch {
            try {
                tick(appContext)
            } finally {
                pending.finish()
            }
        }
    }

    /** Pre BroadcastReceiver: prácu dokončí na pozadí a potom uvoľní [pending]. */
    fun updateAsync(context: Context, pending: BroadcastReceiver.PendingResult, ids: IntArray? = null) {
        val appContext = context.applicationContext
        scope.launch {
            try {
                if (ids == null) updateAll(appContext) else update(appContext, ids)
            } finally {
                pending.finish()
            }
        }
    }

    /**
     * Nepresný budík (bez povolenia na presné budíky) na najbližšie celé prekreslenie: krátko
     * po polnoci, alebo skôr pri zmene vzhľadu (nočný režim od západu slnka, farba oblohy
     * počas svitania a západu). Typ RTC – zariadenie kvôli nemu nebudí.
     */
    private fun scheduleRefresh(context: Context, settings: Collection<WidgetSettings>, snapshot: WeatherSnapshot?) {
        val zone = ZoneId.systemDefault()
        val now = System.currentTimeMillis()
        val midnight = LocalDate.now(zone).plusDays(1).atStartOfDay(zone).plusMinutes(1).toInstant().toEpochMilli()
        val sun = WidgetAppearance.sunTimes(snapshot, LocalDate.now(zone))
        val appearance = settings.mapNotNull { WidgetAppearance.nextChangeMs(it, now, zone, sun) }.minOrNull()
        val at = minOf(midnight, appearance ?: Long.MAX_VALUE)
        context.getSystemService(AlarmManager::class.java)?.set(AlarmManager.RTC, at, midnightIntent(context))
    }

    /** Widgety odstránené z plochy – ich vlastné nastavenia už netreba. */
    fun deletedAsync(context: Context, pending: BroadcastReceiver.PendingResult, ids: IntArray) {
        val appContext = context.applicationContext
        scope.launch {
            try {
                (appContext as FlipWeatherApp).container.settingsStore.removeWidgets(ids)
            } finally {
                pending.finish()
            }
        }
    }

    private fun cancelMidnight(context: Context) {
        context.getSystemService(AlarmManager::class.java)?.cancel(midnightIntent(context))
    }

    private fun midnightIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, ClockWeatherWidgetProvider::class.java).setAction(ACTION_REFRESH),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}
