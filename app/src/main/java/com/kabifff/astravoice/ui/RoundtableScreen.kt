package com.kabifff.astravoice.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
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
import com.kabifff.astravoice.Answers
import com.kabifff.astravoice.Roundtable
import com.kabifff.astravoice.VoiceSettings

@Composable
fun RoundtableScreen() {
    val context = LocalContext.current
    val round by Roundtable.round.collectAsState()
    val ready = remember { Roundtable.ready(context) }
    var absent by remember { mutableStateOf(VoiceSettings.absent(context)) }
    var question by rememberSaveable { mutableStateOf("") }
    val members = ready - absent
    Section("AI Roundtable") {
        Note("Ask several assistants the same question and compare their answers. By voice: \"${VoiceSettings.wakes(context)["Pip"]}, ask everyone…\"")
        if (ready.isEmpty()) { Note("No assistant is ready yet. Set up CoffeeTalk, Claude, ChatGPT or Gemini under Assistants."); return@Section }
        ready.forEach { name ->
            ToggleRow(name, name !in absent) { on -> absent = if (on) absent - name else absent + name; VoiceSettings.setAbsent(context, absent) }
        }
        OutlinedTextField(question, { question = it.take(4000) }, label = { Text("Question") }, minLines = 2, modifier = Modifier.fillMaxWidth())
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = question.isNotBlank() && members.isNotEmpty() && round.finished, onClick = {
                val asked = question.trim(); val app = context.applicationContext
                Roundtable.ask(members, asked, { Answers.ask(app, it, asked) })
                question = ""
            }) { Text(if (members.size == 1) "Ask ${members.single()}" else "Ask all ${members.size}") }
            if (round.seats.isNotEmpty()) OutlinedButton(onClick = Roundtable::clear) { Text("Clear answers") }
        }
        if (members.size > 1) Note("Each assistant that uses an API key is billed separately.")
    }
    if (round.question.isNotBlank()) Section("You asked") { Text(round.question) }
    round.seats.forEach { seat ->
        Section(seat.assistant) {
            if (seat.waiting) LinearProgressIndicator(Modifier.fillMaxWidth())
            seat.answer?.let { SelectionContainer { Text(it) } }
            seat.problem?.let { Feedback(it, problem = true) }
        }
    }
}
