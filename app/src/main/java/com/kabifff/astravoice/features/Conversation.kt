package com.kabifff.astravoice.features

/** Ephemeral conversation context; no transcript persistence. */
data class Turn(val role: String, val text: String)
class Conversation(private val maxTurns: Int = 12) {
 private val turns = ArrayDeque<Turn>()
 @Synchronized fun append(role: String, text: String) {
  require(role == "user" || role == "assistant")
  require(text.isNotBlank())
  turns.addLast(Turn(role, text.take(4000)))
  while (turns.size > maxTurns.coerceIn(2, 100)) turns.removeFirst()
 }
 @Synchronized fun snapshot(): List<Turn> = turns.toList()
 @Synchronized fun clear() = turns.clear()
 @Synchronized fun contextForTransfer(): String = turns.joinToString("\n") { "${it.role}: ${it.text}" }
}
/** Keeps separate bounded conversations for each assistant, avoiding cross-provider leakage. */
class ConversationSessions(private val maxTurns: Int = 12) {
 private val sessions = mutableMapOf<String, Conversation>()
 @Synchronized fun history(provider: String): List<Turn> = sessions[provider]?.snapshot().orEmpty()
 @Synchronized fun record(provider: String, question: String, answer: String) {
  val conversation = sessions.getOrPut(provider) { Conversation(maxTurns) }
  conversation.append("user", question)
  conversation.append("assistant", answer)
 }
 @Synchronized fun clear(provider: String? = null) {
  if (provider == null) sessions.clear() else sessions.remove(provider)
 }
}
