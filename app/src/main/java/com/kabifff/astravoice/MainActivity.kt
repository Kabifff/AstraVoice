package com.kabifff.astravoice

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.kabifff.astravoice.features.Themes
import com.kabifff.astravoice.features.ConversationSessions
import java.io.File
import java.util.zip.ZipInputStream

class MainActivity : ComponentActivity() {
 private val sessions = ConversationSessions()
 private val modelStatus = mutableStateOf("Offline model not installed")
 private val listeningStatus = mutableStateOf("Not listening")
 private val updateStatus = mutableStateOf("Check GitHub Releases for updates")
 private val release = mutableStateOf<UpdateManager.Release?>(null)
 private val permission = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
  if (it[Manifest.permission.RECORD_AUDIO] == true) start() else listeningStatus.value = "Microphone permission required"
 }
 private val picker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
  if (uri != null) Thread {
   val stage = File(filesDir, "vosk-stage-" + java.util.UUID.randomUUID())
   try {
    runOnUiThread { modelStatus.value = "Importing model..." }
    check(stage.mkdir()); var total = 0L
    contentResolver.openInputStream(uri)!!.use { stream -> ZipInputStream(stream).use { zip ->
     var entry = zip.nextEntry
     while (entry != null) {
      val parts = entry.name.replace('\\', '/').split('/').filter { it.isNotEmpty() }
      val relative = parts.drop(1).joinToString("/")
      if (parts.size > 1 && relative.isNotEmpty()) {
       val dest = File(stage, relative)
       require(dest.canonicalPath.startsWith(stage.canonicalPath + File.separator)) { "Invalid ZIP path" }
       if (entry.isDirectory) dest.mkdirs() else {
        dest.parentFile?.mkdirs()
        dest.outputStream().use { out ->
         val buffer = ByteArray(8192)
         while (true) { val n = zip.read(buffer); if (n < 0) break; total += n; require(total < 600_000_000) { "Model too large" }; out.write(buffer, 0, n) }
        }
       }
      }
      zip.closeEntry(); entry = zip.nextEntry
     }
    } }
    require(File(stage, "am").isDirectory && File(stage, "conf").isDirectory) { "Not a compatible Vosk model ZIP" }
    ModelInstall.install(filesDir, stage) { org.vosk.Model(it.absolutePath).use { } }
    runOnUiThread { modelStatus.value = "Offline model ready" }
   } catch (e: Exception) { stage.deleteRecursively(); runOnUiThread { modelStatus.value = "Import failed: ${e.message}" } }
  }.start()
 }
 private fun start() {
  if (!File(filesDir, "vosk-model/am").isDirectory || !File(filesDir, "vosk-model/conf").isDirectory) { listeningStatus.value = "Import a Vosk model first"; return }
  if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
   val requests = mutableListOf(Manifest.permission.RECORD_AUDIO)
   if (Build.VERSION.SDK_INT >= 33) requests.add(Manifest.permission.POST_NOTIFICATIONS)
   permission.launch(requests.toTypedArray()); return
  }
  try { ContextCompat.startForegroundService(this, Intent(this, ListeningService::class.java)); listeningStatus.value = "Starting microphone service" }
  catch (e: Exception) { listeningStatus.value = "Could not start: ${e.message}" }
 }
 private fun checkUpdates() {
  updateStatus.value = "Checking GitHub Releases..."
  Thread { try {
   val found = UpdateManager.latest()
   runOnUiThread { release.value = found; updateStatus.value = if (found == null) "No published APK release found yet" else "Latest release: ${found.label}. Tap Download update to verify its version." }
  } catch (e: Exception) { runOnUiThread { updateStatus.value = "Update check failed: ${e.message}" } } }.start()
 }
 private fun installUpdate(item: UpdateManager.Release) {
  updateStatus.value = "Downloading and verifying APK..."
  Thread { try { val result = UpdateManager.downloadAndInstall(this, item); runOnUiThread { updateStatus.value = result } }
   catch (e: Exception) { runOnUiThread { updateStatus.value = "Update unavailable: ${e.message}" } } }.start()
 }
 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState)
  runCatching { ModelInstall.recover(filesDir) }
   .onSuccess { if (File(it, "am").isDirectory) modelStatus.value = "Offline model ready" }
   .onFailure { modelStatus.value = "Recovery failed: ${it.message}" }
  val prefs = getSharedPreferences("settings", MODE_PRIVATE)
  val vault = SecureKeys(this)
  @Suppress("DEPRECATION") val version = packageManager.getPackageInfo(packageName, 0).versionName ?: "unknown"
  setContent {
   var selectedTheme by remember { mutableStateOf(prefs.getString("theme", "Cosmic") ?: "Cosmic") }
   val palette = Themes.palettes.firstOrNull { it.id == selectedTheme } ?: Themes.palettes.first()
   val bg = Color(palette.background)
   val accent = Color(palette.accent)
   val scheme = darkColorScheme(primary = Color(palette.primary), secondary = accent, background = bg, surface = bg, onBackground = Color.White, onSurface = Color.White)
   MaterialTheme(colorScheme = scheme) {
    Column(Modifier.fillMaxSize().background(bg).verticalScroll(rememberScrollState()).padding(20.dp)) {
     Row(verticalAlignment = Alignment.CenterVertically) {
      Image(painterResource(R.drawable.astravoice_icon), contentDescription = "Pip the AstraVoice astronaut", modifier = Modifier.size(92.dp))
      Spacer(Modifier.width(14.dp))
      Column { Text("AstraVoice ✦", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold); Text("Your cosmic companion", color = accent); Text("Version $version", style = MaterialTheme.typography.labelMedium) }
     }
     Spacer(Modifier.height(18.dp))
     ElevatedCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) {
      Text("✦ Listening station", style = MaterialTheme.typography.titleLarge)
      Text(modelStatus.value); Text(listeningStatus.value, color = accent)
      Spacer(Modifier.height(8.dp))
      Button(onClick = { picker.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) }) { Text("Import offline speech model") }
      Row { Button(onClick = { start() }) { Text("Start listening") }; Spacer(Modifier.width(8.dp)); OutlinedButton(onClick = { stopService(Intent(this@MainActivity, ListeningService::class.java)); listeningStatus.value = "Stopped" }) { Text("Stop") } }
     } }
     Spacer(Modifier.height(12.dp))
     DiagnosticsPanel()
     Spacer(Modifier.height(12.dp))
     ConversationControlsCard(sessions)
     Spacer(Modifier.height(12.dp))
     ElevatedCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) {
      Text("✦ Updates", style = MaterialTheme.typography.titleLarge)
      Text(updateStatus.value)
      Row { Button(onClick = { checkUpdates() }) { Text("Check for updates") }; Spacer(Modifier.width(8.dp)); if (release.value != null) OutlinedButton(onClick = { installUpdate(release.value!!) }) { Text("Download update") } }
      Text("Uses published GitHub Releases only. Android will ask you to approve installation.", style = MaterialTheme.typography.bodySmall)
     } }
     Spacer(Modifier.height(18.dp))
     Text("✦ Tools and preferences", style = MaterialTheme.typography.titleLarge)
     FeatureHub(onThemeSelected = { selectedTheme = it })
     Spacer(Modifier.height(18.dp))
     Text("✦ Assistant wake phrases", style = MaterialTheme.typography.titleLarge)
     CoffeeTalkSettingsCard()
     val names = listOf("Claude", "Copilot", "Gemini", "ChatGPT")
     val defaults = listOf("Computer", "Hey Copilot", "Hey Gemini", "Hey GPT")
     names.forEachIndexed { index, name ->
      var wake by remember { mutableStateOf(prefs.getString(name, defaults[index]) ?: defaults[index]) }
      var model by remember { mutableStateOf(prefs.getString("model_$name", "") ?: "") }
      var secret by remember { mutableStateOf("") }
      var saved by remember { mutableStateOf(vault.exists(name)) }
      var feedback by remember { mutableStateOf("") }
      ElevatedCard(Modifier.fillMaxWidth().padding(vertical = 7.dp)) { Column(Modifier.padding(16.dp)) {
       Text("✦ $name", style = MaterialTheme.typography.titleLarge)
       OutlinedTextField(wake, { wake = it }, label = { Text("Custom wake phrase") }, singleLine = true, modifier = Modifier.fillMaxWidth())
       TextButton(onClick = { if (wake.isBlank()) feedback = "Phrase cannot be empty" else { prefs.edit().putString(name, wake.trim()).apply(); feedback = "Saved: ${wake.trim()}" } }) { Text("Save wake phrase") }
       if (feedback.isNotEmpty()) Text(feedback, color = accent)
       if (name != "Copilot") {
        OutlinedTextField(model, { model = it; prefs.edit().putString("model_$name", it.trim()).apply() }, label = { Text("API model ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(secret, { secret = it }, label = { Text("API key") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
        Row { Button(onClick = { if (secret.isNotBlank()) { vault.put(name, secret.trim()); secret = ""; saved = true } }) { Text("Save key") }; TextButton(onClick = { vault.put(name, ""); secret = ""; saved = false }) { Text("Delete key") } }
        Text(if (saved) "Encrypted key saved" else "No key saved")
       } else Text("Copilot voice API connection is not yet implemented.")
      } }
     }
     Text("Experimental alpha. Microphone diagnostics and release updates require device testing.")
    }
   }
  }
  checkUpdates()
 }
}
