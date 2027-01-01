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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kabifff.astravoice.Answers
import com.kabifff.astravoice.Debate
import com.kabifff.astravoice.Roundtable
import com.kabifff.astravoice.Usage
import com.kabifff.astravoice.VoiceSettings

@Composable
fun DebateCard() {
    val context = LocalContext.current
    val state by Debate.state.collectAsState()
    val ready = remember { Roundtable.ready(context) }
    var chosen by remember { mutableStateOf(ready.take(2)) }
    var topic by rememberSaveable { mutableStateOf("") }
    var rounds by remember { mutableIntStateOf(VoiceSettings.debateRounds(context)) }
    var tokens by remember { mutableLongStateOf(VoiceSettings.debateTokens(context)) }
    Section("Debate") {
        Note("Assistants argue different sides of a topic, then one sums up. Each reads what the others said. Your earlier conversations aren't shared.")
        if (ready.size < 2) { Note("A debate needs two assistants that are set up."); return@Section }
        if (!state.running) {
            ready.forEach { name -> ToggleRow(name, name in chosen) { on -> chosen = ready.filter { if (it == name) on else it in chosen } } }
            OutlinedTextField(topic, { topic = it.take(500) }, label = { Text("Topic") }, modifier = Modifier.fillMaxWidth())
            Text("Rounds", fontWeight = FontWeight.Bold)
            (1..Debate.MAX_ROUNDS).forEach { ChoiceRow("$it", it == rounds) { rounds = it; VoiceSettings.setDebateRounds(context, it) } }
            Text("Stop after", fontWeight = FontWeight.Bold)
            listOf(10_000L, 20_000L, 50_000L).forEach { ChoiceRow("%,d tokens".format(it), it == tokens) { tokens = it; VoiceSettings.setDebateTokens(context, it) } }
            if (chosen.size >= 2) Note("At most ${Debate.requests(chosen.size, rounds)} requests" + if (chosen.any { it in Usage.paid }) ", billed to your API keys." else ".")
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (state.running) Button(onClick = Debate::cancel) { Text("Stop debate") }
            else {
                Button(enabled = topic.isNotBlank() && chosen.size in 2..4, onClick = {
                    val app = context.applicationContext
                    val plan = Debate.Plan(topic.trim(), chosen, rounds, tokens)
                    Thread({ runCatching { Debate.run(plan, { who, prompt, system -> Answers.once(app, who, prompt, system) }) } }, "astravoice-debate").start()
                }) { Text("Start debate") }
                if (state.statements.isNotEmpty()) OutlinedButton(onClick = Debate::clear) { Text("Clear debate") }
            }
        }
    }
    if (state.topic.isNotBlank()) Section("Debate: ${state.topic}") {
        state.statements.forEach {
            Text(if (it.speaker == Debate.SUMMARY) "Summary ${it.side}" else "${it.speaker}, ${it.side}", fontWeight = FontWeight.Bold)
            SelectionContainer { Text(it.text) }
        }
        if (state.running) { Note("${state.next} is next"); LinearProgressIndicator(Modifier.fillMaxWidth()) }
        if (state.note.isNotBlank()) Note(state.note)
        if (state.statements.isNotEmpty()) Note("About %,d tokens so far. A debate shows arguments; it doesn't settle what's true.".format(state.tokens))
    }
}
