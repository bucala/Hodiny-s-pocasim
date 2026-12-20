package sk.bucala.flipweather.homewidget

import android.Manifest
import android.app.WallpaperManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import android.util.Log
import sk.bucala.flipweather.ui.homewidget.Backdrop
import java.io.File
import java.io.FileInputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Obrázok tapety plochy, z ktorého sa zisťuje, čo je za widgetom.
 *
 * Android 8.1–12 ho pustí s povolením na čítanie úložiska, od Androidu 13 (kde inak vráti iba
 * predvolenú tapetu alebo výnimku) iba s „Prístupom ku všetkým súborom".
 * Povolenie je dobrovoľné – bez neho sa farby riadia celkovým tónom tapety, ktorý systém
 * zverejňuje bez povolenia (WallpaperColors). Z úložiska sa nečíta nič iné ako tapeta;
 * zmenšená kópia ostáva v súkromnom priečinku aplikácie.
 */
internal object WallpaperSource {

    private const val TAG = "WallpaperSource"

    /** Dlhšia strana zmenšenej tapety – na vzorky jasu aj na pozadie náhľadu stačí (RGB_565 ≈ 1,6 MB). */
    private const val MAX_SIDE = 640

    private const val CACHE_FILE = "wallpaper_thumb.jpg"
    private const val PREFS = "wallpaper_thumb"

    enum class Access {
        /** Obrázok tapety sa dá prečítať. */
        GRANTED,

        /** Android 13+: treba „Prístup ku všetkým súborom". */
        NEEDS_ALL_FILES,

        /** Android 8.1–12: treba povolenie na čítanie úložiska (fotky a médiá). */
        NEEDS_STORAGE,
    }

    /** Zmenšená tapeta (pixely sa čítajú iba v oblastiach pod widgetom). */
    class Thumb(val id: Int, val bitmap: Bitmap) {
        val width = bitmap.width
        val height = bitmap.height
    }

    @Volatile
    private var cached: Thumb? = null

    /**
     * Android 8.0 tapetu vydá bez povolenia, 8.1–12 s povolením na čítanie úložiska. Od 13 vracia
     * aplikáciám iba predvolenú tapetu; výnimku má „Prístup ku všetkým súborom" (od Androidu 14 –
     * na 13 to závisí od výrobcu).
     */
    fun access(context: Context): Access = when {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1 -> Access.GRANTED
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ->
            if (Environment.isExternalStorageManager()) Access.GRANTED else Access.NEEDS_ALL_FILES
        context.checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED -> Access.GRANTED
        else -> Access.NEEDS_STORAGE
    }

