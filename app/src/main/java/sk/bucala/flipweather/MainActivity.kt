package sk.bucala.flipweather

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.lifecycle.viewmodel.compose.viewModel
import sk.bucala.flipweather.ui.WeatherViewModel
import sk.bucala.flipweather.ui.settings.SettingsScreen
import sk.bucala.flipweather.ui.weather.LocalAnimationsActive

/** Konfigurácia widgetu so živým náhľadom (vzhľad, font, farby, poloha, aktualizácie). */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as FlipWeatherApp).container
        setContent {
            // Animácie bežia iba pri viditeľnom okne (pri zhasnutom displeji je aktivita STOPPED).
            val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
            CompositionLocalProvider(LocalAnimationsActive provides lifecycleState.isAtLeast(Lifecycle.State.STARTED)) {
                MaterialTheme(colorScheme = darkColorScheme()) {
                    SettingsScreen(viewModel(factory = WeatherViewModel.factory(container)))
                }
            }
        }
    }
}
