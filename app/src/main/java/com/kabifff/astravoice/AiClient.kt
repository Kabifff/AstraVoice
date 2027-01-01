package com.kabifff.astravoice

import com.kabifff.astravoice.features.Tokens
import com.kabifff.astravoice.features.Turn
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException

data class AiRequest(
    val provider: String, val model: String, val key: String, val question: String,
    val history: List<Turn> = emptyList(), val system: String? = null, val maxTokens: Int = 1024,
) {
    /** Keeps the key out of any log or crash report that prints the request. */
    override fun toString() = "AiRequest($provider, $model)"
}

/** Builds and reads each provider's own format. Pure, so every format is covered by tests. */
object AiProtocol {
    data class Call(val url: String, val headers: Map<String, String>, val body: String?)
    data class Model(val id: String, val name: String)

    private val modelId = Regex("[A-Za-z0-9][A-Za-z0-9._:-]{1,120}")

    fun headers(provider: String, key: String): Map<String, String> = when (provider) {
        "Claude" -> mapOf("x-api-key" to key, "anthropic-version" to "2023-06-01")
        "ChatGPT" -> mapOf("Authorization" to "Bearer $key")
        "Gemini" -> mapOf("x-goog-api-key" to key)
        else -> error("$provider has no supported API")
    }

    fun request(r: AiRequest): Call {
        require(r.model.matches(modelId)) { "That model ID doesn't look right." }
        require(r.question.isNotBlank()) { "The question was empty." }
        val turns = r.history + Turn("user", r.question)
        val (url, body) = when (r.provider) {
            "Claude" -> "https://api.anthropic.com/v1/messages" to JSONObject()
                .put("model", r.model).put("max_tokens", r.maxTokens).put("messages", messages(turns))
                .apply { if (!r.system.isNullOrBlank()) put("system", r.system) }
            "ChatGPT" -> "https://api.openai.com/v1/responses" to JSONObject()
                .put("model", r.model).put("max_output_tokens", r.maxTokens).put("input", messages(turns)).put("store", false)
                .apply { if (!r.system.isNullOrBlank()) put("instructions", r.system) }
            "Gemini" -> "https://generativelanguage.googleapis.com/v1beta/models/${r.model}:generateContent" to JSONObject()
                .put("contents", JSONArray().apply {
                    turns.forEach { put(JSONObject().put("role", if (it.role == "assistant") "model" else "user").put("parts", parts(it.text))) }
                })
                .put("generationConfig", JSONObject().put("maxOutputTokens", r.maxTokens))
                .apply { if (!r.system.isNullOrBlank()) put("systemInstruction", JSONObject().put("parts", parts(r.system))) }
            else -> error("${r.provider} has no supported API")
        }
        return Call(url, headers(r.provider, r.key), body.toString())
    }

    private fun messages(turns: List<Turn>) = JSONArray().apply { turns.forEach { put(JSONObject().put("role", it.role).put("content", it.text)) } }
    private fun parts(text: String) = JSONArray().put(JSONObject().put("text", text))

    /** The spoken part of a reply. Hidden reasoning is skipped, and an empty or refused reply is an error, never an answer. */
    fun response(provider: String, body: String): String {
        val json = JSONObject(body)
        val (text, reason) = when (provider) {
            "Claude" -> json.optJSONArray("content").objects().filter { it.optString("type") == "text" }.joinToString("") { it.optString("text") } to json.optString("stop_reason")
            "ChatGPT" -> json.optJSONArray("output").objects().filter { it.optString("type") == "message" }
                .flatMap { it.optJSONArray("content").objects() }
                .joinToString("") { if (it.optString("type") == "refusal") it.optString("refusal") else if (it.optString("type") == "output_text") it.optString("text") else "" } to
                json.optJSONObject("incomplete_details")?.optString("reason").orEmpty()
            "Gemini" -> json.optJSONArray("candidates").objects().firstOrNull().let { first ->
                first?.optJSONObject("content")?.optJSONArray("parts").objects().filter { !it.optBoolean("thought") }.joinToString("") { it.optString("text") } to
                    (first?.optString("finishReason") ?: json.optJSONObject("promptFeedback")?.optString("blockReason").orEmpty())
            }
            else -> error("$provider has no supported API")
        }
        if (text.isNotBlank()) return text.trim()
        throw IllegalStateException(when (reason.lowercase()) {
            "max_tokens", "max_output_tokens" -> "$provider used its whole reply limit before answering. Raise the reply length in Settings."
            "refusal", "safety", "content_filter", "prohibited_content", "blocklist" -> "$provider declined to answer that."
            else -> "$provider sent an empty reply."
        })
    }

