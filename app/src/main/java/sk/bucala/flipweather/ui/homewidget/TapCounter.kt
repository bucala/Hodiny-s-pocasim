package sk.bucala.flipweather.ui.homewidget

/**
 * Počítadlo rýchlych ťuknutí pre easter egg na widgete. Ťuky prichádzajú ako broadcasty
 * (launcher ich doručí aj pri rýchlom klikaní, nič neprekrýva plochu). Séria sa preruší,
 * ak medzi dvoma ťuknutiami uplynie viac ako [gapMs].
 */
class TapCounter(private val gapMs: Long = 1_000L) {

    /** Počet ťuknutí v aktuálnej sérii (po spustení 0). */
    var count = 0
        private set
    private var lastMs = Long.MIN_VALUE

    /** Zaznamená ťuk v čase [nowMs]; vráti true pri [target]-tom ťuku série (a začne odznova). */
    @Synchronized
    fun tap(nowMs: Long, target: Int): Boolean {
        if (lastMs == Long.MIN_VALUE || nowMs - lastMs > gapMs || nowMs < lastMs) count = 0
        count++
        lastMs = nowMs
        if (count >= target.coerceAtLeast(1)) {
            count = 0
            lastMs = Long.MIN_VALUE
            return true
        }
        return false
    }
}
