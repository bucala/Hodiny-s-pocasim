package sk.bucala.flipweather.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import sk.bucala.flipweather.R

/**
 * Malá ikona „i": vysvetlenie zložitejšieho nastavenia sa ukáže až po ťuknutí (dialóg),
 * aby obrazovka nastavení nebola zaplnená opisnými textami.
 */
@Composable
internal fun InfoDot(title: String, text: String) {
    var open by remember { mutableStateOf(false) }
    val label = stringResource(R.string.info_open)
    Box(
        Modifier
            .size(36.dp)
            .clickable(role = Role.Button, onClickLabel = label) { open = true },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(20.dp)
                .border(1.5.dp, Color(0x99FFFFFF), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text("i", color = Color(0xCCFFFFFF), fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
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

/** Nadpis voľby, voliteľne s [info] (ikona „i" s vysvetlením). */
@Composable
internal fun Label(text: String, info: String? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text, color = Color.White, style = MaterialTheme.typography.titleSmall)
        if (info != null) InfoDot(text, info)
    }
}

/** Prepínač, voliteľne s [info] (ikona „i" s vysvetlením). */
@Composable
internal fun Toggle(text: String, checked: Boolean, info: String? = null, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Text(text, color = Color.White, modifier = Modifier.weight(1f, fill = false))
            if (info != null) InfoDot(text, info)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

/** Sekcia s nadpisom (a voliteľne s [info]). */
@Composable
internal fun Section(title: String, info: String? = null, content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Color(0xFF1A1F27), MaterialTheme.shapes.large)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = Color.White, style = MaterialTheme.typography.titleMedium)
            if (info != null) InfoDot(title, info)
        }
        content()
    }
}

/**
 * Doplnková funkcia so zaškrtávačom v nadpise: ak je vypnutá, sekcia je zbalená (vidno len
 * nadpis), voľby sa ukážu až po zapnutí.
 */
@Composable
internal fun ToggleSection(
    title: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    info: String? = null,
    content: @Composable () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Color(0xFF1A1F27), MaterialTheme.shapes.large)
            .padding(horizontal = 16.dp, vertical = if (checked) 16.dp else 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Text(title, color = Color.White, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f, fill = false))
                if (info != null) InfoDot(title, info)
            }
            Spacer(Modifier.width(8.dp))
            Switch(checked = checked, onCheckedChange = onChange)
        }
        if (checked) content()
    }
}
