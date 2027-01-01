package com.kabifff.astravoice
import android.app.*
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.*
import android.os.IBinder
import android.speech.tts.TextToSpeech
import org.vosk.Model
import org.vosk.Recognizer
import org.json.JSONObject
import java.io.File
import kotlin.math.sqrt

class ListeningService: Service() {
 @Volatile private var running = false
 @Volatile private var busy = false
 private var record: AudioRecord? = null
 private var tts: TextToSpeech? = null
 private var selected: String? = null
 private var expires = 0L
 private var coffeeHandoff: String? = null
 override fun onBind(intent: Intent?): IBinder? = null
 override fun onCreate() { super.onCreate(); getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel("listen", "AstraVoice", NotificationManager.IMPORTANCE_LOW)); tts = TextToSpeech(this) {} }
 private fun status(text:String) {
  VoiceDiagnostics.write(this, state=text)
  val stop = PendingIntent.getService(this, 1, Intent(this, ListeningService::class.java).setAction("STOP"), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
  val builder = Notification.Builder(this,"listen").setSmallIcon(android.R.drawable.ic_btn_speak_now).setContentTitle("AstraVoice").setContentText(text).setOngoing(true).addAction(Notification.Action.Builder(null,"Stop",stop).build())
  coffeeHandoff?.let { builder.addAction(CoffeeTalkBridge.action(this, it)) }
  startForeground(101,builder.build(),ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
 }
 override fun onStartCommand(intent:Intent?, flags:Int, startId:Int):Int {
  if(intent?.action == "STOP") { stopSelf(); return START_NOT_STICKY }
  if(!running) { running=true; coffeeHandoff=null; VoiceDiagnostics.write(this, error="", words="", wake=""); status("Loading offline model"); Thread { listen() }.start() }
  return START_NOT_STICKY
 }
 private fun norm(s:String)=s.lowercase().replace(Regex("[^\\p{L}\\p{N} ]")," ").replace(Regex("\\s+")," ").trim()
 private fun coffeeDirect() = getSharedPreferences("settings",MODE_PRIVATE).getBoolean("coffeetalk_direct",false)
 private fun coffeeQuestion(text:String) {
  if (!coffeeDirect()) { coffeeHandoff=text; status("CoffeeTalk ready. Tap Open CoffeeTalk in notification"); return }
  busy=true; coffeeHandoff=null; status("Asking CoffeeTalk locally")
  Thread {
   val answer = try {
    val result = CoffeeTalkLocalClient.ask(this, LiveConversationMemory.prompt("CoffeeTalk",text))
    LiveConversationMemory.record("CoffeeTalk",text,result)
    result
   } catch(e:Exception) { SoundFeedback.play("CoffeeTalk",false); VoiceDiagnostics.write(this,error=e.message ?: "CoffeeTalk request failed"); "CoffeeTalk error: ${e.message?.take(120)}" }
   speak(answer)
  }.start()
 }
 private fun phrase(raw:String) {
  if(busy) return
  val text=norm(raw); if(text.isEmpty()) return
  VoiceDiagnostics.write(this, words=raw)
  if(selected == CoffeeTalkBridge.NAME && System.currentTimeMillis() < expires) { selected=null; coffeeQuestion(text); return }
  if(selected != null && System.currentTimeMillis() < expires) { val name=selected!!; selected=null; ask(name,text); return }
  selected=null
  val coffee = CoffeeTalkBridge.match(this, raw)
  if(coffee != null) {
   selected=CoffeeTalkBridge.NAME; expires=System.currentTimeMillis()+12000
   VoiceDiagnostics.write(this,wake="CoffeeTalk activated")
   SoundFeedback.play("CoffeeTalk",true)
   if(coffee.isNotBlank()) { selected=null; coffeeQuestion(coffee) }
   else { coffeeHandoff=if(coffeeDirect()) null else ""; status(if(coffeeDirect()) "CoffeeTalk activated. Ask a question" else "CoffeeTalk activated. Tap Open CoffeeTalk") }
   return
  }
  val names=listOf("Claude","Copilot","Gemini","ChatGPT")
  val defaults=listOf("Computer","Hey Copilot","Hey Gemini","Hey GPT")
  val prefs=getSharedPreferences("settings",MODE_PRIVATE)
  for(i in names.indices) {
   val wake=norm(prefs.getString(names[i],defaults[i]) ?: "")
   if(wake.isNotEmpty() && (text==wake || text.startsWith("$wake "))) {
    coffeeHandoff=null; selected=names[i]; expires=System.currentTimeMillis()+12000
    VoiceDiagnostics.write(this, wake="${names[i]}: $wake")
    SoundFeedback.play(names[i], true)
    status("${names[i]} activated")
    val remainder=text.removePrefix(wake).trim()
    if(remainder.isNotEmpty()) { selected=null; ask(names[i],remainder) }
    return
   }
  }
 }
 private fun speak(text:String) {
  busy=true; status("Speaking response")
  val engine=tts
  if(engine==null) { busy=false; status("Listening"); return }
  engine.setOnUtteranceProgressListener(object:android.speech.tts.UtteranceProgressListener() {
   override fun onStart(id:String?) {}
   override fun onDone(id:String?) { busy=false; status("Listening") }
   override fun onError(id:String?) { busy=false; status("Listening") }
  })
  if(engine.speak(text.take(3500),TextToSpeech.QUEUE_FLUSH,null,"response")==TextToSpeech.ERROR) { busy=false; status("Listening") }
 }
 private fun ask(name:String,question:String) {
  if(name=="Copilot") { SoundFeedback.play(name,false); speak("Copilot API is not implemented."); return }
  val key=SecureKeys(this).get(name)
  val model=getSharedPreferences("settings",MODE_PRIVATE).getString("model_$name","") ?: ""
  if(key.isNullOrBlank() || model.isBlank()) { SoundFeedback.play(name,false); speak("Configure $name credentials and model."); return }
  busy=true; status("Contacting $name")
  Thread {
   val answer=try {
    val result = AiClient.ask(name,model,key,LiveConversationMemory.prompt(name,question))
    LiveConversationMemory.record(name,question,result)
    result
   } catch(e:Exception) { SoundFeedback.play(name,false); VoiceDiagnostics.write(this,error=e.message ?: "AI request failed"); "Request failed: ${e.message?.take(80)}" }
   speak(answer)
  }.start()
 }
 private fun listen() {
  val dir = runCatching { ModelInstall.recover(filesDir) }.getOrElse { status("Unable to recover offline model"); running=false; stopSelf(); return }
  if(!File(dir,"am").isDirectory || !File(dir,"conf").isDirectory) { status("Import Vosk model first"); running=false; stopSelf(); return }
  try {
   Model(dir.absolutePath).use { model -> Recognizer(model,16000f).use { rec ->
    val min=AudioRecord.getMinBufferSize(16000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT)
    check(min>0)
    val audio=AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,16000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,maxOf(min*2,8192))
    record=audio; check(audio.state==AudioRecord.STATE_INITIALIZED)
    audio.startRecording(); status("Listening")
    val route=audio.routedDevice
    VoiceDiagnostics.write(this, source=route?.productName?.toString() ?: "Android default microphone")
    val bytes=ByteArray(4096)
    var lastLevel=0L
    while(running) {
     val n=audio.read(bytes,0,bytes.size)
     if(n<=0) continue
     if(System.currentTimeMillis()-lastLevel > 250) {
      var sum=0.0; var j=0
      while(j+1<n) { val sample=((bytes[j+1].toInt() shl 8) or (bytes[j].toInt() and 255)).toShort().toInt(); sum+=sample.toDouble()*sample; j+=2 }
      val rms=if(j>0) sqrt(sum/(j/2))/32768.0 else 0.0
      VoiceDiagnostics.write(this, level=(rms*400).toInt().coerceIn(0,100))
      lastLevel=System.currentTimeMillis()
     }
     if(busy) { rec.reset(); continue }
     if(rec.acceptWaveForm(bytes,n)) phrase(JSONObject(rec.result).optString("text"))
    }
   } }
  } catch(e:Exception) { VoiceDiagnostics.write(this,error=e.message ?: "Recognizer failed"); status("Recognizer error: ${e.message?.take(60)}") }
  finally { record?.let { try { it.stop() } catch(_:Exception) {}; it.release() }; record=null; running=false; stopSelf() }
 }
 override fun onDestroy() { running=false; VoiceDiagnostics.write(this,state="Stopped",level=0); record?.let { try { it.stop() } catch(_:Exception) {} }; tts?.stop(); tts?.shutdown(); super.onDestroy() }
}
