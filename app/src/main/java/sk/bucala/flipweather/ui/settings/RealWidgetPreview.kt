package sk.bucala.flipweather.ui.settings

import android.annotation.SuppressLint
import android.content.Context
import android.util.Log
import android.util.SizeF
import android.view.MotionEvent
import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import sk.bucala.flipweather.data.model.WeatherSnapshot
import sk.bucala.flipweather.homewidget.BackdropSampler
import sk.bucala.flipweather.homewidget.HomeWidgetRenderer
import sk.bucala.flipweather.settings.WidgetSettings

/**
 * Skutočný widget v aplikácii: rovnaké RemoteViews, aké dostane launcher, aplikované do
 * obyčajného FrameLayoutu. Čo je tu, to bude na ploche (font, ikony, doska, nočný režim…).
 * Ťuky sa zachytia, nič sa neotvára.
 */
@Composable
internal fun RealWidgetPreview(
    settings: WidgetSettings,
    snapshot: WeatherSnapshot?,
    widthDp: Float,
    heightDp: Float,
    modifier: Modifier = Modifier,
    /** Tapeta za widgetom (farby podľa nej); null = farby presne podľa nastavení. */
    backdrop: BackdropSampler? = null,
) {
    val context = LocalContext.current
    var views by remember { mutableStateOf<RemoteViews?>(null) }
    // Čas jednoduchého štýlu je obrázok → nový každú minútu.
    var minute by remember { mutableLongStateOf(System.currentTimeMillis() / 60_000) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000 - System.currentTimeMillis() % 60_000 + 100)
            minute = System.currentTimeMillis() / 60_000
        }
    }
    // Iba nastavenia, ktoré widget mení (okno s počasím, frekvencia… náhľad neprekreslia).
    val relevant = remember(settings) { settings.widgetRelevant() }
    LaunchedEffect(relevant, snapshot, widthDp, heightDp, minute, backdrop) {
        delay(PREVIEW_DEBOUNCE_MS)
        views = withContext(Dispatchers.Default) {
            runCatching {
                HomeWidgetRenderer.buildPreview(context.applicationContext, relevant, snapshot, SizeF(widthDp, heightDp), backdrop = backdrop)
            }.onFailure { Log.w("RealWidgetPreview", "Náhľad sa nepodarilo vykresliť", it) }.getOrNull()
        }
    }
    AndroidView(
        factory = { PreviewFrame(it) },
        update = { it.show(views) },
        modifier = modifier.size(widthDp.dp, heightDp.dp),
    )
}

private const val PREVIEW_DEBOUNCE_MS = 120L

/** Rám pre RemoteViews – ťuky nepustí ďalej (žiadny easter egg ani okno s počasím). */
private class PreviewFrame(context: Context) : FrameLayout(context) {
    private var shown: RemoteViews? = null

    fun show(views: RemoteViews?) {
        if (views == null || views === shown) return
        val previous = shown
        shown = views
        val current = getChildAt(childCount - 1)
        // Rovnaké rozloženie → prekresliť existujúce pohľady na mieste (bez nového inflate).
        if (current != null && previous != null && previous.layoutId == views.layoutId) {
            val ok = runCatching { views.reapply(context, current) }
                .onFailure { Log.w("RealWidgetPreview", "RemoteViews sa nedali prekresliť na mieste", it) }
                .isSuccess
            if (ok) return
        }
        val view = runCatching { views.apply(context, this) }
            .onFailure { Log.w("RealWidgetPreview", "RemoteViews sa nedali použiť", it) }
            .getOrNull() ?: return
        // Nový widget najprv navrch, starý preč až po jeho prvom vykreslení – inak na jeden
        // snímok zostal prázdny rám (náhľad „preblikol").
        addView(view, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        val stale = (0 until childCount - 1).map { getChildAt(it) }
        if (stale.isNotEmpty()) post { stale.forEach { if (it.parent === this) removeView(it) } }
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean = true

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean = true
}
