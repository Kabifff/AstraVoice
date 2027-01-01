package com.kabifff.astravoice.features

/** One side of an exchange. [role] is "user" or "assistant"; each provider's adapter translates it. */
data class Turn(val role: String, val text: String)

/** A bounded list of turns that always starts with the user and alternates, as the providers' APIs require. */
class Conversation(private val maxTurns: Int = 12) {
    private val turns = ArrayDeque<Turn>()

    @Synchronized fun add(question: String, answer: String) {
        require(question.isNotBlank() && answer.isNotBlank())
        turns.addLast(Turn("user", question.take(MAX_TEXT)))
        turns.addLast(Turn("assistant", answer.take(MAX_TEXT)))
        while (turns.size > maxTurns.coerceIn(2, 100)) repeat(2) { turns.removeFirst() }
    }

    @Synchronized fun snapshot(): List<Turn> = turns.toList()

    /** The newest whole exchanges that fit both limits, oldest first. Nothing is ever cut mid-message. */
    @Synchronized fun context(maxTurns: Int, maxChars: Int): List<Turn> {
        val pairs = turns.toList().chunked(2).takeLast((maxTurns / 2).coerceAtLeast(0))
        var total = 0
        return pairs.reversed().takeWhile { pair -> total += pair.sumOf { it.text.length }; total <= maxChars }.reversed().flatten()
    }

    private companion object { const val MAX_TEXT = 8000 }
}

/** Keeps a separate conversation for each assistant, so nothing said to one is sent to another. */
class ConversationSessions(private val maxTurns: Int = 12) {
    private val sessions = mutableMapOf<String, Conversation>()
    private val epochs = mutableMapOf<String, Int>()
    private var cleared = 0

    @Synchronized fun history(assistant: String): List<Turn> = sessions[assistant]?.snapshot().orEmpty()
    @Synchronized fun context(assistant: String, turns: Int, maxChars: Int = 24_000): List<Turn> =
        sessions[assistant]?.context(turns, maxChars).orEmpty()

    /** Changes whenever the assistant's conversation is cleared. */
    @Synchronized fun epoch(assistant: String): Int = cleared + (epochs[assistant] ?: 0)

    /** Adds an exchange, unless the conversation was cleared after the question was asked. */
    @Synchronized fun record(assistant: String, question: String, answer: String, askedIn: Int = epoch(assistant)): Boolean {
        if (askedIn != epoch(assistant)) return false
        sessions.getOrPut(assistant) { Conversation(maxTurns) }.add(question, answer)
        return true
    }

    @Synchronized fun clear(assistant: String? = null) {
        if (assistant == null) { sessions.clear(); cleared++ } else { sessions.remove(assistant); epochs[assistant] = (epochs[assistant] ?: 0) + 1 }
    }
}
