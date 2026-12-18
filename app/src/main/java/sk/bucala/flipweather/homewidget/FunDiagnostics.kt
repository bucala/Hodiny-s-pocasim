package sk.bucala.flipweather.homewidget

import android.content.Context

/**
 * Diagnostika easter eggu: posledný ťuk na widget a výsledok posledného spustenia GIF-u.
 * Ukazuje sa v nastaveniach, aby sa dalo zistiť, kde sa reťazec ťuk → GIF zastavil.
 */
object FunDiagnostics {

    enum class Result { SHOWN, FALLBACK_STATIC, DISABLED, NO_FRAMES }

    data class Snapshot(
        val lastTapMs: Long,
        val tapInSeries: Int,
        val tapTarget: Int,
        val lastResultMs: Long,
        val result: Result?,
        val detail: String?,
        /** Snímky, ktoré aplikácia poslala do widgetu pri poslednom prehraní (-1 = nikdy). */
        val liveFrames: Int,
        val liveAtMs: Long,
    )

    private const val PREFS = "fun_diagnostics"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun recordTap(context: Context, inSeries: Int, target: Int) {
        prefs(context).edit()
            .putLong("tap_at", System.currentTimeMillis())
            .putInt("tap_n", inSeries)
            .putInt("tap_target", target)
            .apply()
    }

    fun recordResult(context: Context, result: Result, detail: String? = null) {
        prefs(context).edit()
            .putLong("result_at", System.currentTimeMillis())
            .putString("result", result.name)
            .putString("detail", detail)
            .apply()
    }

    fun recordLiveFrames(context: Context, frames: Int) {
        prefs(context).edit()
            .putInt("live_frames", frames)
            .putLong("live_at", System.currentTimeMillis())
            .apply()
    }

    fun read(context: Context): Snapshot {
        val p = prefs(context)
        return Snapshot(
            lastTapMs = p.getLong("tap_at", 0L),
            tapInSeries = p.getInt("tap_n", 0),
            tapTarget = p.getInt("tap_target", 0),
            lastResultMs = p.getLong("result_at", 0L),
            result = p.getString("result", null)?.let { name -> Result.entries.firstOrNull { it.name == name } },
            detail = p.getString("detail", null),
            liveFrames = p.getInt("live_frames", -1),
            liveAtMs = p.getLong("live_at", 0L),
        )
    }
}
