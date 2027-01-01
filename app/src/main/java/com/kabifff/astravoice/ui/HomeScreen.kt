package com.kabifff.astravoice.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kabifff.astravoice.ListeningService
import com.kabifff.astravoice.Usage
import com.kabifff.astravoice.VoiceDiagnostics
import com.kabifff.astravoice.VoiceSettings
import com.kabifff.astravoice.features.Assistants

@Composable
fun Header(version: String) = Row(verticalAlignment = Alignment.CenterVertically) {
    PipFace(Modifier.size(88.dp))
    Spacer(Modifier.width(14.dp))
    Column {
        Text("AstraVoice", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text("Your cosmic companion", color = MaterialTheme.colorScheme.secondary)
        Text("Version $version", style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
fun ListeningCard(modelReady: Boolean, modelStatus: String, notice: String, onImport: () -> Unit, onStart: () -> Unit, onStop: () -> Unit) {
    val context = LocalContext.current
    val live by VoiceDiagnostics.snapshot.collectAsState()
    Section("Listening") {
        Text(if (live.running) live.state else "Not listening", color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.titleMedium)
        if (notice.isNotBlank()) Feedback(notice, problem = true)
        if (live.error.isNotBlank()) Feedback(live.error, problem = true)
        if (live.running && !live.paused) {
            LinearProgressIndicator(progress = { live.level / 100f }, modifier = Modifier.fillMaxWidth())
            Note("Microphone: ${live.source.ifBlank { "starting" }}, level ${live.level}%")
            if (live.words.isNotBlank()) Note("Heard: ${live.words}")
        } else if (!live.running) {
            val wakes = remember { VoiceSettings.wakes(context) }
            Note("Say a wake phrase, then your question: " + Assistants.all.filter { it.hasApi }.joinToString { "\"${wakes[it.id]}\" for ${it.id}" } + ".")
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (live.running) {
                Button(onClick = onStop) { Text("Stop listening") }
                OutlinedButton(onClick = { runCatching { ListeningService.control(context, if (live.paused) ListeningService.RESUME else ListeningService.PAUSE).send() } }) { Text(if (live.paused) "Resume" else "Pause") }
            }
            else if (modelReady) Button(onClick = onStart) { Text("Start listening") }
            if (!live.running) {
                if (modelReady) OutlinedButton(onClick = onImport) { Text("Replace speech model") }
                else Button(onClick = onImport) { Text("Import speech model") }
            }
        }
        if (modelStatus.isNotBlank()) Note(modelStatus)
    }
}

@Composable
fun LimitWarning() {
    val context = LocalContext.current
    val month by Usage.month.collectAsState()
    val limits = Usage.limits(context); val prices = Usage.prices(context)
    val refusal = month.refusal(limits, Usage.paid, prices)
    if (refusal != null) Section("Monthly limit reached") { Feedback(refusal, problem = true) }
    else if (month.nearLimit(limits, Usage.paid, prices)) Section("Close to your monthly limit") { Note("You've used more than 80% of this month's limit. See Settings.") }
}

@Composable
fun LastReplyCard() {
    val live by VoiceDiagnostics.snapshot.collectAsState()
    if (live.reply.isNotBlank()) Section("Last reply") { SelectionContainer { Text(live.reply) }
        if (live.route.isNotBlank()) Note(live.route)
    }
}
