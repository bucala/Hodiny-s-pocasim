package sk.bucala.flipweather.ui.settings

import android.Manifest
import android.content.res.Configuration
import android.os.Build
import android.util.SizeF
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import sk.bucala.flipweather.R
import sk.bucala.flipweather.homewidget.BackdropSampler
import sk.bucala.flipweather.homewidget.HomeWidgets
import sk.bucala.flipweather.homewidget.WallpaperSource
import sk.bucala.flipweather.homewidget.WidgetPlacement
import sk.bucala.flipweather.settings.WidgetSettings
import sk.bucala.flipweather.ui.homewidget.Area

private val Hint = Color(0x99FFFFFF)
private val Warning = Color(0xFFFFB38A)

/**
 * Tapeta za widgetom pre náhľad: z čoho sa počítajú farby a čo nakresliť za widget.
 * [image] + [src] = presne tá časť tapety, ktorá je na ploche za widgetom; bez obrázka [fill].
 */
internal class PreviewBackdrop(
    val sampler: BackdropSampler,
    val image: ImageBitmap?,
    val src: IntOffset,
    val srcSize: IntSize,
    val fill: Color,
)

/**
 * Tapeta za náhľadom v nastaveniach (null = farby nesledujú tapetu alebo ju nepoznáme). Prepočíta
 * sa pri návrate do aplikácie (napr. zo systémových nastavení povolenia) a pri otočení displeja.
 */
@Composable
internal fun rememberPreviewBackdrop(settings: WidgetSettings, widthDp: Float, heightDp: Float, widgetId: Int? = null): PreviewBackdrop? {
    val context = LocalContext.current.applicationContext
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    var resumed by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        resumed++
        onPauseOrDispose { }
    }
    val backdrop by produceState<PreviewBackdrop?>(null, settings.adaptToWallpaper, widthDp, heightDp, landscape, resumed, widgetId) {
        value = if (!settings.adaptToWallpaper) null else withContext(Dispatchers.Default) {
            runCatching {
                // Náhľad stojí tam, kde upravovaný (inak prvý) widget na ploche, alebo kde by bol podľa odhadu.
                val id = widgetId ?: HomeWidgets.widgetIds(context).firstOrNull()
                BackdropSampler.of(context, id, SizeF(widthDp, heightDp), landscape)?.let { sampler ->
                    val crop = sampler.crop()
                    PreviewBackdrop(
                        sampler = sampler,
                        image = crop?.first?.asImageBitmap(),
                        src = crop?.second?.let { IntOffset(it.left, it.top) } ?: IntOffset.Zero,
                        srcSize = crop?.second?.let { IntSize(it.width(), it.height()) } ?: IntSize.Zero,
                        fill = Color(sampler.at(Area.WHOLE).color),
                    )
                }
            }.getOrNull()
        }
    }
    return backdrop
}

/** Za náhľad widgetu nakreslí tú časť tapety, ktorá je za ním na ploche. */
internal fun Modifier.previewBackdrop(backdrop: PreviewBackdrop?): Modifier {
    if (backdrop == null) return this
    return drawBehind {
        val image = backdrop.image
        if (image != null && backdrop.srcSize.width > 0 && backdrop.srcSize.height > 0) {
            drawImage(image, srcOffset = backdrop.src, srcSize = backdrop.srcSize, dstSize = IntSize(size.width.toInt(), size.height.toInt()))
        } else {
            drawRect(backdrop.fill)
        }
    }
}

/**
 * Farby podľa tapety: prepínač, prístup k obrázku tapety a stav polohy widgetu
 * (ťuk na widget ju prezradí – pre každú orientáciu zvlášť).
 */
@Composable
internal fun WallpaperAdaptSection(settings: WidgetSettings, update: ((WidgetSettings) -> WidgetSettings) -> Unit) {
    val context = LocalContext.current
    var resumed by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        resumed++
        onPauseOrDispose { }
    }
    val access = remember(resumed) { WallpaperSource.access(context) }
    val live = remember(resumed) { WallpaperSource.isLive(context) }
    // Po zmene prístupu (návrat zo systémových nastavení) načítať tapetu znova a prekresliť widgety.
    val previous = remember { arrayOf(access) }
    LaunchedEffect(access) {
        if (previous[0] == access) return@LaunchedEffect
        previous[0] = access
        WallpaperSource.invalidate()
        if (access != WallpaperSource.Access.GRANTED) WallpaperSource.forgetCopy(context)
        HomeWidgets.refresh(context)
    }
    val storagePermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { resumed++ }

    Toggle(stringResource(R.string.wallpaper_adapt), settings.adaptToWallpaper, info = stringResource(R.string.wallpaper_adapt_hint)) { v ->
        update { it.copy(adaptToWallpaper = v) }
    }
    if (!settings.adaptToWallpaper) return
    when {
        live -> Text(stringResource(R.string.wallpaper_live), color = Hint, style = MaterialTheme.typography.bodySmall)
        access == WallpaperSource.Access.GRANTED ->
            Text(stringResource(R.string.wallpaper_access_granted), color = Hint, style = MaterialTheme.typography.bodySmall)
        else -> {
            Text(stringResource(R.string.wallpaper_access_missing), color = Warning, style = MaterialTheme.typography.bodySmall)
            TextButton(
                onClick = {
                    if (access == WallpaperSource.Access.NEEDS_STORAGE && Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                        storagePermission.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
                    } else {
                        runCatching { context.startActivity(WallpaperSource.allFilesAccessIntent(context)) }
                    }
                },
            ) {
                Text(stringResource(R.string.wallpaper_grant))
            }
        }
    }
    val ids = remember(resumed) { HomeWidgets.widgetIds(context) }
    if (ids.isNotEmpty()) {
        val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
        val known = remember(resumed, landscape) { ids.all { WidgetPlacement.known(context, it, landscape) } }
        Text(
            stringResource(if (known) R.string.wallpaper_place_known else R.string.wallpaper_place_unknown),
            color = Hint,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}
