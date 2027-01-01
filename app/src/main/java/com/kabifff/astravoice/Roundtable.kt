package com.kabifff.astravoice

import android.content.Context
import com.kabifff.astravoice.features.Assistants
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.Executors

/** Asks several assistants the same question at once. Each sees only the question and its own earlier conversation. */
object Roundtable {
    data class Seat(val assistant: String, val answer: String? = null, val problem: String? = null) { val waiting get() = answer == null && problem == null }
    data class Round(val id: Int = 0, val question: String = "", val seats: List<Seat> = emptyList()) { val finished get() = seats.none { it.waiting } }

    private val table = MutableStateFlow(Round())
    val round: StateFlow<Round> = table
    private val workers = Executors.newCachedThreadPool { Thread(it, "astravoice-roundtable").apply { isDaemon = true } }

    /** Assistants that are set up to answer. */
    fun ready(context: Context): List<String> = Assistants.answering.filter { Answers.isReady(context, it) }
    fun members(context: Context): List<String> = ready(context) - VoiceSettings.absent(context)

    /** Returns at once. [onSeat] runs on a background thread as each assistant finishes. */
    fun ask(members: List<String>, question: String, answer: (String) -> String, onSeat: (Seat) -> Unit = {}): Round {
        require(members.isNotEmpty()) { "Set up at least one assistant for the roundtable first." }
        val round = synchronized(this) { Round(table.value.id + 1, question, members.map { Seat(it) }).also { table.value = it } }
        members.forEach { name ->
            workers.execute {
                val seat = runCatching { Seat(name, answer = answer(name)) }.getOrElse { Seat(name, problem = it.message ?: "No answer.") }
                // A newer question owns the table; a late answer to an older one isn't shown under it.
                table.update { now -> if (now.id == round.id) now.copy(seats = now.seats.map { if (it.assistant == name) seat else it }) else now }
                onSeat(seat)
            }
        }
        return round
    }

    fun clear() = table.update { Round(it.id + 1) }
}
