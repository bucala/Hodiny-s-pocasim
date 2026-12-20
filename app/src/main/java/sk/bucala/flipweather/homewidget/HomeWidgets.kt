package sk.bucala.flipweather.homewidget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.os.SystemClock
import android.util.Log
import android.util.SizeF
import android.graphics.Bitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import sk.bucala.flipweather.FlipWeatherApp
import sk.bucala.flipweather.data.model.WeatherSnapshot
import sk.bucala.flipweather.settings.WidgetSettings
import sk.bucala.flipweather.settings.WidgetStyle
import sk.bucala.flipweather.ui.homewidget.WidgetAppearance
import sk.bucala.flipweather.ui.homewidget.FunAnimation
import sk.bucala.flipweather.ui.homewidget.TapCounter
import sk.bucala.flipweather.ui.weather.isAnimated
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

    /** Easter egg je zapnutý (inak ťuk slúži iba na zistenie polohy widgetu). */
    const val EXTRA_EGG = "sk.bucala.flipweather.extra.EGG"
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

    /** Živé snímky dobehli a vrstvu skryli samé (koncový budík potom nič neprekresľuje). */
    @Volatile
    private var liveCleanEnd = false

    /** Niektorý widget (preklápacie karty) dostal GIF vo ViewFlipperi → na konci prekresliť. */
    @Volatile
    private var flipperFun = false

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

    /** Rozloženie posledného úplného vykreslenia jednoduchého dizajnu (svetlé / tmavé texty…). */
    private val renderedLayouts = ConcurrentHashMap<Int, Int>()

    private fun lastLayout(context: Context, id: Int): Int? = renderedLayouts[id]
        ?: context.getSharedPreferences(LAYOUT_PREFS, Context.MODE_PRIVATE)
            .takeIf { it.contains("layout_$id") }
            ?.getInt("layout_$id", 0)
            ?.also { renderedLayouts[id] = it }

    private fun rememberLayout(context: Context, id: Int, views: android.widget.RemoteViews, settings: WidgetSettings) {
        if (settings.style != WidgetStyle.SIMPLE) return
        renderedLayouts[id] = views.layoutId
        context.getSharedPreferences(LAYOUT_PREFS, Context.MODE_PRIVATE).edit().putInt("layout_$id", views.layoutId).apply()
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
            renderedLayouts.clear()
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

    /**
     * @param keepLayout prekresliť do toho istého rozloženia (launcher pohľady iba prepoužije,
     *   nevytvára ich nanovo → nepreblikne). Vhodné, keď sa iba odoberá animácia ikony.
     */
    suspend fun update(context: Context, ids: IntArray, keepLayout: Boolean = false) {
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
                val previous = lastAlt(context, id)
                // Preklápacie karty dostanú GIF vo ViewFlipperi – ten sa na HyperOS rozbehne iba v novom rozložení.
                val alt = if (keepLayout && previous != null && settings.style == WidgetStyle.SIMPLE) previous else previous != true
                val live = funNow && settings.style == WidgetStyle.SIMPLE
                runCatching {
                    val views = HomeWidgetRenderer.build(context, manager, id, settings, snapshot, today, funNow, alt, funLive = live)
                    manager.updateAppWidget(id, views)
                    rememberAlt(context, id, alt)
                    rememberLayout(context, id, views, settings)
                    val plan = if (live) HomeWidgetRenderer.funLivePlan(context, manager, id, settings, snapshot, today, alt) else null
                    if (plan != null) livePlans[id] = plan else livePlans.remove(id)
                    if (funNow && !live) flipperFun = true
                    if (funNow) FunDiagnostics.recordResult(context, FunDiagnostics.Result.SHOWN)
                    renderedSizes[id] = HomeWidgetRenderer.renderedSize(context, manager, id)
                    rememberLook(context, id, settings)
                }.recoverCatching { error ->
                    // Snímky animácie môžu prekročiť limit launchera/Binderu → aspoň statický widget.
                    if (!settings.homeAnimation && !funNow) throw error
                    Log.w(TAG, "Widget $id s animáciou sa nezmestil, kreslím statický", error)
                    if (funNow) FunDiagnostics.recordResult(context, FunDiagnostics.Result.FALLBACK_STATIC, error.javaClass.simpleName + ": " + error.message?.take(120))
                    livePlans.remove(id)
                    val still = settings.copy(homeAnimation = false)
                    val views = HomeWidgetRenderer.build(context, manager, id, still, snapshot, today, funActive = false, alt = alt)
                    manager.updateAppWidget(id, views)
                    rememberAlt(context, id, alt)
                    rememberLayout(context, id, views, settings)
                    renderedSizes[id] = HomeWidgetRenderer.renderedSize(context, manager, id)
                    rememberLook(context, id, settings)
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
     * Hodinové prekvapenie: [start] = spustí animáciu (iba pri svietiacom displeji, ak nejde o
     * [force] z aplikácie) a naplánuje poistný koniec; inak widgety vráti do pokoja.
     *
     * Jednoduchý dizajn: vrstva sa pripraví čiastočnou aktualizáciou a snímky posiela aplikácia
     * (žiadne celé prekreslenie → launcher widget nevytvára nanovo a na začiatku nepreblikne).
     * Preklápacie karty (RemoteViews pre viac veľkostí) dostanú snímky vo ViewFlipperi.
     */
    suspend fun playFun(context: Context, start: Boolean, force: Boolean = false) {
        val app = context.applicationContext as FlipWeatherApp
        val settings = app.container.settingsStore.settings.first()
        if (start && settings.funAnimation && (force || FunScheduler.screenOn(context)) && FunFrames.count(context) > 0) {
            liveJob?.cancelAndJoin()
            liveCleanEnd = false
            val ids = widgetIds(context)
            if (ids.isEmpty()) return
            fun until() = System.currentTimeMillis() + FunAnimation.durationMs(
                FunFrames.count(context),
                FunFrames.frameMs(context),
                (settings.funFadeS * 1000).toInt(),
                settings.funCycles,
            ) + FUN_END_MARGIN_MS
            // Celé prekreslenie do toho istého rozloženia (bez nového vytvorenia → nepreblikne):
            // aktuálny čas a statická ikona počasia. Launcher (HyperOS) pri každej čiastočnej
            // aktualizácii znova použije celý widget – s 36 snímkami animovanej ikony by to pri
            // 10 snímkach GIF-u za sekundu obsah rozhádzalo (poskakovanie) a launcher zahltilo.
            funUntilMs = until()
            update(context, ids, keepLayout = true)
            val manager = AppWidgetManager.getInstance(context)
            val bitmaps = HashMap<Int, List<Bitmap>>()
            withContext(Dispatchers.Default) {
                // Snímky dekódovať vopred – inak prvé sekundy animácie trhane preskakovali.
                for (plan in livePlans.values) bitmaps.getOrPut(plan.heightPx) { FunFrames.load(context, plan.heightPx) }
                for ((id, plan) in livePlans) {
                    runCatching { manager.partiallyUpdateAppWidget(id, HomeWidgetRenderer.funLiveSetup(context, plan)) }
                        .onFailure {
                            Log.w(TAG, "Vrstvu GIF-u pre widget $id sa nepodarilo pripraviť", it)
                            livePlans.remove(id)
                        }
                }
            }
            // Koniec tesne po poslednej snímke (rátané až po príprave); budík je iba poistka.
            funUntilMs = until()
            FunScheduler.scheduleEnd(context, funUntilMs)
            // Snímky dobehnú tu; receiver broadcast drží najviac 8 s ([holdBriefly]), potom
            // proces žije ďalej (zmrazenie nečinného procesu prichádza až s oneskorením).
            playLive(context, settings, bitmaps)
        } else {
            liveJob?.cancelAndJoin()
            val wasPlaying = funUntilMs != 0L || !start
            // Živé snímky sa skončili samé a vrstvu skryli → netreba celé prekreslenie (bliklo by).
            // Animovanú ikonu počasia treba po GIF-e vrátiť → celé prekreslenie (už po zmiznutí).
            val clean = liveCleanEnd && !flipperFun && !animatedIcon(context)
            funUntilMs = 0L
            flipperFun = false
            liveCleanEnd = false
            when {
                wasPlaying && !clean -> updateAll(context)
                settings.funAnimation -> FunScheduler.scheduleNext(context, settings.funIntervalMin)
            }
        }
    }

    /** Z čoho sa počítali farby (tapeta, poloha) – [tick] pri zmene prekreslí celý widget. */
    private fun rememberLook(context: Context, id: Int, settings: WidgetSettings) {
        WidgetPlacement.rememberSignature(context, id, if (settings.adaptToWallpaper) WidgetPlacement.signature(context, id) else null)
    }

    /** Farby widgetu už nezodpovedajú tapete alebo polohe (nová tapeta, povolenie, ťuk inde). */
    private fun lookChanged(context: Context, id: Int, settings: WidgetSettings): Boolean =
        settings.adaptToWallpaper && WidgetPlacement.signature(context, id) != WidgetPlacement.renderedSignature(context, id)

    private suspend fun animatedIcon(context: Context): Boolean {
        val ids = widgetIds(context)
        if (ids.isEmpty()) return false
        return settingsById(context, ids).values.any { it.homeAnimation && it.iconSet.isAnimated }
    }

    /** Pre BroadcastReceiver (budíky [FunScheduler]). */
    fun funAsync(context: Context, pending: BroadcastReceiver.PendingResult, start: Boolean) {
        val appContext = context.applicationContext
        holdBriefly(pending, scope.launch { playFun(appContext, start) })
    }

    /** Zmeškané prehranie (displej bol zhasnutý) → iba naplánovať ďalšie. */
    fun funMissedAsync(context: Context, pending: BroadcastReceiver.PendingResult) {
        val appContext = context.applicationContext
        scope.launch {
            try {
                val settings = (appContext as FlipWeatherApp).container.settingsStore.settings.first()
                if (settings.funAnimation) FunScheduler.scheduleNext(appContext, settings.funIntervalMin)
            } finally {
                pending.finish()
            }
        }
    }

    /**
     * Broadcast sa drží, kým [job] beží (proces sa medzitým nezmrazí), najviac však
     * [MAX_HOLD_MS]. GIF trvá ~16 s – pri otvorenom okne aplikácie (napr. detail počasia) by
     * dlhšie držaný broadcast systém ohlásil ako „aplikácia nereaguje" (limit 10 s).
     */
    private fun holdBriefly(pending: BroadcastReceiver.PendingResult, job: Job) {
        scope.launch {
            try {
                withTimeoutOrNull(MAX_HOLD_MS) { job.join() }
            } finally {
                pending.finish()
            }
        }
    }

    private const val MAX_HOLD_MS = 8_000L

    /** Prekresliť všetky widgety na pozadí (napr. po udelení prístupu k tapete). */
    fun refresh(context: Context) {
        val appContext = context.applicationContext
        scope.launch { runCatching { updateAll(appContext) } }
    }

    /** Tlačidlo „Prehrať teraz" v nastaveniach – aplikácia je v popredí. */
    fun playFunNow(context: Context) {
        val appContext = context.applicationContext
        scope.launch { playFun(appContext, start = true, force = true) }
    }

    private const val FUN_END_MARGIN_MS = 1_500L

    /** Pošle snímky GIF-u do widgetov z [livePlans] v rytme `fun_frame_ms` a počká na koniec. */
    private suspend fun playLive(context: Context, settings: WidgetSettings, bitmaps: HashMap<Int, List<Bitmap>>) {
        if (livePlans.isEmpty()) return
        val job = scope.launch { pushFunFrames(context, settings, bitmaps) }
        liveJob = job
        job.join()
    }

    private suspend fun pushFunFrames(context: Context, settings: WidgetSettings, bitmaps: HashMap<Int, List<Bitmap>>) {
        val manager = AppWidgetManager.getInstance(context)
        val stepMs = FunFrames.frameMs(context).coerceAtLeast(MIN_LIVE_STEP_MS).toLong()
        val steps = FunAnimation.steps(
            FunFrames.count(context),
            FunFrames.frameMs(context),
            (settings.funFadeS * 1000).toInt(),
            settings.funCycles,
        )
        fun frames(height: Int) = bitmaps.getOrPut(height) { FunFrames.load(context, height) }
        val start = SystemClock.elapsedRealtime()
        var last = -1
        var pushed = 0
        var finished = false
        try {
            while (true) {
                val elapsed = SystemClock.elapsedRealtime() - start
                // Pri meškaní sa snímky preskočia – animácia drží tempo, nespomalí sa.
                val index = (elapsed / stepMs).toInt()
                if (index >= steps.size) {
                    finished = true
                    break
                }
                if (livePlans.isEmpty()) break
                if (index != last) {
                    last = index
                    // Pri zhasnutom displeji netreba posielať ďalej – zvyšok vrstvu iba skryje.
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
            // Posledná snímka už je takmer priehľadná (miznutie); vrstvu hneď skryť bez prekreslenia.
            for ((id, plan) in livePlans) {
                runCatching { manager.partiallyUpdateAppWidget(id, HomeWidgetRenderer.funLiveHide(context, plan)) }
            }
            livePlans.clear()
            FunFrames.release()
            liveCleanEnd = finished || !FunScheduler.screenOn(context)
            FunDiagnostics.recordLiveFrames(context, pushed)
        }
    }

    /** Častejšie ako 10× za sekundu launcher aj tak nestíha prekresľovať. */
    private const val MIN_LIVE_STEP_MS = 100

    /** Displej sa kontroluje raz za ~1 s (pri zhasnutí sa posielanie zastaví). */
    private const val SCREEN_CHECK_STEPS = 10

    private val clockTaps = TapCounter()

    /** Widgety, ktorým ťuk prezradil novú polohu – prekreslia sa chvíľu po poslednom ťuknutí. */
    private val placementPending: MutableSet<Int> = ConcurrentHashMap.newKeySet()

    @Volatile
    private var placementJob: Job? = null

    /** Rýchle ťukanie (easter egg) nemá rušiť prekreslenie – počká sa, kým ťukanie skončí. */
    private const val PLACEMENT_DELAY_MS = 2_500L

    /**
     * Ťuk na widget (broadcast – nič neprekrýva plochu, takže launcher doručí aj rýchle klikanie).
     * [bounds] = obdĺžnik widgetu na obrazovke (poloha pre farby podľa tapety). Posledný z [taps]
     * rýchlych ťuknutí prehrá GIF hneď, ak je easter egg ([egg]) zapnutý.
     */
    fun clockTapAsync(
        context: Context,
        pending: BroadcastReceiver.PendingResult,
        taps: Int,
        egg: Boolean = true,
        appWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID,
        bounds: Rect? = null,
    ) {
        val appContext = context.applicationContext
        if (bounds != null && appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID &&
            runCatching { WidgetPlacement.record(appContext, appWidgetId, bounds) }.getOrDefault(false)
        ) {
            placementPending += appWidgetId
        }
        val triggered = egg && clockTaps.tap(SystemClock.elapsedRealtime(), taps)
        if (egg) FunDiagnostics.recordTap(appContext, if (triggered) taps else clockTaps.count, taps)
        if (!triggered) {
            val placed = schedulePlacementUpdate(appContext)
            if (placed != null) holdBriefly(pending, placed) else pending.finish()
            return
        }
        // GIF prekreslí všetky widgety (aj s novou polohou) – samostatné prekreslenie netreba.
        placementJob?.cancel()
        placementPending.clear()
        val job = scope.launch {
            val app = appContext as FlipWeatherApp
            val settings = app.container.settingsStore.settings.first()
            when {
                !(settings.funAnimation && settings.funEasterEgg) ->
                    FunDiagnostics.recordResult(appContext, FunDiagnostics.Result.DISABLED)
                FunFrames.count(appContext) == 0 ->
                    FunDiagnostics.recordResult(appContext, FunDiagnostics.Result.NO_FRAMES)
                else -> playFun(appContext, start = true, force = true)
            }
        }
        holdBriefly(pending, job)
    }

    /** Po poslednom ťuknutí prekreslí widgety s novou polohou (farby podľa tapety pod nimi). */
    private fun schedulePlacementUpdate(context: Context): Job? {
        if (placementPending.isEmpty()) return null
        placementJob?.cancel()
        return scope.launch {
            delay(PLACEMENT_DELAY_MS)
            val ids = placementPending.toIntArray()
            placementPending.removeAll(ids.toSet())
            val adapt = settingsById(context, ids).filterValues { it.adaptToWallpaper }.keys
            if (adapt.isNotEmpty()) update(context, adapt.toIntArray())
        }.also { placementJob = it }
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
                    // Po reštarte procesu (na HyperOS časté) veľkosť v pamäti chýba – rozloženie je
                    // však uložené a zmenu veľkosti hlási launcher sám (onAppWidgetOptionsChanged),
                    // takže netreba celé prekreslenie, ktoré by widget vytvorilo nanovo (bliklo by).
                    val rendered = renderedSizes[id] ?: if (alt != null) {
                        HomeWidgetRenderer.renderedSize(context, manager, id).also { renderedSizes[id] = it }
                    } else null
                    val partial = if (alt == null || lookChanged(context, id, settings)) null
                    else HomeWidgetRenderer.clockTick(context, manager, id, settings, snapshot, today, rendered, alt, lastLayout(context, id))
                    if (partial == null) stale += id else manager.partiallyUpdateAppWidget(id, partial)
                }.onFailure {
                    Log.w(TAG, "Čas widgetu $id sa nepodarilo obnoviť", it)
                    stale += id
                }
            }
        }
        if (stale.isNotEmpty()) update(context, stale.toIntArray()) else ClockTicker.scheduleNext(context)
    }

    /** Hneď po odomknutí: čas na ploche nesmie čakať na oneskorený minútový budík. */
    fun tickNow(context: Context) {
        val appContext = context.applicationContext
        scope.launch { runCatching { tick(appContext) } }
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
                WidgetPlacement.forget(appContext, ids)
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
