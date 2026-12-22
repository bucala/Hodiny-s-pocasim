package sk.bucala.flipweather.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import sk.bucala.flipweather.R

private val Presets = listOf(
    0xFFFFFAF7, 0xFFFFAD80, 0xFFFF7A3D, 0xFFFFD54F, 0xFFB9F6CA,
    0xFF7FDBFF, 0xFF82B1FF, 0xFFFF8FB1, 0xFFB0B6BE, 0xFF212121,
)

/** Výber farby: predvoľby + vlastný odtieň/sýtosť/jas. Hodnota je ARGB Long. */
@Composable
fun ColorPicker(
    label: String,
    color: Long,
    onColorChange: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Swatch(Color(color.toInt()), selected = true) { expanded = !expanded }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Presets.forEach { preset ->
                Swatch(Color(preset.toInt()), selected = preset == color) { onColorChange(preset) }
            }
            val custom = stringResource(R.string.color_custom)
            Box(
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Brush.sweepGradient(HueColors))
                    .border(3.dp, if (expanded) MaterialTheme.colorScheme.primary else Color.Transparent, CircleShape)
                    .clickable(role = Role.Button) { expanded = !expanded }
                    .semantics { contentDescription = custom },
            )
        }
        if (expanded) {
            HsvSliders(color, onColorChange)
        }
    }
}

@Composable
private fun Swatch(color: Color, selected: Boolean, onClick: () -> Unit) {
    val name = "#%06X".format(color.toArgb() and 0xFFFFFF)
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(color)
            .border(
                if (selected) 3.dp else 1.dp,
                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                CircleShape,
            )
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = name },
    )
}

/** Dlhšie ako uloženie jednej hodnoty – počas ťahania sa staršie hodnoty ignorujú. */
private const val EXTERNAL_CHANGE_MS = 150L

private val HueColors = (0..6).map { Color.hsv((it * 60f) % 360f, 1f, 1f) }

@Composable
private fun HsvSliders(color: Long, onColorChange: (Long) -> Unit) {
    fun argb(h: Float, s: Float, v: Float) = Color.hsv(h, s, v).toArgb().toLong() and 0xFFFFFFFFL
    fun hsvOf(c: Long) = FloatArray(3).also { android.graphics.Color.colorToHSV(c.toInt(), it) }
    // Odtieň a sýtosť si pamätá výber sám – z čiernej alebo sivej farby sa späť vypočítať nedajú.
    var hsv by remember { mutableStateOf(hsvOf(color)) }
    var sent by remember { mutableLongStateOf(color) }
    LaunchedEffect(color) {
        // Zmena zvonka (predvoľba); vlastné hodnoty sa vracajú z úložiska s oneskorením.
        if (color != sent) {
            delay(EXTERNAL_CHANGE_MS)
            hsv = hsvOf(color)
            sent = color
        }
    }
    fun emit(h: Float = hsv[0], s: Float = hsv[1], v: Float = hsv[2]) {
        hsv = floatArrayOf(h, s, v)
        sent = argb(h, s, v)
        onColorChange(sent)
    }
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(12.dp))
            .padding(12.dp),
    ) {
        Text(stringResource(R.string.color_hue), style = MaterialTheme.typography.labelLarge)
        GradientTrack(Brush.horizontalGradient(HueColors))
        Slider(hsv[0], { emit(h = it) }, valueRange = 0f..359.9f, colors = sliderColors())
        Text(stringResource(R.string.color_saturation), style = MaterialTheme.typography.labelLarge)
        GradientTrack(Brush.horizontalGradient(listOf(Color.hsv(hsv[0], 0f, hsv[2]), Color.hsv(hsv[0], 1f, hsv[2]))))
        Slider(hsv[1], { emit(s = it) }, colors = sliderColors())
        Text(stringResource(R.string.color_brightness), style = MaterialTheme.typography.labelLarge)
        GradientTrack(Brush.horizontalGradient(listOf(Color.Black, Color.hsv(hsv[0], hsv[1], 1f))))
        Slider(hsv[2], { emit(v = it) }, colors = sliderColors())
    }
}

@Composable
private fun GradientTrack(brush: Brush) {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
            .height(6.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(brush),
    )
}

@Composable
private fun sliderColors() = SliderDefaults.colors(
    thumbColor = MaterialTheme.colorScheme.primary,
    activeTrackColor = Color.Transparent,
    inactiveTrackColor = Color.Transparent,
)
