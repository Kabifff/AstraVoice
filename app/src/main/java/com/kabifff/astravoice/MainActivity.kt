package com.kabifff.astravoice
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import java.io.File
import java.util.zip.ZipInputStream

class MainActivity: ComponentActivity() {
 private val modelStatus=mutableStateOf("Import an offline model")
 private val permission=registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { if(it[Manifest.permission.RECORD_AUDIO]==true) start() }
 private val picker=registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
  if(uri!=null) Thread {
   val stage=File(filesDir,"vosk-stage")
   try {
    stage.deleteRecursively(); stage.mkdirs(); var total=0L
    contentResolver.openInputStream(uri)!!.use { stream -> ZipInputStream(stream).use { zip ->
     var entry=zip.nextEntry
     while(entry!=null) {
      val parts=entry.name.replace('\\','/').split('/').filter { it.isNotEmpty() }
      val relative=parts.drop(1).joinToString("/")
      if(parts.size>1 && relative.isNotEmpty()) {
       val dest=File(stage,relative)
       require(dest.canonicalPath.startsWith(stage.canonicalPath+File.separator))
       if(entry.isDirectory) dest.mkdirs() else {
        dest.parentFile?.mkdirs(); dest.outputStream().use { out ->
         val buffer=ByteArray(8192)
         while(true) { val n=zip.read(buffer); if(n<0) break; total+=n; require(total<600_000_000); out.write(buffer,0,n) }
        }
       }
      }
      zip.closeEntry(); entry=zip.nextEntry
     }
    } }
    require(File(stage,"am").isDirectory && File(stage,"conf").isDirectory)
    val dest=File(filesDir,"vosk-model"); dest.deleteRecursively(); check(stage.renameTo(dest))
    runOnUiThread { modelStatus.value="Offline model installed" }
   } catch(e:Exception) { stage.deleteRecursively(); runOnUiThread { modelStatus.value="Model import failed: ${e.message}" } }
  }.start()
 }
 private fun start() {
  if(ContextCompat.checkSelfPermission(this,Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED) {
   val requests=mutableListOf(Manifest.permission.RECORD_AUDIO)
   if(Build.VERSION.SDK_INT>=33) requests.add(Manifest.permission.POST_NOTIFICATIONS)
   permission.launch(requests.toTypedArray()); return
  }
  ContextCompat.startForegroundService(this,Intent(this,ListeningService::class.java))
 }
 override fun onCreate(savedInstanceState:Bundle?) {
  super.onCreate(savedInstanceState)
  if(File(filesDir,"vosk-model/am").isDirectory) modelStatus.value="Offline model installed"
  val prefs=getSharedPreferences("settings",MODE_PRIVATE); val vault=SecureKeys(this)
  val theme=darkColorScheme(primary=Color(0xFFBBA6FF),secondary=Color(0xFF67E8F9),background=Color(0xFF100D24),surface=Color(0xFF211B3C))
  setContent { MaterialTheme(colorScheme=theme) {
   Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
    Text("✦ AstraVoice",style=MaterialTheme.typography.headlineMedium)
    Text("Your little cosmic AI companion")
    Spacer(Modifier.height(12.dp)); Text(modelStatus.value)
    Button(onClick={picker.launch(arrayOf("application/zip","application/octet-stream","*/*"))}) { Text("Import Vosk model ZIP") }
    val names=listOf("Claude","Copilot","Gemini","ChatGPT")
    val defaults=listOf("Computer","Hey Copilot","Hey Gemini","Hey GPT")
    names.forEachIndexed { index,name ->
     var wake by remember { mutableStateOf(prefs.getString(name,defaults[index]) ?: defaults[index]) }
     var model by remember { mutableStateOf(prefs.getString("model_$name","") ?: "") }
     var secret by remember { mutableStateOf("") }
     var saved by remember { mutableStateOf(vault.exists(name)) }
     ElevatedCard(Modifier.fillMaxWidth().padding(vertical=6.dp)) {
      Column(Modifier.padding(12.dp)) {
       Text(name,style=MaterialTheme.typography.titleLarge)
       OutlinedTextField(wake,{wake=it; prefs.edit().putString(name,it).apply()},label={Text("Wake phrase")},singleLine=true,modifier=Modifier.fillMaxWidth())
       if(name!="Copilot") {
        OutlinedTextField(model,{model=it; prefs.edit().putString("model_$name",it.trim()).apply()},label={Text("API model ID")},singleLine=true,modifier=Modifier.fillMaxWidth())
        OutlinedTextField(secret,{secret=it},label={Text("API key")},visualTransformation=PasswordVisualTransformation(),singleLine=true,modifier=Modifier.fillMaxWidth())
        Row {
         Button(onClick={if(secret.isNotBlank()) {vault.put(name,secret.trim()); secret=""; saved=true}}) { Text("Save key") }
         TextButton(onClick={vault.put(name,""); secret=""; saved=false}) { Text("Delete key") }
        }
        Text(if(saved) "Encrypted key stored" else "No key stored")
       } else Text("Copilot API adapter not yet available")
      }
     }
    }
    Button(onClick={start()}) {Text("Start listening")}
    OutlinedButton(onClick={stopService(Intent(this@MainActivity,ListeningService::class.java))}) {Text("Stop listening")}
    Text("Offline recognition; AI questions use provider APIs. Android may stop background microphone access.")
   }
  } }
 }
}
