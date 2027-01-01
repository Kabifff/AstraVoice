package com.kabifff.astravoice.ui

import android.content.Intent
import android.os.PowerManager
import android.provider.Settings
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
import com.kabifff.astravoice.HeadsetMicrophone
import com.kabifff.astravoice.VoiceSettings
import com.kabifff.astravoice.features.Assistants
import com.kabifff.astravoice.features.ReplyMode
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

@Composable
fun ReplyModeCard() = Section("Replies") {
    val context = LocalContext.current
    var chosen by remember { mutableStateOf(VoiceSettings.replyMode(context)) }
    ReplyMode.entries.forEach { ChoiceRow(it.label, it == chosen, it.explanation) { chosen = it; VoiceSettings.setReplyMode(context, it) } }
    Note("By voice: \"Hey Pip, whisper mode\", \"text only\" or \"speak normally\".")
    var interrupt by remember { mutableStateOf(VoiceSettings.interruptible(context)) }
    ToggleRow("Interrupt by voice with headphones", interrupt, "Say \"${VoiceSettings.wakes(context)[Assistants.PIP]}, stop\" during a reply. Through the phone's speaker the reply drowns you out, so use Skip reply in the notification there.") {
        interrupt = it; VoiceSettings.setInterruptible(context, it)
    }
}

/** These take effect the next time listening starts. */
@Composable
fun ListeningOptionsCard() = Section("Listening options") {
    val context = LocalContext.current
    var battery by remember { mutableStateOf(VoiceSettings.savesBattery(context)) }
    var headset by remember { mutableStateOf(VoiceSettings.usesHeadset(context)) }
    ToggleRow("Save battery", battery, "Recognizes speech only when there's sound. A very quiet voice may be missed.") { battery = it; VoiceSettings.setSavesBattery(context, it) }
    ToggleRow("Bluetooth headset microphone", headset,
        if (HeadsetMicrophone.supported) "Uses the headset while it's connected. Music through it will sound worse, which is how Bluetooth calls work." else "Needs Android 12 or later.",
        enabled = HeadsetMicrophone.supported) { headset = it; VoiceSettings.setUsesHeadset(context, it) }
    Note("Changes apply the next time you start listening.")
    val exempt = context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)
    Note(if (exempt) "Android isn't limiting AstraVoice in the background." else "Android may stop AstraVoice in the background to save battery. If listening stops by itself, set AstraVoice to unrestricted.")
    if (!exempt) OutlinedButton(onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) } }) { Text("Open battery settings") }
}

@Composable
fun PipCardSettings() = Section("Pip") {
    val context = LocalContext.current
    var still by remember { mutableStateOf(VoiceSettings.still(context)) }
    ToggleRow("Keep Pip still", still, "Pip also stays still when Android's animations are off.") { still = it; VoiceSettings.setStill(context, it) }
}
