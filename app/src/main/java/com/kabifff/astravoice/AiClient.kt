package com.kabifff.astravoice
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object AiClient {
 fun ask(provider: String, model: String, key: String, question: String): String {
  require(model.matches(Regex("[A-Za-z0-9._-]{2,100}"))) { "Invalid model ID" }
  val url: String
  val body: JSONObject
  when (provider) {
   "Claude" -> { url = "https://api.anthropic.com/v1/messages"; body = JSONObject().put("model", model).put("max_tokens", 512).put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", question))) }
   "ChatGPT" -> { url = "https://api.openai.com/v1/responses"; body = JSONObject().put("model", model).put("input", question).put("store", false) }
   "Gemini" -> { url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent"; body = JSONObject().put("contents", JSONArray().put(JSONObject().put("parts", JSONArray().put(JSONObject().put("text", question))))) }
   else -> error("No supported consumer Copilot API adapter")
  }
  val conn = URL(url).openConnection() as HttpURLConnection
  try {
   conn.requestMethod = "POST"; conn.connectTimeout = 15000; conn.readTimeout = 45000; conn.doOutput = true
   conn.setRequestProperty("Content-Type", "application/json")
   when (provider) {
    "Claude" -> { conn.setRequestProperty("x-api-key", key); conn.setRequestProperty("anthropic-version", "2023-06-01") }
    "ChatGPT" -> conn.setRequestProperty("Authorization", "Bearer $key")
    "Gemini" -> conn.setRequestProperty("x-goog-api-key", key)
   }
   conn.outputStream.use { it.write(body.toString().toByteArray()) }
   val status = conn.responseCode
   if (status !in 200..299) error("$provider returned HTTP $status")
   val obj = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
   return when (provider) {
    "Claude" -> obj.getJSONArray("content").let { a -> (0 until a.length()).joinToString(" ") { a.getJSONObject(it).optString("text") } }
    "ChatGPT" -> buildString {
     val output = obj.getJSONArray("output")
     for (i in 0 until output.length()) {
      val blocks = output.getJSONObject(i).optJSONArray("content") ?: continue
      for (j in 0 until blocks.length()) { val b = blocks.getJSONObject(j); if (b.optString("type") == "output_text") append(b.optString("text")) }
     }
    }
    else -> obj.getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text")
   }.ifBlank { "No spoken text returned." }
  } finally { conn.disconnect() }
 }
}
