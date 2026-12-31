package com.kabifff.astravoice

import android.os.SystemClock
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.util.Locale

/** Manual roast timer. No microphone or network access. */
@Composable fun RoastTimerCard() {
 var started by remember { mutableLongStateOf(0L) }
 var accumulated by remember { mutableLongStateOf(0L) }
 var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
 var firstCrack by remember { mutableLongStateOf(-1L) }
 var drop by remember { mutableLongStateOf(-1L) }
 val running = started != 0L
 LaunchedEffect(running) {
  while (running) { now = SystemClock.elapsedRealtime(); delay(200) }
 }
 val elapsed = (accumulated + if (running) (now - started).coerceAtLeast(0L) else 0L).coerceAtLeast(0L)
 fun format(ms: Long): String = String.format(Locale.US, "%02d:%02d", ms / 60000, (ms / 1000) % 60)
 ElevatedCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) {
  Text("Coffee roast timer", style = MaterialTheme.typography.titleLarge)
  Text(format(elapsed), style = MaterialTheme.typography.headlineMedium)
  Row {
   Button(onClick = {
    val time = SystemClock.elapsedRealtime()
    if (running) { accumulated += (time - started).coerceAtLeast(0L); started = 0L }
    else { started = time; now = time }
   }) { Text(if (running) "Pause" else if (accumulated > 0) "Resume" else "Start") }
   Spacer(Modifier.width(8.dp))
   OutlinedButton(onClick = { started = 0L; accumulated = 0L; firstCrack = -1L; drop = -1L }) { Text("Reset") }
  }
  Row {
   TextButton(enabled = running && firstCrack < 0, onClick = { firstCrack = elapsed }) { Text("Mark first crack") }
   TextButton(enabled = running && drop < 0, onClick = { drop = elapsed }) { Text("Mark drop") }
  }
  if (firstCrack >= 0) Text("First crack: ${format(firstCrack)}")
  if (drop >= 0) Text("Drop: ${format(drop)}")
  if (drop >= 0 && firstCrack >= 0 && drop >= firstCrack && drop > 0) Text("Development: ${format(drop - firstCrack)} (${String.format(Locale.US, "%.1f", (drop - firstCrack) * 100.0 / drop)}%)")
  Text("Manual session timer; closing the app does not save the session.", style = MaterialTheme.typography.bodySmall)
 } }
}
