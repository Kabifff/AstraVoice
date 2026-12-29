package com.kabifff.astravoice

import android.content.Context
import java.net.HttpURLConnection
import java.net.URL

/** Only connects to the fixed on-device CoffeeTalk server. */
object CoffeeTalkLocalClient {
    // Construct the loopback address from components to avoid URL rewriting by source tooling.
    private val endpoint = URL("http", "127.0.0.1", 11500, "/api/chat")
    fun ask(context: Context, question: String): String {
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        val model = prefs.getString("model_CoffeeTalk", "")?.trim().orEmpty()
        val key = SecureKeys(context).get("CoffeeTalk")
        require(!key.isNullOrBlank()) { "Create a CoffeeTalk API key and save it in AstraVoice" }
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
            check(connection.responseCode == 200) { "CoffeeTalk returned HTTP ${connection.responseCode}" }
            val result = connection.inputStream.bufferedReader().use { reader ->
                val chars = CharArray(8192)
                val out = StringBuilder()
                while (true) {
                    val n = reader.read(chars)
                    if (n < 0) break
                    require(out.length + n <= 200000) { "CoffeeTalk response too large" }
                    out.append(chars, 0, n)
                }
                out.toString()
            }
            return CoffeeTalkProtocol.response(result)
        } finally { connection.disconnect() }
    }
}
