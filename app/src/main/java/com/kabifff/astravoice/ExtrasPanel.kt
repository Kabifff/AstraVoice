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

/** Local-only utility features. Does not transmit messages or alter external services. */
@Composable fun ExtrasPanel() {
 val context = LocalContext.current
 val prefs = remember(context) { context.getSharedPreferences("settings",Context.MODE_PRIVATE) }
 var theme by remember { mutableStateOf(prefs.getString("theme", "Cosmic") ?: "Cosmic") }
 var incognito by remember { mutableStateOf(prefs.getBoolean("incognito",false)) }
 var message by remember { mutableStateOf("") }
 var frequency by remember { mutableStateOf("146.52") }
 var latitude by remember { mutableStateOf("44.95") }
 var longitude by remember { mutableStateOf("-93.10") }
 var roast by remember { mutableStateOf("") }
 var notes by remember { mutableStateOf(prefs.getString("roast_notes","") ?: "") }
 ElevatedCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) {
  Text("Appearance", style=MaterialTheme.typography.titleLarge)
  Text("Theme preference (full palette switching is a later milestone).")
  Themes.palettes.forEach { p ->
   Row { RadioButton(selected=theme==p.id,onClick={ theme=p.id; prefs.edit().putString("theme",p.id).apply() }); Text(p.id,modifier=Modifier.padding(top=12.dp)) }
  }
  Spacer(Modifier.height(8.dp))
  Text("Privacy",style=MaterialTheme.typography.titleLarge)
  Row { Checkbox(checked=incognito,onCheckedChange={ incognito=it; prefs.edit().putBoolean("incognito",it).apply() }); Text("Incognito preference (history not yet enabled)",modifier=Modifier.padding(top=12.dp)) }
  TextButton(onClick={ prefs.edit().remove("roast_notes").apply(); notes=""; message="Local roast notes deleted" }) { Text("Delete local roast notes") }
  Spacer(Modifier.height(8.dp))
  Text("Amateur radio reference",style=MaterialTheme.typography.titleLarge)
  OutlinedTextField(frequency,{frequency=it},label={Text("Frequency (MHz)")},singleLine=true)
  TextButton(onClick={ val f=frequency.toDoubleOrNull(); message=if(f==null || f<=0 || !f.isFinite()) "Enter a valid frequency" else "Wavelength: %.2f m".format(RadioTools.wavelengthMeters(f)) }) { Text("Calculate wavelength") }
  OutlinedTextField(latitude,{latitude=it},label={Text("Latitude")},singleLine=true)
  OutlinedTextField(longitude,{longitude=it},label={Text("Longitude")},singleLine=true)
  TextButton(onClick={ val a=latitude.toDoubleOrNull(); val b=longitude.toDoubleOrNull(); message=if(a==null || b==null || !a.isFinite() || !b.isFinite() || a !in -90.0..90.0 || b !in -180.0..180.0) "Enter valid coordinates" else "Grid: ${RadioTools.maidenhead(a,b)}" }) { Text("Convert to Maidenhead") }
  Spacer(Modifier.height(8.dp))
  Text("Coffee roast journal",style=MaterialTheme.typography.titleLarge)
  OutlinedTextField(roast,{roast=it},label={Text("Roast note")},modifier=Modifier.fillMaxWidth())
  TextButton(onClick={ if(roast.isBlank()) message="Enter a note first" else { notes=(notes+"\n"+roast.trim()).trim().takeLast(6000); prefs.edit().putString("roast_notes",notes).apply(); roast=""; message="Note saved locally" } }) { Text("Save roast note") }
  if(notes.isNotBlank()) Text(notes.takeLast(1200))
  if(message.isNotBlank()) Text(message,color=MaterialTheme.colorScheme.secondary)
 } }
}
