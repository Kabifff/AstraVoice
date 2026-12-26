package com.kabifff.astravoice.features

/** In-memory, bounded context. Never writes transcripts to disk. */
data class Turn(val role: String, val text: String)
class Conversation(private val maxTurns: Int = 12) {
    private val turns = ArrayDeque<Turn>()
    fun append(role: String, text: String) {
        require(role == "user" || role == "assistant")
        turns.addLast(Turn(role, text.take(8000)))
        while (turns.size > maxTurns.coerceIn(2, 100)) turns.removeFirst()
    }
    fun snapshot(): List<Turn> = turns.toList()
    fun clear() = turns.clear()
    fun contextForTransfer(): String = turns.joinToString("\n") { "${it.role}: ${it.text}" }
}
