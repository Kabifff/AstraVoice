package com.kabifff.astravoice

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.kabifff.astravoice.features.Assistants
import com.kabifff.astravoice.ui.ChoiceRow
import com.kabifff.astravoice.ui.Feedback
import com.kabifff.astravoice.ui.Note
import com.kabifff.astravoice.ui.Section

/** Controls the same in-memory conversations used by ListeningService. */
@Composable
fun ConversationControlsCard() = Section("Current conversations") {
    val live = LiveConversationMemory.sessions
    var selected by remember { mutableStateOf(Assistants.answering.first()) }
    var revision by remember { mutableIntStateOf(0) }
    var status by remember { mutableStateOf("") }
    val history = remember(selected, revision) { live.history(selected) }
    Note("Kept only in memory until AstraVoice closes. Nothing is saved to storage.")
    Assistants.answering.forEach { ChoiceRow(it, it == selected) { selected = it; status = "" } }
    Text("Messages: ${history.size}")
    TextButton(onClick = { live.clear(selected); revision++; status = "New conversation with $selected" }) { Text("Start over with $selected") }
    TextButton(onClick = { live.clear(); revision++; status = "All conversations cleared" }) { Text("Clear all") }
    Feedback(status)
}
