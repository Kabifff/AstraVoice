package com.kabifff.astravoice

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kabifff.astravoice.features.ConversationSessions

/** Controls the same ephemeral memory used by ListeningService. */
@Composable fun ConversationControlsCard(@Suppress("UNUSED_PARAMETER") sessions: ConversationSessions) {
 val live = LiveConversationMemory.sessions
 val providers = listOf("CoffeeTalk", "Claude", "ChatGPT", "Gemini")
 var selected by remember { mutableStateOf(providers.first()) }
 var revision by remember { mutableIntStateOf(0) }
 var status by remember { mutableStateOf("") }
 val history = remember(selected, revision) { live.history(selected) }
 ElevatedCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) {
  Text("Conversation controls", style = MaterialTheme.typography.titleLarge)
  Text("Live AI replies are kept only in memory while this app process runs. No transcripts are saved to disk.", style = MaterialTheme.typography.bodySmall)
  Text("Assistant: $selected")
  providers.forEach { name ->
   Row {
    RadioButton(selected = selected == name, onClick = { selected = name; status = "" })
    Text(name, Modifier.padding(top = 12.dp))
   }
  }
  Text("Turns in session: ${history.size}")
  TextButton(onClick = { revision++; status = "Refreshed" }) { Text("Refresh session") }
  Row {
   TextButton(onClick = { live.clear(selected); revision++; status = "$selected session cleared" }) { Text("Clear selected") }
   TextButton(onClick = { live.clear(); revision++; status = "All sessions cleared" }) { Text("Clear all") }
  }
  if (status.isNotBlank()) Text(status, color = MaterialTheme.colorScheme.secondary)
 } }
}
