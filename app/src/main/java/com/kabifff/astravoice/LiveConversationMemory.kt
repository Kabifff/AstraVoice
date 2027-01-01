package com.kabifff.astravoice

import com.kabifff.astravoice.features.ConversationSessions
import com.kabifff.astravoice.features.Turn

/** Conversations held in this process, shared by the listening service and the screens. */
object LiveConversationMemory {
    /** A question in progress. [epoch] lets a conversation cleared meanwhile stay cleared. */
    data class Session(val assistant: String, val history: List<Turn>, val epoch: Int)

    val sessions = ConversationSessions(MAX_TURNS)

    fun begin(assistant: String, contextTurns: Int): Session {
        val epoch = sessions.epoch(assistant)
        return Session(assistant, if (contextTurns <= 0) emptyList() else sessions.context(assistant, contextTurns), epoch)
    }

    fun record(session: Session, question: String, answer: String): Boolean =
        question.isNotBlank() && answer.isNotBlank() && sessions.record(session.assistant, question, answer, session.epoch)

    const val MAX_TURNS = 40
}
