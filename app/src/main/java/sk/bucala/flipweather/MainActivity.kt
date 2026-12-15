package sk.bucala.flipweather

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.lifecycle.viewmodel.compose.viewModel
import sk.bucala.flipweather.ui.WeatherViewModel
import sk.bucala.flipweather.ui.settings.SettingsScreen

/** Konfigurácia widgetu so živým náhľadom (vzhľad, font, farby, poloha, aktualizácie). */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as FlipWeatherApp).container
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                SettingsScreen(viewModel(factory = WeatherViewModel.factory(container)))
            }
        }
    }
}
