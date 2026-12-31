package com.kabifff.astravoice

import org.junit.Assert.*
import org.junit.Test

class LiveConversationMemoryTest {
 @Test fun contextIsProviderSpecific() {
  LiveConversationMemory.sessions.clear()
  LiveConversationMemory.record("Claude", "My color is blue", "Noted")
  assertTrue(LiveConversationMemory.prompt("Claude", "Recall it").contains("blue"))
  assertFalse(LiveConversationMemory.prompt("Gemini", "Recall it").contains("blue"))
  LiveConversationMemory.sessions.clear()
 }
 @Test fun clearRemovesPriorContext() {
  LiveConversationMemory.sessions.clear()
  LiveConversationMemory.record("CoffeeTalk", "private phrase", "ack")
  LiveConversationMemory.sessions.clear("CoffeeTalk")
  assertEquals("new question", LiveConversationMemory.prompt("CoffeeTalk", "new question"))
 }
 @Test fun promptIsBounded() {
  LiveConversationMemory.sessions.clear()
  LiveConversationMemory.record("ChatGPT", "a".repeat(4000), "b".repeat(4000))
  assertTrue(LiveConversationMemory.prompt("ChatGPT", "c".repeat(4000)).length <= 4000)
  LiveConversationMemory.sessions.clear()
 }
}
