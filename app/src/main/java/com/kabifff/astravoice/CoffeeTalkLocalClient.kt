package com.kabifff.astravoice

import android.content.Context
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Authenticated, fixed-loopback CoffeeTalk chat; never follows redirects. */
object CoffeeTalkLocalClient {
 private val endpoint = URL("http", "127.0.0.1", 11500, "/api/chat")
 fun ask(context: Context, question: String): String {
  val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
  val model = prefs.getString("model_CoffeeTalk", "")?.trim().orEmpty()
  val key = SecureKeys(context).get("CoffeeTalk")
  require(!key.isNullOrBlank()) { "Save your CoffeeTalk API key in AstraVoice" }
  val payload = CoffeeTalkProtocol.request(model, question)
  val connection = endpoint.openConnection() as HttpURLConnection
  connection.requestMethod = "POST"
  connection.instanceFollowRedirects = false
  connection.connectTimeout = 3000
  connection.readTimeout = 120000
  connection.doOutput = true
  connection.setRequestProperty("Content-Type", "application/json")
  connection.setRequestProperty("Authorization", "Bearer $key")
  try {
   connection.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
   val code = connection.responseCode
   if (code != 200) {
    val raw = connection.errorStream?.bufferedReader()?.use { it.readText().take(2000) }.orEmpty()
    val detail = runCatching { val json = JSONObject(raw); val err = json.opt("error"); if (err is JSONObject) err.optString("message") else err?.toString().orEmpty() }.getOrDefault("")
    val safeDetail = detail.replace(Regex("[\\r\\n\\t]"), " ").take(120)
    val hint = when(code) {
     404 -> "Check the model ID using Find models in CoffeeTalk settings"
     401, 403 -> "Check the CoffeeTalk API key"
     else -> "Check that CoffeeTalk's on-phone server is ready"
    }
    throw IllegalStateException("CoffeeTalk HTTP $code: $hint${if(safeDetail.isNotBlank()) "; $safeDetail" else ""}")
   }
   val result = connection.inputStream.bufferedReader().use { reader ->
    val chars = CharArray(8192); val out = StringBuilder()
    while(true) { val n = reader.read(chars); if(n < 0) break; require(out.length+n <= 200000) { "CoffeeTalk response too large" }; out.append(chars,0,n) }
    out.toString()
   }
   return CoffeeTalkProtocol.response(result)
  } finally { connection.disconnect() }
 }
}
