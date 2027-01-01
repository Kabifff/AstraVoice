package com.kabifff.astravoice.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.kabifff.astravoice.VoiceSettings
import com.kabifff.astravoice.features.Themes
import com.kabifff.astravoice.features.WakeSensitivity

@Composable
fun SensitivityCard() = Section("Wake sensitivity") {
    val context = LocalContext.current
    var chosen by remember { mutableStateOf(VoiceSettings.sensitivity(context)) }
    WakeSensitivity.entries.forEach { ChoiceRow(it.label, it == chosen, it.explanation) { chosen = it; VoiceSettings.setSensitivity(context, it) } }
}

@Composable
fun ReplyLengthCard() = Section("Longest reply") {
    val context = LocalContext.current
    var chosen by remember { mutableIntStateOf(VoiceSettings.replyTokens(context)) }
    Note("Also limits what one question to Claude, ChatGPT or Gemini can cost.")
    listOf(512 to "Short", 1024 to "Normal", 4096 to "Long, and best for models that think first").forEach { (tokens, label) ->
        ChoiceRow(label, tokens == chosen, "Up to $tokens tokens") { chosen = tokens; VoiceSettings.setReplyTokens(context, tokens) }
    }
}

@Composable
fun AppearanceCard(theme: String, onTheme: (String) -> Unit) = Section("Appearance") {
    Themes.palettes.forEach { ChoiceRow(it.id, it.id == theme) { onTheme(it.id) } }
}

@Composable
fun UpdatesCard(status: String, canInstall: Boolean, onCheck: () -> Unit, onInstall: () -> Unit) = Section("Updates") {
    Note(status)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = onCheck) { Text("Check for updates") }
        if (canInstall) Button(onClick = onInstall) { Text("Download update") }
    }
}
