package com.kabifff.astravoice

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.kabifff.astravoice.features.Themes

@Composable fun FeatureHub(onThemeSelected: (String) -> Unit) {
 val context = LocalContext.current
 val prefs = remember(context) { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }
 var theme by remember { mutableStateOf(prefs.getString("theme", "Cosmic") ?: "Cosmic") }
 Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
  ElevatedCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) {
   Text("Appearance", style = MaterialTheme.typography.titleLarge)
   Text("Select a palette. Changes apply immediately and persist on restart.")
   Themes.palettes.forEach { item ->
    Row {
     RadioButton(selected = theme == item.id, onClick = {
      theme = item.id
      prefs.edit().putString("theme", item.id).apply()
      onThemeSelected(item.id)
     })
     Text(item.id, Modifier.padding(top = 12.dp))
    }
   }
  } }
  Spacer(Modifier.height(12.dp))
  ElevatedCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) {
   Text("Privacy", style = MaterialTheme.typography.titleLarge)
   Text("AstraVoice does not currently persist AI conversation history. Requests to configured AI services may leave the device. An incognito switch is not offered until it can enforce a real privacy guarantee.", style = MaterialTheme.typography.bodySmall)
  } }
 }
}
