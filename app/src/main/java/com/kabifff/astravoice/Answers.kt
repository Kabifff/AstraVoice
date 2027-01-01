package com.kabifff.astravoice

import android.content.Context
import com.kabifff.astravoice.features.Assistants

/** Asks one assistant a question with its own conversation, and remembers the exchange only when it really answered. */
object Answers {
    private const val STYLE = "You are answering through a voice assistant, so your reply is read aloud. " +
        "Be conversational and brief, usually two or three sentences. Avoid lists, tables, markup and links unless asked."

    /** Blocking. Throws with a message fit to be spoken when no answer could be had. */
    fun ask(context: Context, assistant: String, question: String): String {
        val session = LiveConversationMemory.begin(assistant, VoiceSettings.contextTurns(context))
        val answer = if (assistant == Assistants.COFFEETALK) {
            val config = CoffeeTalkConfig(context)
            config.client().ask(config.model(), question.take(4000), session.history, STYLE)
        } else {
            val model = VoiceSettings.prefs(context).getString("model_$assistant", "").orEmpty().trim()
            val key = SecureKeys(context).get(assistant)
            check(!key.isNullOrBlank()) { "Add an API key for $assistant first." }
            check(model.isNotBlank()) { "Choose a model for $assistant first." }
            AiClient.ask(AiRequest(assistant, model, key, question, session.history, STYLE, VoiceSettings.replyTokens(context)))
        }
        if (LiveConversationMemory.record(session, question, answer)) {
            // A full disk shouldn't cost the user the answer they are waiting for.
            runCatching { SavedConversations.save(context, assistant, question, answer) }
                .onFailure { VoiceDiagnostics.error("The reply couldn't be saved: ${it.message}") }
        }
        return answer
    }

    fun isReady(context: Context, assistant: String): Boolean =
        if (assistant == Assistants.COFFEETALK) CoffeeTalkConfig(context).let { it.direct && (!it.remote || it.address.isNotBlank() && it.hasKey()) }
        else SecureKeys(context).exists(assistant) && !VoiceSettings.prefs(context).getString("model_$assistant", "").isNullOrBlank()
}
