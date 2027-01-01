package com.kabifff.astravoice.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.kabifff.astravoice.ModelDownload
import com.kabifff.astravoice.ModelInstall
import com.kabifff.astravoice.VoiceDiagnostics
import com.kabifff.astravoice.VoiceSettings
import com.kabifff.astravoice.features.Language

private fun megabytes(bytes: Long) = "${(bytes + 500_000) / 1_000_000} MB"

/** Chooses the spoken language and manages its offline speech model. */
@Composable
fun LanguageCard(onChange: () -> Unit, onImport: () -> Unit) = Section("Language and speech model") {
    val context = LocalContext.current
    val download by ModelDownload.state.collectAsState()
    val live by VoiceDiagnostics.snapshot.collectAsState()
    var chosen by remember { mutableStateOf(VoiceSettings.language(context)) }
    var revision by remember { mutableIntStateOf(0) }
    LaunchedEffect(download.busy) { revision++; onChange() }
    val sizes = remember(revision) { Language.entries.associateWith { ModelInstall.size(context.filesDir, it) } }
    Language.entries.forEach { language ->
        val size = sizes.getValue(language)
        ChoiceRow(language.label, language == chosen, if (size > 0) "Installed, ${megabytes(size)}" else "Not installed, ${megabytes(language.model.bytes)} download") {
            chosen = language; VoiceSettings.setLanguage(context, language); onChange()
        }
    }
    val installed = sizes.getValue(chosen) > 0
    if (download.busy) {
        Note(if (download.percent < 100) "Downloading the ${download.language?.label} model: ${download.percent}%" else "Checking and installing")
        LinearProgressIndicator(progress = { download.percent / 100f }, modifier = Modifier.fillMaxWidth())
        TextButton(onClick = ModelDownload::cancel) { Text("Cancel download") }
    } else FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!installed) Button(onClick = { ModelDownload.start(context, chosen) }) { Text("Download ${chosen.label} model") }
        OutlinedButton(onClick = onImport) { Text("Import a model ZIP") }
        if (installed && !live.running) TextButton(onClick = { runCatching { ModelInstall.delete(context.filesDir, chosen) }; revision++; onChange() }) { Text("Delete ${chosen.label} model") }
    }
    Feedback(download.message, download.problem)
    Note("Models come from alphacephei.com, the makers of Vosk. Each language has its own wake phrases under Assistants." +
        if (live.running) " A new language applies the next time you start listening." else "")
}
