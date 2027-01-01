package com.kabifff.astravoice

import com.kabifff.astravoice.features.Heard
import com.kabifff.astravoice.features.WakeSensitivity
import com.kabifff.astravoice.features.WakeSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WakeSessionTest {
    private val wakes = mapOf("Claude" to "Computer", "Gemini" to "Hey Gemini")
    private val session = WakeSession(12_000)
    private fun hear(text: String, at: Long) = session.hear(text, at, wakes, WakeSensitivity.BALANCED)

    @Test fun phraseThenQuestion() {
        assertEquals(Heard.Activated("Claude"), hear("computer", 0))
        assertEquals(Heard.Question("Claude", "what is rain", false), hear("what is rain", 5_000))
        assertEquals("only one question per activation", Heard.Ignored, hear("what is snow", 6_000))
    }
    @Test fun phraseAndQuestionTogether() = assertEquals(Heard.Question("Gemini", "what is rain", true), hear("hey gemini what is rain", 0))
    @Test fun activationExpires() {
        hear("computer", 0)
        assertFalse(session.expired(11_999))
        assertTrue(session.expired(12_000))
        assertFalse("reported once", session.expired(12_001))
        assertEquals(Heard.Ignored, hear("what is rain", 12_002))
    }
    @Test fun canSwitchAssistantWhileWaiting() {
        hear("computer", 0)
        assertEquals(Heard.Activated("Gemini"), hear("hey gemini", 1_000))
        assertEquals(Heard.Question("Gemini", "hello", false), hear("hello", 2_000))
    }
    @Test fun nearMissWhileWaitingIsTheQuestion() {
        hear("computer", 0)
        assertEquals(Heard.Question("Claude", "a gemini is what", false), hear("a gemini is what", 1_000))
    }
}
