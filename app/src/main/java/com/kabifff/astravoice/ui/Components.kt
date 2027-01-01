package com.kabifff.astravoice.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.kabifff.astravoice.features.ThemePalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AstraTheme(palette: ThemePalette, content: @Composable () -> Unit) {
    val background = Color(palette.background)
    val primary = Color(palette.primary)
    fun raised(amount: Float) = lerp(background, primary, amount)
    val colors = darkColorScheme(
        primary = primary, onPrimary = background, secondary = Color(palette.accent), onSecondary = background,
        primaryContainer = raised(.28f), onPrimaryContainer = Color.White, secondaryContainer = raised(.28f), onSecondaryContainer = Color.White,
        background = background, onBackground = Color.White, surface = background, onSurface = Color.White,
        surfaceVariant = raised(.16f), onSurfaceVariant = Color(0xFFD6D3DE),
        surfaceContainerLowest = background, surfaceContainerLow = raised(.09f), surfaceContainer = raised(.11f),
        surfaceContainerHigh = raised(.14f), surfaceContainerHighest = raised(.18f), outline = raised(.6f), outlineVariant = raised(.3f),
    )
    MaterialTheme(colorScheme = colors, content = content)
}

@Composable
fun Section(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    ElevatedCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
            content()
        }
    }
}

@Composable
fun Note(text: String) = Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

/** Result of something the user just did. */
@Composable
fun Feedback(text: String, problem: Boolean = false) {
    if (text.isNotBlank()) Text(text, color = if (problem) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary)
}

@Composable
fun ChoiceRow(label: String, selected: Boolean, detail: String? = null, onSelect: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(selected, role = Role.RadioButton, onClick = onSelect),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected, onClick = null)
        Column(Modifier.padding(start = 12.dp)) {
            Text(label)
            if (detail != null) Note(detail)
        }
    }
}

@Composable
fun ToggleRow(label: String, checked: Boolean, detail: String? = null, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(label)
            if (detail != null) Note(detail)
        }
        Switch(checked, onCheckedChange = null, enabled = enabled)
    }
}

/** Runs blocking work off the main thread and hands the result back to the screen, if it is still there. */
@Composable
fun rememberBackground(): (block: () -> Unit, after: (Throwable?) -> Unit) -> Unit {
    val scope = rememberCoroutineScope()
    return { block, after -> scope.launch { after(withContext(Dispatchers.IO) { runCatching(block).exceptionOrNull() }) } }
}
