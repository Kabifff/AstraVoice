package com.kabifff.astravoice

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class CoffeeTalkProtocolTest {
 @Test fun createsNonStreamingUserRequest() {
  val data = JSONObject(CoffeeTalkProtocol.request("local-model", "Hello"))
  assertEquals("local-model", data.getString("model"))
  assertFalse(data.getBoolean("stream"))
  assertEquals("user", data.getJSONArray("messages").getJSONObject(0).getString("role"))
  assertEquals("Hello", data.getJSONArray("messages").getJSONObject(0).getString("content"))
 }
 @Test fun parsesAnswer() {
  assertEquals("Hello back", CoffeeTalkProtocol.response("{\"message\":{\"role\":\"assistant\",\"content\":\"Hello back\"},\"done\":true}"))
 }
 @Test fun rejectsEmptyModelAndQuestion() {
  assertThrows(IllegalArgumentException::class.java) { CoffeeTalkProtocol.request("", "Hi") }
  assertThrows(IllegalArgumentException::class.java) { CoffeeTalkProtocol.request("model", "") }
 }
 @Test fun rejectsOversizedInput() {
  assertThrows(IllegalArgumentException::class.java) { CoffeeTalkProtocol.request("model", "a".repeat(4001)) }
 }
 @Test fun rejectsEmptyOrErrorResponse() {
  assertThrows(IllegalStateException::class.java) { CoffeeTalkProtocol.response("{\"message\":{\"content\":\"\"}}") }
  assertThrows(IllegalStateException::class.java) { CoffeeTalkProtocol.response("{\"error\":\"unauthorized\"}") }
 }
 @Test fun truncatesSpokenAnswer() {
  val long = "a".repeat(4000)
  assertEquals(3500, CoffeeTalkProtocol.response(JSONObject().put("message", JSONObject().put("content", long)).toString()).length)
 }
}
