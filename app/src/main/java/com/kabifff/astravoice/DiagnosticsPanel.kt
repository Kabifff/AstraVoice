package com.kabifff.astravoice

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

@Composable fun DiagnosticsPanel() {
 val context = androidx.compose.ui.platform.LocalContext.current
 var tick by remember { mutableIntStateOf(0) }
 LaunchedEffect(Unit) { while (true) { delay(750); tick++ } }
 val prefs = remember(tick) { context.getSharedPreferences("voice_diagnostics", Context.MODE_PRIVATE) }
 val age = System.currentTimeMillis() - prefs.getLong("updated", 0L)
 val live = age in 0..5000
 ElevatedCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) {
  Text("✦ Microphone diagnostics", style = MaterialTheme.typography.titleLarge)
  Text("Service: " + if (live) prefs.getString("state", "Unknown") else "Inactive or no recent data")
  Text("Input: ${prefs.getString("source", "Not detected")}")
  val level = if (live) prefs.getInt("level", 0) else 0
  Text("Microphone level: $level%")
  LinearProgressIndicator(progress = { level / 100f }, modifier = Modifier.fillMaxWidth())
  Text("Recognized: ${prefs.getString("words", "None yet")}")
  Text("Wake phrase: ${prefs.getString("wake", "None yet")}")
  val error = prefs.getString("error", "") ?: ""
  if (error.isNotBlank()) Text("Last error: $error", color = MaterialTheme.colorScheme.error)
  Text("Recognition appears after completed speech segments; Bluetooth input may differ from playback output.", style = MaterialTheme.typography.bodySmall)
 } }
}
