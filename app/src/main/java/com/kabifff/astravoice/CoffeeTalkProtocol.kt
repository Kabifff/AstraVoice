package com.kabifff.astravoice

import com.kabifff.astravoice.features.Tokens
import com.kabifff.astravoice.features.Turn
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI

/**
 * CoffeeTalk's Ollama-style API, checked against its source (internal/server/compat.go):
 * - POST /api/chat answers 404 only when the named model isn't installed on that server.
 * - GET /v1/models lists IDs with display names but always needs a key; GET /api/tags lists IDs and, like /api/chat,
 *   needs no key from the same device unless the owner turned that off.
 * - GET /api/status needs no key and identifies the server.
 */
object CoffeeTalkProtocol {
    const val LOCAL = "http://127.0.0.1:11500"
    private const val MAX_QUESTION = 4000

    data class Model(val id: String, val name: String)

    fun request(model: String, question: String, history: List<Turn> = emptyList(), system: String? = null, limit: Int = MAX_QUESTION): String {
        require(model.isNotBlank() && model.length <= 200) { "Choose a valid CoffeeTalk model" }
        require(question.isNotBlank() && question.length <= limit) { "Question must be 1 to $limit characters" }
        val messages = JSONArray()
        if (!system.isNullOrBlank()) messages.put(message("system", system))
        history.forEach { messages.put(message(it.role, it.text)) }
        messages.put(message("user", question))
        return JSONObject().put("model", model.trim()).put("messages", messages).put("stream", false)
            .put("think", false) // A spoken reply shouldn't wait for minutes of hidden reasoning on a phone.
            .toString()
    }

    private fun message(role: String, text: String) = JSONObject().put("role", role).put("content", text)

    fun response(body: String): String {
        val json = JSONObject(body)
        check(!json.has("error")) { "CoffeeTalk returned an error" }
        val answer = json.optJSONObject("message")?.optString("content").orEmpty().trim()
        check(answer.isNotEmpty()) { "CoffeeTalk returned no answer" }
        return answer
    }

    /** The server reports only how much it wrote, not how much it read. */
    fun tokens(body: String): Tokens? = JSONObject(body).let { if (it.has("eval_count")) Tokens(null, it.getLong("eval_count")) else null }

    /** Reads either model list: {"data":[{id,name}]} or {"models":[{model,name}]}. */
    fun models(body: String): List<Model> {
        val json = JSONObject(body)
        val list = json.optJSONArray("data") ?: json.optJSONArray("models") ?: throw IllegalStateException("That isn't a CoffeeTalk model list")
        return (0 until list.length()).mapNotNull { i ->
            val item = list.optJSONObject(i) ?: return@mapNotNull null
            val id = item.optString("id").ifBlank { item.optString("model") }.ifBlank { item.optString("name") }
            if (id.isBlank()) null else Model(id, item.optString("name").ifBlank { id })
        }
    }

    /** The model to ask: the saved one, or the only one installed when nothing was chosen. */
    fun choose(saved: String, installed: List<Model>): Model? {
        val name = saved.trim()
        if (name.isEmpty()) return installed.singleOrNull()
        return installed.firstOrNull { it.id == name } ?: installed.firstOrNull { it.id.equals(name, true) || it.name.equals(name, true) }
    }

    fun failure(code: Int, body: String, remote: Boolean): String {
        val detail = errorText(body)
        val place = if (remote) "your computer" else "this phone"
        return when (code) {
            401 -> "CoffeeTalk didn't accept the API key. Make one in CoffeeTalk under Account, API keys."
            403 -> "This CoffeeTalk key isn't allowed to chat."
            404 -> "That model isn't installed on $place. Choose one with Find models."
            in 300..399 -> "CoffeeTalk redirected the request, so it was stopped to protect your key. Check the address."
            502, 503 -> "CoffeeTalk couldn't start the model" + if (detail.isEmpty()) "." else ": $detail"
            else -> "CoffeeTalk answered with HTTP $code" + if (detail.isEmpty()) "." else ": $detail"
        }
    }

    fun errorText(body: String): String = runCatching {
        when (val error = JSONObject(body).opt("error")) {
            is JSONObject -> error.optString("message")
            null, JSONObject.NULL -> ""
            else -> error.toString()
        }
    }.getOrDefault("").replace(Regex("\\s+"), " ").trim().take(160)

    /** Accepts only an https address of a server, so the key can never travel in the clear. */
    fun remoteAddress(typed: String): String {
        val text = typed.trim().trimEnd('/')
        val uri = runCatching { URI(if ("://" in text) text else "https://$text") }.getOrNull()
        require(uri != null && !uri.host.isNullOrBlank()) { "Enter your computer's CoffeeTalk address" }
        require(uri.scheme.equals("https", true)) { "Use the https address. In Tailscale, turn on HTTPS certificates first." }
        require(uri.userInfo == null && uri.path.isNullOrEmpty() && uri.query == null && uri.fragment == null) { "Use only the address, with nothing after it" }
        return "https://${uri.host.lowercase()}" + if (uri.port in 1..65535 && uri.port != 443) ":${uri.port}" else ""
    }
}
