package com.kabifff.astravoice

import android.content.Context
import com.kabifff.astravoice.features.Route
import com.kabifff.astravoice.features.Routing
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** A question asked on screen. Lives outside the screen so turning the phone doesn't lose the answer. */
object TypedQuestion {
    data class State(val waitingFor: String? = null, val question: String = "", val answer: String = "", val route: String = "", val problem: String = "")

    private val live = MutableStateFlow(State())
    val state: StateFlow<State> = live
    private var cancellation = Cancellation()

    /** [assistant] null lets AstraVoice choose, by the same rules as Pip. */
    @Synchronized fun ask(context: Context, assistant: String?, question: String) {
        val app = context.applicationContext
        cancellation.cancel()
        val token = Cancellation().also { cancellation = it }
        val (who, route) = if (assistant != null) assistant to "" else when (val choice = Routing.choose(question, Answers.situation(app))) {
            is Route.To -> choice.assistant to "${choice.assistant} answered. ${choice.reason}."
            Route.Everyone -> { live.value = State(question = question, problem = "To compare everyone's answers, ask on the Roundtable tab."); return }
            is Route.Nobody -> { live.value = State(question = question, problem = choice.reason); return }
        }
        live.value = State(waitingFor = who, question = question)
        Thread({
            val result = runCatching { token.use { Answers.ask(app, who, question) } }
            synchronized(this) {
                if (cancellation === token) live.value = State(question = question, answer = result.getOrDefault(""), route = if (result.isSuccess) route else "",
                    problem = if (token.cancelled) "Cancelled." else result.exceptionOrNull()?.let { it.message ?: "No answer." }.orEmpty())
            }
        }, "astravoice-typed").start()
    }

    @Synchronized fun cancel() = cancellation.cancel()
}
