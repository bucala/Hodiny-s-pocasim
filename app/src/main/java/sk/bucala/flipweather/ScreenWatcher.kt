package sk.bucala.flipweather

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import sk.bucala.flipweather.homewidget.HomeWidgets

/**
 * Rozsvietenie a odomknutie displeja. Čas jednoduchého dizajnu je obrázok, ktorý kým zariadenie
 * spí, nikto neobnovuje – preto sa pošle hneď pri rozsvietení (ešte pod zamykacou obrazovkou),
 * nie až po odomknutí alebo keď systém doručí odložený minútový budík.
 *
 * Tieto broadcasty sa v manifeste prijímať nedajú, receiver žije s procesom. Že proces žije,
 * zaručuje služba (nastavenie „Okamžitý čas po rozsvietení"); bez nej ostáva minútový budík.
 */
object ScreenWatcher {

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            // Rozsvietenie pošle čas; odomknutie je poistka (v tej istej minúte už nič neposiela).
            HomeWidgets.tickNow(context)
        }
    }

    fun register(app: FlipWeatherApp) {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
            priority = IntentFilter.SYSTEM_HIGH_PRIORITY - 1
        }
        // Iba chránené systémové broadcasty → flag exportu netreba (posielať ich smie len systém).
        app.registerReceiver(receiver, filter)
    }
}
