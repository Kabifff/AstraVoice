package com.kabifff.astravoice

import com.kabifff.astravoice.features.Tokens
import com.kabifff.astravoice.features.Turn
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class AiProtocolTest {
    private val history = listOf(Turn("user", "My color is blue"), Turn("assistant", "Noted"))
    private fun call(provider: String) = AiProtocol.request(AiRequest(provider, "model-1.5", "k3y", "Which color?", history, "Be brief", 900))
    private fun JSONArray.roles() = (0 until length()).map { getJSONObject(it).getString("role") }

    @Test fun claudeUsesSeparateRoles() {
        val call = call("Claude"); val body = JSONObject(call.body!!)
        assertEquals("https://api.anthropic.com/v1/messages", call.url)
        assertEquals("k3y", call.headers["x-api-key"])
        assertEquals("Be brief", body.getString("system"))
        assertEquals(900, body.getInt("max_tokens"))
        assertEquals(listOf("user", "assistant", "user"), body.getJSONArray("messages").roles())
        assertEquals("Which color?", body.getJSONArray("messages").getJSONObject(2).getString("content"))
    }
    @Test fun chatGptUsesSeparateRolesAndIsNotStored() {
        val body = JSONObject(call("ChatGPT").body!!)
        assertEquals("Be brief", body.getString("instructions"))
        assertEquals(900, body.getInt("max_output_tokens"))
        assertFalse(body.getBoolean("store"))
        assertEquals(listOf("user", "assistant", "user"), body.getJSONArray("input").roles())
    }
    @Test fun geminiCallsItsOwnRoleModel() {
        val call = call("Gemini"); val body = JSONObject(call.body!!)
        assertEquals(listOf("user", "model", "user"), body.getJSONArray("contents").roles())
        assertEquals("Be brief", body.getJSONObject("systemInstruction").getJSONArray("parts").getJSONObject(0).getString("text"))
        assertEquals(900, body.getJSONObject("generationConfig").getInt("maxOutputTokens"))
        assertFalse("key must not be in the address", call.url.contains("k3y"))
    }
    @Test fun keyNeverAppearsInBodyOrDescription() {
        listOf("Claude", "ChatGPT", "Gemini").forEach { assertFalse(call(it).body!!.contains("k3y")) }
        assertFalse(AiRequest("Claude", "m", "k3y", "q").toString().contains("k3y"))
    }
    @Test fun rejectsModelIdsThatCouldChangeTheAddress() {
        listOf("../x", "a/b", "a?b", "", "a b").forEach { id ->
            assertThrows(id, IllegalArgumentException::class.java) { AiProtocol.request(AiRequest("Gemini", id, "k", "q")) }
        }
    }
    @Test fun readsAnswersAndSkipsReasoning() {
        assertEquals("Blue.", AiProtocol.response("Claude", """{"content":[{"type":"thinking","thinking":"hm"},{"type":"text","text":"Blue."}],"stop_reason":"end_turn"}"""))
        assertEquals("Blue.", AiProtocol.response("ChatGPT", """{"output":[{"type":"reasoning","summary":[]},{"type":"message","content":[{"type":"output_text","text":"Blue."}]}]}"""))
        assertEquals("Blue it is.", AiProtocol.response("Gemini", """{"candidates":[{"content":{"parts":[{"text":"hm","thought":true},{"text":"Blue "},{"text":"it is."}]},"finishReason":"STOP"}]}"""))
    }
    @Test fun emptyRepliesAreErrorsNotAnswers() {
        fun reason(provider: String, body: String) = assertThrows(IllegalStateException::class.java) { AiProtocol.response(provider, body) }.message!!
        assertTrue(reason("Claude", """{"content":[],"stop_reason":"refusal"}""").contains("declined"))
        assertTrue(reason("ChatGPT", """{"output":[],"incomplete_details":{"reason":"max_output_tokens"}}""").contains("reply limit"))
        assertTrue(reason("Gemini", """{"candidates":[{"finishReason":"MAX_TOKENS"}]}""").contains("reply limit"))
        assertTrue(reason("Gemini", """{"promptFeedback":{"blockReason":"SAFETY"}}""").contains("declined"))
        assertTrue(reason("ChatGPT", """{"output":[],"incomplete_details":null}""").contains("empty"))
    }
    @Test fun explainsFailures() {
        assertTrue(AiProtocol.failure("Claude", 401, "").contains("API key"))
        assertTrue(AiProtocol.failure("Gemini", 400, """{"error":{"message":"API key not valid."}}""").contains("didn't accept the API key"))
        assertTrue(AiProtocol.failure("ChatGPT", 429, """{"error":{"message":"You exceeded your quota"}}""").contains("quota"))
        assertTrue(AiProtocol.failure("Claude", 404, "<html>").contains("model"))
    }
    @Test fun retriesOnlyWhenItCanHelp() {
        assertEquals(1_500L, AiProtocol.retryAfter(529, null))
        assertEquals(3_000L, AiProtocol.retryAfter(429, 3))
        assertNull(AiProtocol.retryAfter(429, 3600))
        assertNull(AiProtocol.retryAfter(401, null))
    }
    @Test fun listsOnlyChatModels() {
        assertEquals(listOf("gpt-x"), AiProtocol.models("ChatGPT", """{"data":[{"id":"gpt-x"},{"id":"text-embedding-3"},{"id":"whisper-1"}]}""").map { it.id })
        assertEquals(listOf(AiProtocol.Model("gemini-x", "Gemini X")), AiProtocol.models("Gemini",
            """{"models":[{"name":"models/gemini-x","displayName":"Gemini X","supportedGenerationMethods":["generateContent"]},{"name":"models/other","supportedGenerationMethods":["countTokens"]}]}"""))
        assertEquals("Claude X", AiProtocol.models("Claude", """{"data":[{"id":"claude-x","display_name":"Claude X"}]}""").single().name)
    }

    @Test fun readsReportedTokensAndNeverInventsThem() {
        assertEquals(Tokens(15, 20), AiProtocol.tokens("Claude", """{"usage":{"input_tokens":10,"cache_read_input_tokens":5,"output_tokens":20}}"""))
        assertEquals(Tokens(10, 20), AiProtocol.tokens("ChatGPT", """{"usage":{"input_tokens":10,"output_tokens":20}}"""))
        assertEquals(Tokens(10, 27), AiProtocol.tokens("Gemini", """{"usageMetadata":{"promptTokenCount":10,"candidatesTokenCount":20,"thoughtsTokenCount":7}}"""))
        assertEquals(Tokens(10, 7), AiProtocol.tokens("Gemini", """{"usageMetadata":{"promptTokenCount":10,"thoughtsTokenCount":7}}"""))
        assertEquals(Tokens(10, null), AiProtocol.tokens("Gemini", """{"usageMetadata":{"promptTokenCount":10}}"""))
        assertNull(AiProtocol.tokens("Claude", "{}"))
    }
}
