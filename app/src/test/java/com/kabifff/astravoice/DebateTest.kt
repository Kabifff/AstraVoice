package com.kabifff.astravoice

import com.kabifff.astravoice.features.Tokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class DebateTest {
    private val prompts = mutableListOf<String>()
    private fun plan(rounds: Int = 2, tokens: Long = 100_000) = Debate.Plan("Tea or coffee", listOf("Claude", "Gemini"), rounds, tokens)
    private fun run(plan: Debate.Plan, tokens: Tokens? = Tokens(10, 10), answer: (Int) -> String = { "point $it" }) =
        Debate.run(plan, { _, prompt, _ -> prompts += prompt; AiReply(answer(prompts.size), tokens) })
    @Before fun reset() = Debate.clear()

    @Test fun makesExactlyThePromisedRequests() {
        val plan = plan()
        run(plan)
        assertEquals(5, plan.requests); assertEquals(5, prompts.size)
        val state = Debate.state.value
        assertEquals(listOf("Claude", "Gemini", "Claude", "Gemini", "Summary"), state.statements.map { it.speaker })
        assertEquals(listOf("in favor", "against"), state.statements.take(2).map { it.side })
        assertTrue(prompts[1].contains("point 1") && prompts[4].contains("point 4"))
        assertFalse(state.running); assertEquals("", state.note); assertEquals(100L, state.tokens)
    }
    @Test fun stopsAtTheTokenLimit() {
        run(plan(3, 50), Tokens(20, 20))
        assertEquals(2, prompts.size); assertTrue(Debate.state.value.note.contains("token limit"))
    }
    @Test fun missingTokenReportsStillCountTowardTheLimit() {
        run(plan(3, 500), null) { "a".repeat(4000) }
        assertEquals(1, prompts.size)
    }
    @Test fun stopsAtTheFirstFailure() {
        run(plan()) { if (it == 2) error("No credit") else "ok" }
        assertEquals(2, prompts.size); assertEquals("Stopped: No credit", Debate.state.value.note)
    }
    @Test fun cancelStopsBeforeTheNextRequest() {
        run(plan()) { if (it == 2) Debate.cancel(); "ok" }
        assertEquals(2, prompts.size); assertEquals("Cancelled.", Debate.state.value.note)
        prompts.clear(); run(plan(1)); assertEquals("a new debate can start", 3, prompts.size)
    }
    @Test fun rejectsUnboundedPlans() {
        listOf({ plan(0) }, { plan(4) }, { plan(1, 0) }, { Debate.Plan("t", listOf("Claude"), 1, 9) }, { Debate.Plan("t", listOf("Claude", "Claude"), 1, 9) }, { Debate.Plan(" ", listOf("Claude", "Gemini"), 1, 9) })
            .forEach { assertThrows(IllegalArgumentException::class.java) { it() } }
    }
}
