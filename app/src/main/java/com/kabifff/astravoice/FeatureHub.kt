package com.kabifff.astravoice

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.kabifff.astravoice.features.RadioTools
import com.kabifff.astravoice.features.Themes
import java.util.Locale

@Composable fun FeatureHub(onThemeSelected: (String) -> Unit) {
 val context = LocalContext.current
 val prefs = remember(context) { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }
 var theme by remember { mutableStateOf(prefs.getString("theme", "Cosmic") ?: "Cosmic") }
 var freq by remember { mutableStateOf("146.52") }
 var lat by remember { mutableStateOf("") }
 var lon by remember { mutableStateOf("") }
 var radioResult by remember { mutableStateOf("") }
 var roast by remember { mutableStateOf("") }
 var notes by remember { mutableStateOf(prefs.getString("roast_notes", "") ?: "") }
 var feedback by remember { mutableStateOf("") }
 Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
  ElevatedCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) {
   Text("Appearance", style = MaterialTheme.typography.titleLarge)
   Text("Select a palette. Changes apply immediately and persist on restart.")
   Themes.palettes.forEach { item -> Row { RadioButton(selected = theme == item.id, onClick = { theme = item.id; prefs.edit().putString("theme", item.id).apply(); onThemeSelected(item.id) }); Text(item.id, Modifier.padding(top = 12.dp)) } }
  } }
  Spacer(Modifier.height(12.dp))
  ElevatedCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) {
   Text("Privacy", style = MaterialTheme.typography.titleLarge)
   Text("AstraVoice does not currently persist AI conversation history. Requests to configured AI services may leave the device. An incognito switch is not offered until it can enforce a real privacy guarantee.", style = MaterialTheme.typography.bodySmall)
   TextButton(onClick = { prefs.edit().remove("roast_notes").apply(); notes = ""; roast = ""; feedback = "Local roast notes deleted" }) { Text("Delete local roast notes") }
  } }
  Spacer(Modifier.height(12.dp))
  ElevatedCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) {
   Text("Amateur radio calculators", style = MaterialTheme.typography.titleLarge)
   OutlinedTextField(freq, { freq = it }, label = { Text("Frequency (MHz)") }, singleLine = true)
   Button(onClick = { val f = freq.toDoubleOrNull(); radioResult = if (f == null || f <= 0 || !f.isFinite()) "Enter a positive frequency" else String.format(Locale.US, "Wavelength: %.3f m", RadioTools.wavelengthMeters(f)) }) { Text("Calculate wavelength") }
   OutlinedTextField(lat, { lat = it }, label = { Text("Latitude") }, singleLine = true)
   OutlinedTextField(lon, { lon = it }, label = { Text("Longitude") }, singleLine = true)
   TextButton(onClick = { val a = lat.toDoubleOrNull(); val b = lon.toDoubleOrNull(); radioResult = if (a == null || b == null || !a.isFinite() || !b.isFinite() || a !in -90.0..90.0 || b !in -180.0..180.0) "Enter valid coordinates" else "Maidenhead: ${RadioTools.maidenhead(a, b)}" }) { Text("Calculate grid") }
   if (radioResult.isNotBlank()) Text(radioResult)
   Text("Reference calculations only; verify current local band plans.", style = MaterialTheme.typography.bodySmall)
  } }
  Spacer(Modifier.height(12.dp))
  PhoneticPracticeCard()
  Spacer(Modifier.height(12.dp))
  RoastTimerCard()
  Spacer(Modifier.height(12.dp))
  ElevatedCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) {
   Text("Coffee roast notes", style = MaterialTheme.typography.titleLarge)
   OutlinedTextField(roast, { roast = it }, label = { Text("Roast or batch name") }, modifier = Modifier.fillMaxWidth())
   OutlinedTextField(notes, { notes = it }, label = { Text("Tasting, timing and roast notes") }, minLines = 3, modifier = Modifier.fillMaxWidth())
   Button(onClick = { prefs.edit().putString("roast_notes", roast.take(100) + "\n" + notes.take(3000)).apply(); feedback = "Notes saved locally" }) { Text("Save roast notes") }
   if (feedback.isNotBlank()) Text(feedback)
  } }
 }
}
