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
 ElevatedCard(Modifier.fillMaxWidth().padding(vertical = 7.dp)) { Column(Modifier.padding(16.dp)) {
  Text("CoffeeTalk", style = MaterialTheme.typography.titleLarge)
  Text("Connect to CoffeeTalk's on-phone AI server at 127.0.0.1:11500. Direct mode requires a CoffeeTalk API key and installed model.")
  OutlinedTextField(phrase, { phrase = it }, label = { Text("Custom wake phrase") }, singleLine = true, modifier = Modifier.fillMaxWidth())
  Row {
   TextButton(onClick = {
    val cleaned = phrase.trim()
    if(cleaned.isEmpty() || cleaned.length > 80) message = "Use a wake phrase of 1 to 80 characters"
    else { prefs.edit().putString("CoffeeTalk", cleaned).apply(); phrase = cleaned; message = "Wake phrase saved" }
   }) { Text("Save phrase") }
   TextButton(onClick = { phrase = CoffeeTalkBridge.DEFAULT_WAKE; prefs.edit().putString("CoffeeTalk", phrase).apply(); message = "Default restored" }) { Text("Reset") }
  }
  OutlinedTextField(model, { model = it }, label = { Text("Installed CoffeeTalk model ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
  TextButton(onClick = { prefs.edit().putString("model_CoffeeTalk", model.trim()).apply(); message = "Model ID saved" }) { Text("Save model") }
  OutlinedTextField(key, { key = it }, label = { Text("CoffeeTalk API key") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
  Row {
   TextButton(onClick = { if(key.isNotBlank()) { vault.put("CoffeeTalk", key.trim()); key = ""; hasKey = true; message = "Encrypted key saved" } }) { Text("Save key") }
   TextButton(onClick = { vault.put("CoffeeTalk", ""); hasKey = false; key = ""; message = "Key removed" }) { Text("Delete key") }
  }
  Text(if(hasKey) "API key saved" else "No CoffeeTalk API key saved")
  Row { Checkbox(checked = direct, onCheckedChange = { direct = it; prefs.edit().putBoolean("coffeetalk_direct", it).apply() }); Text("Direct voice replies (local AI)", modifier = Modifier.padding(top = 12.dp)) }
  Text("When off, AstraVoice offers the existing Open CoffeeTalk handoff. When on, recognized questions go to the local server and replies are spoken aloud.", style = MaterialTheme.typography.bodySmall)
  if(message.isNotBlank()) Text(message, color = MaterialTheme.colorScheme.secondary)
 } }
}
