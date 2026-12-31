package com.kabifff.astravoice

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

@Composable
fun CoffeeTalkSettingsCard() {
 val context = LocalContext.current
 val prefs = remember(context) { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }
 val vault = remember(context) { SecureKeys(context) }
 var phrase by remember { mutableStateOf(prefs.getString("CoffeeTalk", CoffeeTalkBridge.DEFAULT_WAKE) ?: CoffeeTalkBridge.DEFAULT_WAKE) }
 var model by remember { mutableStateOf(prefs.getString("model_CoffeeTalk", "") ?: "") }
 var key by remember { mutableStateOf("") }
 var hasKey by remember { mutableStateOf(vault.exists("CoffeeTalk")) }
 var direct by remember { mutableStateOf(prefs.getBoolean("coffeetalk_direct", false)) }
 var message by remember { mutableStateOf("") }
 var models by remember { mutableStateOf(emptyList<CoffeeTalkModelDiscovery.Model>()) }
 var loading by remember { mutableStateOf(false) }
 ElevatedCard(Modifier.fillMaxWidth().padding(vertical = 7.dp)) { Column(Modifier.padding(16.dp)) {
  Text("CoffeeTalk", style = MaterialTheme.typography.titleLarge)
  Text("Direct voice replies use CoffeeTalk's on-phone server at 127.0.0.1:11500.")
  OutlinedTextField(phrase, { phrase = it }, label = { Text("Custom wake phrase") }, singleLine = true, modifier = Modifier.fillMaxWidth())
  Row {
   TextButton(onClick = { val cleaned = phrase.trim(); if(cleaned.isEmpty() || cleaned.length > 80) message = "Use 1 to 80 characters" else { prefs.edit().putString("CoffeeTalk", cleaned).apply(); phrase = cleaned; message = "Wake phrase saved" } }) { Text("Save phrase") }
   TextButton(onClick = { phrase = CoffeeTalkBridge.DEFAULT_WAKE; prefs.edit().putString("CoffeeTalk", phrase).apply(); message = "Default restored" }) { Text("Reset") }
  }
  OutlinedTextField(key, { key = it }, label = { Text("CoffeeTalk API key") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
  Row {
   TextButton(onClick = { if(key.isNotBlank()) { vault.put("CoffeeTalk", key.trim()); key = ""; hasKey = true; message = "Encrypted key saved" } }) { Text("Save key") }
   TextButton(onClick = { vault.put("CoffeeTalk", ""); hasKey = false; key = ""; models = emptyList(); message = "Key removed" }) { Text("Delete key") }
  }
  Text(if(hasKey) "API key saved" else "No API key saved")
  OutlinedTextField(model, { model = it }, label = { Text("CoffeeTalk API model ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
  Row {
   TextButton(onClick = { model = model.trim(); prefs.edit().putString("model_CoffeeTalk", model).apply(); message = "Model ID saved" }) { Text("Save model") }
   TextButton(enabled = hasKey && !loading, onClick = {
    loading = true; message = "Looking for installed models..."
    Thread { val result = runCatching { CoffeeTalkModelDiscovery.list(context) }
     (context as? android.app.Activity)?.runOnUiThread {
      loading = false
      result.onSuccess { models = it; message = if(it.isEmpty()) "No installed models returned" else "Select an installed model below" }
       .onFailure { message = "Discovery failed: ${it.message}" }
     }
    }.start()
   }) { Text(if(loading) "Searching..." else "Find models") }
  }
  models.forEach { item ->
   TextButton(onClick = { model = item.id; prefs.edit().putString("model_CoffeeTalk", item.id).apply(); message = "Selected ${item.name}" }) { Text("${item.name} (${item.id})") }
  }
  Row { Checkbox(checked = direct, onCheckedChange = { direct = it; prefs.edit().putBoolean("coffeetalk_direct", it).apply() }); Text("Direct voice replies (local AI)", modifier = Modifier.padding(top = 12.dp)) }
  Text("Turn off for the Open CoffeeTalk handoff. Direct mode sends questions locally and speaks responses.", style = MaterialTheme.typography.bodySmall)
  if(message.isNotBlank()) Text(message, color = MaterialTheme.colorScheme.secondary)
 } }
}
