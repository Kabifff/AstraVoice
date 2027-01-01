package com.kabifff.astravoice.ui

import android.content.ClipboardManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.kabifff.astravoice.Roundtable
import com.kabifff.astravoice.TypedQuestion

@Composable
fun AskCard(draft: String, onDraft: (String) -> Unit) = Section("Ask by typing") {
    val context = LocalContext.current
    val state by TypedQuestion.state.collectAsState()
    val ready = remember { Roundtable.ready(context) }
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    if (ready.isEmpty()) { Note("Set up an assistant under Assistants first."); return@Section }
    OutlinedTextField(draft, { onDraft(it.take(4000)) }, label = { Text("Your question") }, maxLines = 8, modifier = Modifier.fillMaxWidth())
    if (ready.size > 1) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(chosen == null, { chosen = null }, { Text("Choose for me") })
        ready.forEach { FilterChip(chosen == it, { chosen = it }, { Text(it) }) }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (state.waitingFor == null) Button(enabled = draft.isNotBlank(), onClick = { TypedQuestion.ask(context, chosen?.takeIf { it in ready }, draft.trim()); onDraft("") }) { Text("Ask") }
        else Button(onClick = TypedQuestion::cancel) { Text("Cancel") }
        // Read only when tapped; Android then shows its own notice that the clipboard was used.
        OutlinedButton(onClick = {
            val clip = context.getSystemService(ClipboardManager::class.java).primaryClip
            val text = if (clip != null && clip.itemCount > 0) clip.getItemAt(0).coerceToText(context).toString() else ""
            if (text.isNotBlank()) onDraft((if (draft.isBlank()) text else "$draft\n$text").take(4000))
        }) { Text("Paste") }
    }
    if (state.waitingFor != null) { Note("Asking ${state.waitingFor}"); LinearProgressIndicator(Modifier.fillMaxWidth()) }
    if (state.question.isNotBlank()) Note("You asked: ${state.question.take(300)}")
    if (state.answer.isNotBlank()) SelectionContainer { Text(state.answer) }
    if (state.route.isNotBlank()) Note(state.route)
    Feedback(state.problem, problem = true)
}
