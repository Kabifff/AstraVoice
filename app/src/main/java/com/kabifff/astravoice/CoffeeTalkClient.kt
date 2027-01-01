package com.kabifff.astravoice

import com.kabifff.astravoice.features.Turn
import org.json.JSONObject
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException

/** Talks to one CoffeeTalk server. Has no Android dependencies, so it is tested against a real server. */
class CoffeeTalkClient(private val base: String, private val key: String?, private val remote: Boolean = false) {
    /** Result of a connection test, in words the settings screen can show as they are. */
    data class Check(val ok: Boolean, val message: String, val models: List<CoffeeTalkProtocol.Model> = emptyList())

    private val headers = if (key.isNullOrBlank()) emptyMap() else mapOf("Authorization" to "Bearer $key")

    fun models(): List<CoffeeTalkProtocol.Model> {
        val path = if (headers.isEmpty()) "/api/tags" else "/v1/models"
        val reply = call(path, readMs = 10_000)
        check(reply.code == 200) { CoffeeTalkProtocol.failure(reply.code, reply.body, remote) }
        return CoffeeTalkProtocol.models(reply.body)
    }

    fun ask(model: String, question: String, history: List<Turn> = emptyList(), system: String? = null): String = reply(model, question, history, system).text

    fun reply(model: String, question: String, history: List<Turn> = emptyList(), system: String? = null): AiReply {
        val chosen = model.ifBlank {
            val installed = models()
            CoffeeTalkProtocol.choose("", installed)?.id ?: throw IllegalStateException(
                if (installed.isEmpty()) noModels() else "Choose which CoffeeTalk model to use in Assistants."
            )
        }
        val body = CoffeeTalkProtocol.request(chosen, question, history, system, limit = 24_000)
        val reply = call("/api/chat", body, readMs = 180_000)
        check(reply.code == 200) { CoffeeTalkProtocol.failure(reply.code, reply.body, remote) }
        return AiReply(CoffeeTalkProtocol.response(reply.body), CoffeeTalkProtocol.tokens(reply.body))
    }

    fun check(model: String): Check = try {
        // Asked without the key: a "Models only" key may not use this route, and the server hasn't shown it is CoffeeTalk yet.
        val status = call("/api/status", readMs = 5_000, auth = emptyMap())
        when {
            status.code != 200 || runCatching { JSONObject(status.body).optString("name") }.getOrNull() != "CoffeeTalk" ->
                Check(false, if (status.code == 200) "Something answered, but it isn't CoffeeTalk." else CoffeeTalkProtocol.failure(status.code, status.body, remote))
            else -> {
                val models = models()
                val chosen = CoffeeTalkProtocol.choose(model, models)
                when {
                    models.isEmpty() -> Check(false, "Connected. " + noModels())
                    chosen != null -> Check(true, "Connected. ${chosen.name} is ready.", models)
                    model.isBlank() -> Check(false, "Connected. Choose a model below.", models)
                    else -> Check(false, "Connected, but \"$model\" isn't installed there. Choose a model below.", models)
                }
            }
        }
    } catch (e: Exception) { Check(false, e.message ?: "The connection test failed.") }

    private fun noModels() = if (remote) "No models are installed on your computer yet." else
        "No models are installed on this phone. Models on your computer are separate: download one in CoffeeTalk with this phone selected."

    private fun call(path: String, body: String? = null, readMs: Int, auth: Map<String, String> = headers): JsonHttp.Reply = try {
        // Connecting is safe to repeat: nothing was sent yet. A timeout while answering is not repeated.
        try { send(path, body, readMs, auth) } catch (_: ConnectException) { Thread.sleep(700); send(path, body, readMs, auth) }
    } catch (_: ConnectException) {
        throw IllegalStateException(if (remote) "Your computer's CoffeeTalk isn't reachable. Check that it's on and connected." else
            "CoffeeTalk isn't running on this phone. Open CoffeeTalk and switch it to this phone.")
    } catch (_: UnknownHostException) {
        throw IllegalStateException("That address wasn't found. Check it, and that Tailscale is connected if you use it.")
    } catch (_: SocketTimeoutException) {
        throw IllegalStateException("CoffeeTalk took too long. A smaller model answers faster.")
    } catch (_: IOException) {
        throw IllegalStateException("The connection to CoffeeTalk broke off. Try again.")
    }

    private fun send(path: String, body: String?, readMs: Int, auth: Map<String, String>) =
        JsonHttp.send(URL(base + path), auth, body, connectMs = if (remote) 10_000 else 3_000, readMs = readMs)
}