    /** Token counts from the provider's own report, including hidden reasoning, which is billed as output. */
    fun tokens(provider: String, body: String): Tokens? {
        val json = JSONObject(body)
        fun JSONObject.count(name: String) = if (has(name) && !isNull(name)) optLong(name) else null
        return when (provider) {
            "Gemini" -> json.optJSONObject("usageMetadata")?.let { u -> Tokens(u.count("promptTokenCount"), u.count("candidatesTokenCount")?.plus(u.count("thoughtsTokenCount") ?: 0) ?: u.count("thoughtsTokenCount")) }
            "Claude" -> json.optJSONObject("usage")?.let { u -> Tokens(u.count("input_tokens")?.plus(u.count("cache_creation_input_tokens") ?: 0)?.plus(u.count("cache_read_input_tokens") ?: 0), u.count("output_tokens")) }
            else -> json.optJSONObject("usage")?.let { u -> Tokens(u.count("input_tokens"), u.count("output_tokens")) }
        }
    }

    fun modelsCall(provider: String, key: String): Call = Call(when (provider) {
        "Claude" -> "https://api.anthropic.com/v1/models?limit=100"
        "ChatGPT" -> "https://api.openai.com/v1/models"
        "Gemini" -> "https://generativelanguage.googleapis.com/v1beta/models?pageSize=200"
        else -> error("$provider has no supported API")
    }, headers(provider, key), null)

    private val notForChat = Regex("embed|whisper|tts|dall-e|image|moderation|realtime|audio|transcribe|sora|babbage|davinci|veo|imagen|aqa", RegexOption.IGNORE_CASE)

    fun models(provider: String, body: String): List<Model> {
        val json = JSONObject(body)
        val found = if (provider == "Gemini") json.optJSONArray("models").objects()
            .filter { m -> m.optJSONArray("supportedGenerationMethods")?.let { a -> (0 until a.length()).any { a.optString(it) == "generateContent" } } ?: true }
            .map { m -> m.optString("name").removePrefix("models/").let { Model(it, m.optString("displayName").ifBlank { it }) } }
        else json.optJSONArray("data").objects().map { m -> m.optString("id").let { Model(it, m.optString("display_name").ifBlank { it }) } }
        return found.filter { it.id.matches(modelId) && !notForChat.containsMatchIn(it.id) }
    }

    fun failure(provider: String, code: Int, body: String): String {
        val detail = CoffeeTalkProtocol.errorText(body)
        return when (code) {
            401 -> "$provider didn't accept the API key."
            403 -> "$provider says this key isn't allowed to do that."
            402 -> "$provider says the account needs credit."
            404 -> "$provider doesn't offer that model to this key. Choose one with Find models."
            429 -> "$provider's usage limit was reached" + if (detail.isEmpty()) ". Try again later." else ": $detail"
            in 500..599 -> "$provider is having trouble right now. Try again in a minute."
            // Google reports a wrong key as a bad request.
            400 -> if (detail.contains("API key", true)) "$provider didn't accept the API key." else "$provider rejected the request" + if (detail.isEmpty()) "." else ": $detail"
            else -> "$provider answered with HTTP $code" + if (detail.isEmpty()) "." else ": $detail"
        }
    }

    /** Milliseconds to wait before the only retry, or null when retrying can't help or the wait is too long to sit through. */
    fun retryAfter(code: Int, seconds: Long?): Long? = when {
        code != 429 && code != 500 && code != 502 && code != 503 && code != 529 -> null
        seconds == null -> 1_500
        seconds in 0..10 -> seconds * 1000
        else -> null
    }

    private fun JSONArray?.objects(): List<JSONObject> = if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }
}

object AiClient {
    const val OFFLINE = "There's no internet connection."

    fun ask(request: AiRequest): AiReply {
        val body = send(request.provider, AiProtocol.request(request), 90_000)
        val tokens = AiProtocol.tokens(request.provider, body)
        return AiReply(try { AiProtocol.response(request.provider, body) } catch (e: IllegalStateException) { throw NoAnswer(e.message.orEmpty(), tokens) }, tokens)
    }

    /** Also serves as the key test: it costs nothing and fails clearly when the key is wrong. */
    fun models(provider: String, key: String): List<AiProtocol.Model> = AiProtocol.models(provider, send(provider, AiProtocol.modelsCall(provider, key), 20_000))

    private fun send(provider: String, call: AiProtocol.Call, readMs: Int): String {
        fun once() = JsonHttp.send(URL(call.url), call.headers, call.body, readMs = readMs)
        try {
            var reply = once()
            AiProtocol.retryAfter(reply.code, reply.retryAfterSeconds)?.let { Thread.sleep(it); reply = once() }
            check(reply.code in 200..299) { AiProtocol.failure(provider, reply.code, reply.body) }
            return reply.body
        } catch (_: UnknownHostException) { throw IllegalStateException(OFFLINE)
        } catch (_: SocketTimeoutException) { throw IllegalStateException("$provider took too long to answer.")
        } catch (_: IOException) { throw IllegalStateException("The connection to $provider failed.") }
    }
}
