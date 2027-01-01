package com.kabifff.astravoice

import com.kabifff.astravoice.features.Prompts
import com.kabifff.astravoice.features.Statement
import com.kabifff.astravoice.features.Tokens
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/**
 * A debate between assistants with a fixed number of requests, known before it starts.
 * It stops at the first failure, when its token allowance is used up, or when cancelled.
 */
object Debate {
    data class Plan(val topic: String, val members: List<String>, val rounds: Int, val maxTokens: Long) {
        init {
            require(topic.isNotBlank() && topic.length <= 500) { "Choose a topic of up to 500 characters." }
            require(members.size in 2..4 && members.toSet().size == members.size) { "A debate needs two to four different assistants." }
            require(rounds in 1..MAX_ROUNDS) { "A debate has one to $MAX_ROUNDS rounds." }
            require(maxTokens > 0) { "Set a token limit." }
        }
        val requests get() = requests(members.size, rounds)
    }
    data class State(val id: Int = 0, val topic: String = "", val statements: List<Statement> = emptyList(), val running: Boolean = false,
        val next: String = "", val note: String = "", val tokens: Long = 0)

    private val live = MutableStateFlow(State())
    val state: StateFlow<State> = live
    private var cancellation = Cancellation()

    const val MAX_ROUNDS = 3
    const val SUMMARY = "Summary"
    /** Each statement, plus one summary. */
    fun requests(members: Int, rounds: Int) = members * rounds + 1

    /** Runs the whole debate on the calling thread. [ask] gets assistant, prompt and instructions. */
    fun run(plan: Plan, ask: (String, String, String) -> AiReply, onStatement: (Statement) -> Unit = {}) {
        val mine: Int; val token = Cancellation()
        synchronized(this) {
            check(!live.value.running) { "A debate is already running." }
            mine = live.value.id + 1; cancellation = token
            live.value = State(mine, plan.topic, running = true)
        }
        fun change(how: (State) -> State) = live.update { if (it.id == mine) how(it) else it }
        val said = mutableListOf<Statement>(); var used = 0L
        fun turn(who: String, side: String, prompt: String, system: String, label: String = who) {
            change { it.copy(next = label) }
            val reply = ask(who, prompt, system)
            token.check()
            // Without a reported count, a cautious estimate keeps the allowance meaningful: about four characters a token.
            used += spent(reply.tokens) ?: ((prompt.length + system.length + reply.text.length) / 4L)
            val statement = Statement(label, side, reply.text)
            if (label != SUMMARY) said += statement
            change { it.copy(statements = it.statements + statement, tokens = used) }
            onStatement(statement)
        }
        var note = ""
        try {
            token.use {
                debate@ for (round in 1..plan.rounds) for ((index, who) in plan.members.withIndex()) {
                    if (used >= plan.maxTokens) { note = "Stopped at the token limit."; break@debate }
                    val side = Prompts.side(index)
                    turn(who, side, Prompts.debateTurn(plan.topic, side, said), Prompts.debateSystem(side))
                }
                if (note.isEmpty()) turn(plan.members.first(), "by ${plan.members.first()}", Prompts.debateSummary(plan.topic, said), Prompts.SUMMARY_SYSTEM, SUMMARY)
            }
        } catch (e: Exception) {
            note = if (token.cancelled) "Cancelled." else "Stopped: ${e.message ?: "a request failed"}"
        } finally {
            change { it.copy(running = false, next = "", note = note) }
        }
    }

    private fun spent(tokens: Tokens?): Long? = if (tokens?.input == null || tokens.output == null) null else tokens.input + tokens.output

    fun cancel() = synchronized(this) { cancellation }.cancel()
    fun clear() { cancel(); live.update { State(it.id + 1) } }
}
