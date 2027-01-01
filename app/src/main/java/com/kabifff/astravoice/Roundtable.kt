package com.kabifff.astravoice

import android.content.Context
import com.kabifff.astravoice.features.Assistants
import com.kabifff.astravoice.features.Prompts
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.Executors

/** Asks several assistants the same question at once. Each sees only the question and its own earlier conversation. */
object Roundtable {
    data class Seat(val assistant: String, val answer: String? = null, val problem: String? = null) { val waiting get() = answer == null && problem == null }
    /** [comparison] is written by one assistant that read the others' answers, only when the user asks for it. */
    data class Round(val id: Int = 0, val question: String = "", val seats: List<Seat> = emptyList(), val comparison: Seat? = null) {
        val finished get() = seats.none { it.waiting } && comparison?.waiting != true
        val answers get() = seats.mapNotNull { seat -> seat.answer?.let { seat.assistant to it } }
    }

    private val table = MutableStateFlow(Round())
    val round: StateFlow<Round> = table
    private val workers = Executors.newCachedThreadPool { Thread(it, "astravoice-roundtable").apply { isDaemon = true } }
    private var cancellation = Cancellation()

    /** Assistants that are set up to answer. */
    fun ready(context: Context): List<String> = Assistants.answering.filter { Answers.isReady(context, it) }
    fun members(context: Context): List<String> = ready(context) - VoiceSettings.absent(context)

    /** Returns at once. [onSeat] runs on a background thread as each assistant finishes. */
    fun ask(members: List<String>, question: String, answer: (String) -> String, onSeat: (Seat) -> Unit = {}): Round {
        require(members.isNotEmpty()) { "Set up at least one assistant for the roundtable first." }
        val token = Cancellation()
        val round = synchronized(this) {
            cancellation.cancel(); cancellation = token
            Round(table.value.id + 1, question, members.map { Seat(it) }).also { table.value = it }
        }
        members.forEach { name -> run(token, name, { answer(name) }) { seat ->
            // A newer question owns the table; a late answer to an older one isn't shown under it.
            change(round.id) { now -> now.copy(seats = now.seats.map { if (it.assistant == name) seat else it }) }
            onSeat(seat)
        } }
        return round
    }

    /** Has [judge] compare the answers on the table. They are sent to it, so this happens only when asked for. */
    fun compare(judge: String, ask: (prompt: String, system: String) -> String, onDone: (Seat) -> Unit = {}) {
        val token: Cancellation; val now: Round
        synchronized(this) {
            now = table.value
            require(now.finished && now.answers.size > 1) { "There need to be at least two answers to compare." }
            token = cancellation
            table.value = now.copy(comparison = Seat(judge))
        }
        run(token, judge, { ask(Prompts.compare(now.question, now.answers), Prompts.COMPARE_SYSTEM) }) { seat -> change(now.id) { it.copy(comparison = seat) }; onDone(seat) }
    }

    private fun run(token: Cancellation, name: String, answer: () -> String, done: (Seat) -> Unit) = workers.execute {
        done(runCatching { Seat(name, answer = token.use { answer().also { token.check() } }) }
            .getOrElse { Seat(name, problem = if (token.cancelled) "Cancelled." else it.message ?: "No answer.") })
    }

    private fun change(id: Int, how: (Round) -> Round) = table.update { if (it.id == id) how(it) else it }

    /** Ends requests still waiting and keeps the answers that arrived. */
    fun cancel() = synchronized(this) { cancellation.also { cancellation = Cancellation() } }.cancel()
    fun clear() { cancel(); table.update { Round(it.id + 1) } }
}
