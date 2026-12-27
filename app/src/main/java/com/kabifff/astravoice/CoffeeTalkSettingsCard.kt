package com.kabifff.astravoice

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
fun CoffeeTalkSettingsCard() {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }
    var phrase by remember { mutableStateOf(prefs.getString(CoffeeTalkBridge.NAME, CoffeeTalkBridge.DEFAULT_WAKE) ?: CoffeeTalkBridge.DEFAULT_WAKE) }
    var message by remember { mutableStateOf("") }
    ElevatedCard(Modifier.fillMaxWidth().padding(vertical = 7.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text("☕ CoffeeTalk", style = MaterialTheme.typography.titleLarge)
            Text("Voice handoff to your installed CoffeeTalk Android app. No API key required.")
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = phrase,
                onValueChange = { phrase = it; message = "" },
                label = { Text("Custom CoffeeTalk wake phrase") },
                supportingText = { Text("Default: Hey CoffeeTalk") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row {
                Button(onClick = {
                    val cleaned = phrase.trim()
                    if (cleaned.isBlank()) message = "Wake phrase cannot be empty"
                    else if (cleaned.length > 80) message = "Use 80 characters or fewer"
                    else {
                        prefs.edit().putString(CoffeeTalkBridge.NAME, cleaned).apply()
                        phrase = cleaned
                        message = "Saved: $cleaned. The listener uses this phrase for new recognition."
                    }
                }) { Text("Save wake phrase") }
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = {
                    phrase = CoffeeTalkBridge.DEFAULT_WAKE
                    prefs.edit().putString(CoffeeTalkBridge.NAME, phrase).apply()
                    message = "Restored default wake phrase"
                }) { Text("Reset") }
            }
            if (message.isNotBlank()) Text(message, color = MaterialTheme.colorScheme.secondary)
            Text("Say the wake phrase, then tap Open CoffeeTalk in the notification to switch apps.", style = MaterialTheme.typography.bodySmall)
        }
    }
}
