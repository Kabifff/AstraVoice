package com.kabifff.astravoice

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kabifff.astravoice.features.ConversationSessions

/** Local, in-memory conversation controls. Not connected to live AI requests yet. */
@Composable fun ConversationControlsCard(sessions: ConversationSessions) {
 val providers = listOf("CoffeeTalk", "Claude", "ChatGPT", "Gemini")
 var selected by remember { mutableStateOf(providers.first()) }
 var revision by remember { mutableIntStateOf(0) }
 var status by remember { mutableStateOf("") }
 val history = remember(selected, revision) { sessions.history(selected) }
 ElevatedCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) {
  Text("Conversation controls", style = MaterialTheme.typography.titleLarge)
  Text("Experimental in-memory sessions. Live AI replies are not yet added to this history. No transcripts are saved to disk.", style = MaterialTheme.typography.bodySmall)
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
   TextButton(onClick = { sessions.clear(selected); revision++; status = "$selected session cleared" }) { Text("Clear selected") }
   TextButton(onClick = { sessions.clear(); revision++; status = "All sessions cleared" }) { Text("Clear all") }
  }
  if (status.isNotBlank()) Text(status, color = MaterialTheme.colorScheme.secondary)
 } }
}
