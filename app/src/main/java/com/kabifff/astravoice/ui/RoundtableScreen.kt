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
import com.kabifff.astravoice.Usage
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
            if (!round.finished) OutlinedButton(onClick = Roundtable::cancel) { Text("Cancel") }
            else if (round.seats.isNotEmpty()) OutlinedButton(onClick = Roundtable::clear) { Text("Clear answers") }
        }
        val billed = members.count { it in Usage.paid }
        if (billed > 0) Note("This sends $billed billed ${if (billed == 1) "question" else "questions"}.")
    }
    if (round.question.isNotBlank()) Section("You asked") { Text(round.question) }
    round.seats.forEach { seat ->
        Section(seat.assistant) {
            if (seat.waiting) LinearProgressIndicator(Modifier.fillMaxWidth())
            seat.answer?.let { SelectionContainer { Text(it) } }
            seat.problem?.let { Feedback(it, problem = true) }
        }
    }
    if (round.seats.none { it.waiting } && round.answers.size > 1) Section("Comparison") {
        val comparison = round.comparison
        when {
            comparison == null -> {
                Note("One assistant can read all the answers and point out differences and contradictions. The others' answers are sent to it.")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    round.answers.map { it.first }.forEach { judge ->
                        val app = context.applicationContext
                        OutlinedButton(onClick = { Roundtable.compare(judge, { prompt, system -> Answers.once(app, judge, prompt, system).text }) }) { Text("Ask $judge") }
                    }
                }
            }
            comparison.waiting -> LinearProgressIndicator(Modifier.fillMaxWidth())
            else -> { comparison.answer?.let { SelectionContainer { Text(it) } }; comparison.problem?.let { Feedback(it, problem = true) } }
        }
        if (comparison?.answer != null) Note("Compared by ${comparison.assistant}. Assistants can agree and still be wrong.")
    }
}
