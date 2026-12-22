@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package sk.bucala.flipweather.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import sk.bucala.flipweather.R
import kotlin.math.roundToInt

/** Vysvetlenie zložitejšieho nastavenia – ukáže sa až po ťuknutí, aby obrazovku nezapĺňal text. */
@Composable
internal fun InfoDot(title: String, text: String) {
    var open by remember { mutableStateOf(false) }
    IconButton(onClick = { open = true }) {
        Icon(
            SettingsIcons.Info,
            contentDescription = "${stringResource(R.string.info_open)}: $title",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            confirmButton = { TextButton(onClick = { open = false }) { Text(stringResource(R.string.info_close)) } },
            title = { Text(title) },
            text = { Text(text) },
        )
    }
}

/** Nadpis voľby, voliteľne s [info]. */
@Composable
internal fun Label(text: String, info: String? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f, fill = false))
        if (info != null) InfoDot(text, info)
    }
}

/** Doplnkový text pod voľbou. */
@Composable
internal fun HintText(text: String, warning: Boolean = false) {
    Text(
        text,
        color = if (warning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
}

/** Prepínač, voliteľne s [info]. Ťuknúť sa dá na celý riadok. */
@Composable
internal fun Toggle(text: String, checked: Boolean, info: String? = null, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(checked, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f, fill = false))
            if (info != null) InfoDot(text, info)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = null)
    }
}

/** Skupina súvisiacich volieb na jednej karte. */
@Composable
internal fun Section(title: String, info: String? = null, content: @Composable () -> Unit) {
    SettingsCard {
        Row(Modifier.heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
            SectionTitle(title, Modifier.weight(1f, fill = false))
            if (info != null) InfoDot(title, info)
        }
        content()
    }
}

/** Doplnková funkcia s prepínačom v nadpise: vypnutá je zbalená, voľby sa ukážu po zapnutí. */
@Composable
internal fun ToggleSection(
    title: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    info: String? = null,
    content: @Composable () -> Unit,
) {
    SettingsCard {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .toggleable(checked, role = Role.Switch, onValueChange = onChange),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                SectionTitle(title, Modifier.weight(1f, fill = false))
                if (info != null) InfoDot(title, info)
            }
            Spacer(Modifier.width(12.dp))
            Switch(checked = checked, onCheckedChange = null)
        }
        if (checked) content()
    }
}

@Composable
private fun SectionTitle(title: String, modifier: Modifier) = Text(
    title,
    color = MaterialTheme.colorScheme.primary,
    style = MaterialTheme.typography.titleMedium,
    modifier = modifier.semantics { heading() },
)

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) { content() }
    }
}

/** Výber jednej možnosti: 2–3 ako segmentové tlačidlo, viac ako štítky (všetky viditeľné naraz). */
@Composable
internal fun <T> ChipRow(items: List<T>, selected: T, label: @Composable (T) -> String, onSelect: (T) -> Unit) {
    if (items.size in 2..3) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            items.forEachIndexed { index, item ->
                SegmentedButton(
                    selected = item == selected,
                    onClick = { onSelect(item) },
                    shape = SegmentedButtonDefaults.itemShape(index, items.size),
                    icon = {},
                ) { Text(label(item), maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
        }
    } else {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items.forEach { item ->
                FilterChip(selected = item == selected, onClick = { onSelect(item) }, label = { Text(label(item)) })
            }
        }
    }
}

/**
 * Posuvník s popisom a hodnotou. Hodnota sa zaokrúhli na násobok [step] a uloží sa iba pri zmene;
 * počas ťahania sa ukazuje vlastná poloha (nečaká na uloženie, takže posuvník neskáče späť).
 */
@Composable
internal fun SettingSlider(
    label: @Composable (Float) -> String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    step: Float,
    info: String? = null,
    enabled: Boolean = true,
    onChange: (Float) -> Unit,
) {
    var dragging by remember { mutableStateOf(false) }
    var shown by remember { mutableFloatStateOf(value) }
    LaunchedEffect(value) { if (!dragging) shown = value }
    Label(label(shown), info)
    Slider(
        value = shown,
        onValueChange = { raw ->
            dragging = true
            // Celé stotiny – 0,05 sa v pohyblivej čiarke nesčíta presne.
            val next = ((raw / step).roundToInt() * step * 100).roundToInt() / 100f
            val snapped = next.coerceIn(range.start, range.endInclusive)
            if (snapped != shown) {
                shown = snapped
                onChange(snapped)
            }
        },
        onValueChangeFinished = { dragging = false },
        valueRange = range,
        enabled = enabled,
    )
}
