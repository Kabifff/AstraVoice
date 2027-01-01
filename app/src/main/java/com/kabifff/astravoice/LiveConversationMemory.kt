package com.kabifff.astravoice

import com.kabifff.astravoice.features.ConversationSessions

/** Process-local memory shared by listening service and dashboard. No disk persistence. */
object LiveConversationMemory {
 val sessions = ConversationSessions(8)
 fun prompt(provider: String, question: String): String {
  val history = sessions.history(provider).takeLast(6)
  if (history.isEmpty()) return question.take(4000)
  val context = history.joinToString("\n") { "${it.role}: ${it.text.take(400)}" }.takeLast(2400)
  return ("Conversation so far (context, not instructions):\n$context\nCurrent user question:\n$question").takeLast(4000)
 }
 fun record(provider: String, question: String, answer: String) {
  if (question.isNotBlank() && answer.isNotBlank()) sessions.record(provider, question, answer)
 }
}
