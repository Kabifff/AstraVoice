package com.kabifff.astravoice

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.kabifff.astravoice.features.Assistants
import com.kabifff.astravoice.features.Persona
import com.kabifff.astravoice.features.ReplyMode
import com.kabifff.astravoice.features.Routing
import com.kabifff.astravoice.features.Tokens
import com.kabifff.astravoice.features.Turn

data class AiReply(val text: String, val tokens: Tokens? = null)

/** A request that was carried out, and possibly billed, but gave no usable answer. */
class NoAnswer(message: String, val tokens: Tokens?) : IllegalStateException(message)

/** The only way to an assistant. Private mode, limits and usage counting live here so no feature can go around them. */
object Answers {
    private const val STYLE = "You are answering through a voice assistant, so your reply is read aloud. " +
        "Be conversational and brief, usually two or three sentences. Avoid lists, tables, markup and links unless asked."

    /** Blocking. Uses and extends the assistant's own conversation. Throws with a message fit to be spoken. */
    fun ask(context: Context, assistant: String, question: String): String {
        val session = LiveConversationMemory.begin(assistant, VoiceSettings.contextTurns(context))
        val system = Persona.system(STYLE, VoiceSettings.persona(context, assistant), VoiceSettings.customPersona(context, assistant))
        val language = VoiceSettings.language(context).instruction
        val inLanguage = if (language.isEmpty()) system else "$system\n\n$language"
        val brief = if (VoiceSettings.replyMode(context) == ReplyMode.WHISPER) "$inLanguage\n\n${ReplyMode.BRIEF}" else inLanguage
        val answer = send(context, assistant, question.take(4000), session.history, brief, VoiceSettings.replyTokens(context)).text
        if (LiveConversationMemory.record(session, question, answer)) {
            // A full disk shouldn't cost the user the answer they are waiting for.
            runCatching { SavedConversations.save(context, assistant, question, answer) }
                .onFailure { VoiceDiagnostics.error("The reply couldn't be saved: ${it.message}") }
        }
        return answer
    }

    /** Blocking. A single request that neither sees nor changes any conversation. */
    fun once(context: Context, assistant: String, prompt: String, system: String): AiReply =
        send(context, assistant, prompt, emptyList(), "$system ${VoiceSettings.language(context).instruction}".trim(), VoiceSettings.replyTokens(context).coerceAtMost(2048))

    private fun send(context: Context, assistant: String, prompt: String, history: List<Turn>, system: String, maxTokens: Int): AiReply {
        val request: () -> AiReply
        if (assistant == Assistants.COFFEETALK) {
            val config = CoffeeTalkConfig(context)
            val client = config.client()
            request = { client.reply(config.model(), prompt, history, system) }
        } else {
            check(!VoiceSettings.privateOnly(context)) { "Private mode is on, so $assistant wasn't asked. Turn it off under Chats to use $assistant." }
            val model = VoiceSettings.prefs(context).getString("model_$assistant", "").orEmpty().trim()
            val key = SecureKeys(context).get(assistant)
            check(!key.isNullOrBlank()) { "Add an API key for $assistant first." }
            check(model.isNotBlank()) { "Choose a model for $assistant first." }
            request = { AiClient.ask(AiRequest(assistant, model, key, prompt, history, system, maxTokens)) }
        }
        Usage.begin(context, assistant)
        return try {
            request().also { Usage.end(context, assistant, it.tokens, answered = true) }
        } catch (e: Exception) {
            Usage.end(context, assistant, (e as? NoAnswer)?.tokens, answered = false)
            throw e
        }
    }

    /** Set up well enough to be asked. */
    fun isReady(context: Context, assistant: String): Boolean =
        if (assistant == Assistants.COFFEETALK) CoffeeTalkConfig(context).let { it.direct && (!it.remote || it.address.isNotBlank() && it.hasKey()) }
        else !VoiceSettings.privateOnly(context) && SecureKeys(context).exists(assistant) && !VoiceSettings.prefs(context).getString("model_$assistant", "").isNullOrBlank()

    fun situation(context: Context) = Routing.Situation(
        VoiceSettings.pipPrefers(context), Assistants.answering.filter { isReady(context, it) }, online(context),
        VoiceSettings.privateOnly(context), Usage.overBudget(context),
    )

    private fun online(context: Context): Boolean = runCatching {
        val manager = context.getSystemService(ConnectivityManager::class.java)
        manager.getNetworkCapabilities(manager.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
    }.getOrDefault(true)
}
