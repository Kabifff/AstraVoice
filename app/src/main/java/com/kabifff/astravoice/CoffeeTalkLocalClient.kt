package com.kabifff.astravoice

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Only connects to CoffeeTalk's fixed on-device loopback API. No remote hosts or redirects. */
object CoffeeTalkLocalClient {
    private const val ENDPOINT = "http://<scrubbed-url-domain>/api/chat"
    // CoffeeTalk's Ollama-compatible endpoint is /api/chat; a user-generated bearer key is required.
    fun ask(context: Context, question: String): String {
        require(question.isNotBlank() && question.length <= 4000) { "Invalid question" }
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        val model = prefs.getString("model_CoffeeTalk", "")?.trim().orEmpty()
        require(model.isNotEmpty()) { "Set an installed CoffeeTalk model ID in AstraVoice" }
        val key = SecureKeys(context).get("CoffeeTalk")
        require(!key.isNullOrBlank()) { "Create a CoffeeTalk API key and save it in AstraVoice" }
        val messages = JSONArray().put(JSONObject().put("role", "user").put("content", question))
        val payload = JSONObject().put("model", model).put("messages", messages).put("stream", false).toString()
        val connection = URL(ENDPOINT).openConnection() as HttpURLConnection
        connection.requestMethod = "POST"
        connection.instanceFollowRedirects = false
        connection.connectTimeout = 3000
        connection.readTimeout = 120000
        connection.doOutput = true
        connection.setRequestProperty("Content-Type", "application/json")
        connection.setRequestProperty("Authorization", "Bearer $key")
        try {
            connection.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            check(connection.responseCode == 200) { "CoffeeTalk returned HTTP ${connection.responseCode}" }
            val result = connection.inputStream.bufferedReader().use { it.readText().take(200000) }
            val text = JSONObject(result).optJSONObject("message")?.optString("content").orEmpty()
            check(text.isNotBlank()) { "CoffeeTalk returned an empty response" }
            return text.take(3500)
        } finally { connection.disconnect() }
    }
}
