package com.kabifff.astravoice

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kabifff.astravoice.features.PhoneticAlphabet

@Composable fun PhoneticPracticeCard() {
 var input by remember { mutableStateOf("KF0WNW") }
 var index by remember { mutableIntStateOf(0) }
 var reveal by remember { mutableStateOf(false) }
 val (letter, answer) = PhoneticAlphabet.quiz(index)
 ElevatedCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) {
  Text("Radio phonetic practice", style = MaterialTheme.typography.titleLarge)
  OutlinedTextField(input, { input = it.take(80) }, label = { Text("Call sign or text") }, singleLine = true, modifier = Modifier.fillMaxWidth())
  Text(PhoneticAlphabet.spell(input))
  Spacer(Modifier.height(8.dp))
  Text("Practice letter: $letter")
  if(reveal) Text("Answer: $answer")
  Row {
   TextButton(onClick = { reveal = !reveal }) { Text(if(reveal) "Hide answer" else "Reveal answer") }
   TextButton(onClick = { index++; reveal = false }) { Text("Next letter") }
  }
  Text("Offline study aid. Confirm operating procedures and local regulations separately.", style = MaterialTheme.typography.bodySmall)
 } }
}
