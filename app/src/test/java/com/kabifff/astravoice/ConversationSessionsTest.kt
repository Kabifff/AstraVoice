package com.kabifff.astravoice

import com.kabifff.astravoice.features.ConversationSessions
import org.junit.Assert.*
import org.junit.Test

class ConversationSessionsTest {
 @Test fun separatesProviders() {
  val sessions = ConversationSessions()
  sessions.record("Claude", "secret", "reply")
  assertEquals(2, sessions.history("Claude").size)
  assertTrue(sessions.history("Gemini").isEmpty())
 }
 @Test fun boundsHistory() {
  val sessions = ConversationSessions(4)
  repeat(10) { sessions.record("Claude", "q$it", "a$it") }
  assertEquals(4, sessions.history("Claude").size)
  assertEquals("q8", sessions.history("Claude").first().text)
 }
 @Test fun clearsOnlySelectedProvider() {
  val sessions = ConversationSessions()
  sessions.record("Claude", "a", "b")
  sessions.record("Gemini", "c", "d")
  sessions.clear("Claude")
  assertTrue(sessions.history("Claude").isEmpty())
  assertEquals(2, sessions.history("Gemini").size)
  sessions.clear()
  assertTrue(sessions.history("Gemini").isEmpty())
 }
}
