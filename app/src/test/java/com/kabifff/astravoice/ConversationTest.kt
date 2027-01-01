package com.kabifff.astravoice

import com.kabifff.astravoice.features.ConversationSessions
import com.kabifff.astravoice.features.Turn
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConversationTest {
    @After fun reset() = LiveConversationMemory.sessions.clear()

    @Test fun keepsAssistantsApart() {
        val sessions = ConversationSessions()
        sessions.record("Claude", "secret", "reply")
        assertEquals(listOf(Turn("user", "secret"), Turn("assistant", "reply")), sessions.history("Claude"))
        assertTrue(sessions.history("Gemini").isEmpty())
        sessions.record("Gemini", "c", "d")
        sessions.clear("Claude")
        assertTrue(sessions.history("Claude").isEmpty())
        assertEquals(2, sessions.history("Gemini").size)
    }
    @Test fun dropsWholeExchangesAndStartsWithUser() {
        val sessions = ConversationSessions(5)
        repeat(10) { sessions.record("Claude", "q$it", "a$it") }
        assertEquals("q8", sessions.history("Claude").first().text)
        assertEquals("user", sessions.history("Claude").first().role)
        assertEquals(listOf("q9", "a9"), sessions.context("Claude", 3).map { it.text })
    }
    @Test fun contextLimitKeepsNewestWholeExchanges() {
        val sessions = ConversationSessions()
        sessions.record("Claude", "old".repeat(100), "x")
        sessions.record("Claude", "new", "y")
        assertEquals(listOf("new", "y"), sessions.context("Claude", 10, maxChars = 50).map { it.text })
        assertTrue(sessions.context("Claude", 10, maxChars = 1).isEmpty())
    }
    @Test fun clearingDuringRequestDiscardsItsAnswer() {
        val asked = LiveConversationMemory.begin("Claude", 12)
        LiveConversationMemory.sessions.clear("Claude")
        assertFalse(LiveConversationMemory.record(asked, "private", "answer"))
        val again = LiveConversationMemory.begin("Claude", 12)
        LiveConversationMemory.sessions.clear()
        assertFalse(LiveConversationMemory.record(again, "private", "answer"))
        assertTrue(LiveConversationMemory.sessions.history("Claude").isEmpty())
    }
    @Test fun memoryOffSendsNothingEarlier() {
        LiveConversationMemory.record(LiveConversationMemory.begin("Claude", 12), "q", "a")
        assertTrue(LiveConversationMemory.begin("Claude", 0).history.isEmpty())
        assertEquals(2, LiveConversationMemory.begin("Claude", 12).history.size)
    }
}