    /** Systémová obrazovka povolenia „Prístup ku všetkým súborom" pre túto aplikáciu (Android 11+). */
    fun allFilesAccessIntent(context: Context): Intent =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${context.packageName}"))
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
        }

    /** Živá tapeta (animovaná) – obrázok nie je, ostáva celkový tón. */
    fun isLive(context: Context): Boolean = runCatching { WallpaperManager.getInstance(context).wallpaperInfo != null }.getOrDefault(false)

    /** Identifikátor aktuálnej tapety plochy – mení sa pri každej zmene (bez povolenia). */
    fun id(context: Context): Int = runCatching { WallpaperManager.getInstance(context).getWallpaperId(WallpaperManager.FLAG_SYSTEM) }.getOrDefault(-1)

    /** Zmenšená tapeta plochy, alebo null (bez prístupu, živá tapeta, chyba). */
    fun thumb(context: Context): Thumb? {
        if (access(context) != Access.GRANTED || isLive(context)) return null
        val id = id(context)
        cached?.takeIf { it.id == id }?.let { return it }
        synchronized(this) {
            cached?.takeIf { it.id == id }?.let { return it }
            val thumb = loadCached(context, id) ?: decode(context)?.let { Thumb(id, it) }?.also { save(context, it) }
            cached = thumb
            return thumb
        }
    }

    /** Bez obrázka: tón celej tapety (Android 8.1+, nápoveda „tmavý text" od Androidu 12). */
    fun overall(context: Context): Backdrop? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) return null
        val colors = runCatching { WallpaperManager.getInstance(context).getWallpaperColors(WallpaperManager.FLAG_SYSTEM) }.getOrNull() ?: return null
        val primary = Backdrop.of(colors.primaryColor.toArgb())
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return primary
        val darkText = colors.colorHints and android.app.WallpaperColors.HINT_SUPPORTS_DARK_TEXT != 0
        // Nápoveda systému je spoľahlivejšia než jas jednej farby: posunie ho na správnu stranu.
        return if (darkText) Backdrop(max(primary.luminance, 0.6f), primary.color) else Backdrop(minOf(primary.luminance, 0.12f), primary.color)
    }

    /** Tapeta sa zmenila (alebo sa zmenil prístup) – načítať znova. */
    fun invalidate() {
        cached = null
    }

    private fun decode(context: Context): Bitmap? {
        val manager = WallpaperManager.getInstance(context)
        val fromFile = runCatching {
            manager.getWallpaperFile(WallpaperManager.FLAG_SYSTEM)?.use { pfd ->
                FileInputStream(pfd.fileDescriptor).use { input ->
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeStream(input, null, bounds)
                    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@use null
                    input.channel.position(0)
                    var sample = 1
                    while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE) sample *= 2
                    BitmapFactory.decodeStream(
                        input,
                        null,
                        BitmapFactory.Options().apply {
                            inSampleSize = sample
                            inPreferredConfig = Bitmap.Config.RGB_565
                        },
                    )
                }
            }
        }.onFailure { Log.w(TAG, "Súbor tapety sa nedal prečítať", it) }.getOrNull()
        val bitmap = fromFile ?: runCatching {
            // Predvolená tapeta systému nemá súbor – vtedy z Drawable.
            val drawable = manager.drawable ?: return@runCatching null
            val w = drawable.intrinsicWidth.takeIf { it > 0 } ?: return@runCatching null
            val h = drawable.intrinsicHeight.takeIf { it > 0 } ?: return@runCatching null
            val scale = minOf(1f, MAX_SIDE.toFloat() / max(w, h))
            Bitmap.createBitmap((w * scale).roundToInt().coerceAtLeast(1), (h * scale).roundToInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888).also {
                drawable.setBounds(0, 0, it.width, it.height)
                drawable.draw(Canvas(it))
            }
        }.onFailure { Log.w(TAG, "Tapeta sa nedala načítať", it) }.getOrNull()
        return bitmap?.let(::fit)
    }

    /** Na [MAX_SIDE]; tapeta je nepriehľadná → RGB_565 (polovičná pamäť, na priemer jasu stačí). */
    private fun fit(bitmap: Bitmap): Bitmap {
        val scale = minOf(1f, MAX_SIDE.toFloat() / max(bitmap.width, bitmap.height))
        val w = (bitmap.width * scale).roundToInt().coerceAtLeast(1)
        val h = (bitmap.height * scale).roundToInt().coerceAtLeast(1)
        val scaled = if (scale < 1f) Bitmap.createScaledBitmap(bitmap, w, h, true) else bitmap
        if (scaled.config == Bitmap.Config.RGB_565) return scaled
        return scaled.copy(Bitmap.Config.RGB_565, false).also { if (scaled !== bitmap) scaled.recycle() }
    }

    // Zmenšená kópia prežije reštart procesu (HyperOS ho ukončuje často) – netreba znova dekódovať.

    private fun loadCached(context: Context, id: Int): Thumb? {
        if (context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt("id", Int.MIN_VALUE) != id) return null
        val file = File(context.cacheDir, CACHE_FILE)
        if (!file.exists()) return null
        return runCatching {
            BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.RGB_565 })?.let { Thumb(id, it) }
        }.getOrNull()
    }

    private fun save(context: Context, thumb: Thumb) {
        runCatching {
            File(context.cacheDir, CACHE_FILE).outputStream().use { thumb.bitmap.compress(Bitmap.CompressFormat.JPEG, 92, it) }
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt("id", thumb.id).apply()
        }.onFailure { Log.w(TAG, "Kópiu tapety sa nepodarilo uložiť", it) }
    }

    /** Pri odobratí prístupu zmazať aj zmenšenú kópiu. */
    fun forgetCopy(context: Context) {
        cached = null
        runCatching { File(context.cacheDir, CACHE_FILE).delete() }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    }
}
