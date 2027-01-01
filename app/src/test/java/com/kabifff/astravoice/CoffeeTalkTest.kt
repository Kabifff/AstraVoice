package com.kabifff.astravoice

import com.kabifff.astravoice.CoffeeTalkProtocol.Model
import com.kabifff.astravoice.features.Turn
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class CoffeeTalkTest {
    private val server = MockWebServer()
    private val base get() = server.url("").toString().trimEnd('/')
    @After fun stop() = server.shutdown()

    private fun answer(body: String, code: Int = 200) = server.enqueue(MockResponse().setResponseCode(code).setBody(body))
    private val status = """{"name":"CoffeeTalk","version":"1"}"""
    private val oneModel = """{"object":"list","data":[{"id":"qwen-4b","name":"Qwen 4B"}]}"""

    @Test fun asksWithHistoryAndKey() {
        answer("""{"message":{"role":"assistant","content":" Blue. "},"done":true}""")
        val reply = CoffeeTalkClient(base, "kp_x").ask("qwen-4b", "Which color?", listOf(Turn("user", "blue"), Turn("assistant", "ok")), "Be brief")
        assertEquals("Blue.", reply)
        val sent = server.takeRequest()
        assertEquals("/api/chat", sent.path)
        assertEquals("Bearer kp_x", sent.getHeader("Authorization"))
        val body = JSONObject(sent.body.readUtf8())
        assertFalse(body.getBoolean("stream"))
        assertEquals(listOf("system", "user", "assistant", "user"), body.getJSONArray("messages").let { m -> (0 until m.length()).map { m.getJSONObject(it).getString("role") } })
    }
    @Test fun worksWithoutKeyOnThePhone() {
        answer("""{"models":[{"name":"qwen-4b","model":"qwen-4b"}]}""")
        assertEquals(listOf(Model("qwen-4b", "qwen-4b")), CoffeeTalkClient(base, null).models())
        val sent = server.takeRequest()
        assertEquals("/api/tags", sent.path)
        assertNull(sent.getHeader("Authorization"))
    }
    @Test fun picksTheOnlyInstalledModel() {
        answer(oneModel); answer("""{"message":{"content":"Hi"}}""")
        assertEquals("Hi", CoffeeTalkClient(base, "k").ask("", "Hello"))
        server.takeRequest()
        assertEquals("qwen-4b", JSONObject(server.takeRequest().body.readUtf8()).getString("model"))
    }
    @Test fun missingModelIsExplained() {
        answer("""{"error":"model 'Ornith' not found"}""", 404)
        val message = assertThrows(IllegalStateException::class.java) { CoffeeTalkClient(base, "k").ask("Ornith", "Hi") }.message!!
        assertTrue(message, message.contains("isn't installed on this phone"))
    }
    @Test fun neverFollowsRedirectsWithTheKey() {
        val other = MockWebServer().apply { start() }
        server.enqueue(MockResponse().setResponseCode(307).setHeader("Location", other.url("/api/chat")))
        assertThrows(IllegalStateException::class.java) { CoffeeTalkClient(base, "k").ask("m", "Hi") }
        assertEquals(0, other.requestCount)
        other.shutdown()
    }
    @Test fun checkReportsEachState() {
        answer(status); answer(oneModel)
        assertTrue(CoffeeTalkClient(base, "k").check("Qwen 4B").ok)
        answer(status); answer(oneModel)
        CoffeeTalkClient(base, "k").check("Ornith").let { assertFalse(it.ok); assertEquals(1, it.models.size); assertTrue(it.message.contains("Ornith")) }
        answer(status); answer("""{"data":[]}""")
        assertTrue(CoffeeTalkClient(base, "k").check("").message.contains("No models are installed on this phone"))
        answer("""{"name":"Other"}""")
        assertTrue(CoffeeTalkClient(base, "k").check("").message.contains("isn't CoffeeTalk"))
        answer(status); answer("""{"error":{"message":"bad"}}""", 401)
        assertTrue(CoffeeTalkClient(base, "k").check("").message.contains("API key"))
    }
    /** A real server answers 403 when a "Models only" key is sent to /api/status. */
    @Test fun checkDoesNotSendTheKeyBeforeKnowingTheServer() {
        answer(status); answer(oneModel)
        assertTrue(CoffeeTalkClient(base, "kp_x").check("").ok)
        assertNull(server.takeRequest().getHeader("Authorization"))
        assertEquals("Bearer kp_x", server.takeRequest().getHeader("Authorization"))
    }
    @Test(timeout = 10_000) fun cancellingEndsAWaitingRequestAtOnce() {
        server.enqueue(MockResponse().setSocketPolicy(okhttp3.mockwebserver.SocketPolicy.NO_RESPONSE))
        val token = Cancellation(); val address = base
        Thread { server.takeRequest(); token.cancel() }.start()
        assertThrows(IllegalStateException::class.java) { token.use { CoffeeTalkClient(address, null).ask("m", "Hi") } }
        assertTrue(token.cancelled)
        assertThrows("nothing new may start", IllegalStateException::class.java) { token.use { CoffeeTalkClient(address, null).models() } }
    }
    @Test fun stoppedServerIsExplained() {
        val closed = base; server.shutdown()
        assertTrue(CoffeeTalkClient(closed, null).check("").message.contains("isn't running on this phone"))
    }
    @Test fun oversizedReplyIsRefused() {
        answer("x".repeat(1_000_001))
        assertThrows(IllegalStateException::class.java) { CoffeeTalkClient(base, "k").models() }
    }
    @Test fun errorsAndEmptyAnswersAreNotReplies() {
        assertThrows(IllegalStateException::class.java) { CoffeeTalkProtocol.response("""{"message":{"content":""}}""") }
        assertThrows(IllegalStateException::class.java) { CoffeeTalkProtocol.response("""{"error":"unauthorized"}""") }
        assertThrows(IllegalArgumentException::class.java) { CoffeeTalkProtocol.request("m", "a".repeat(4001)) }
        assertThrows(IllegalArgumentException::class.java) { CoffeeTalkProtocol.request("", "Hi") }
    }
    @Test fun remoteAddressMustBeSecureAndPlain() {
        assertEquals("https://coffeetalk.tail1.ts.net", CoffeeTalkProtocol.remoteAddress(" CoffeeTalk.tail1.ts.net/ "))
        assertEquals("https://pc.example:8443", CoffeeTalkProtocol.remoteAddress("https://pc.example:8443"))
        listOf("http://192.168.1.20:11500", "", "https://user@host", "https://host/path", "https://host?x=1", "ftp://host").forEach {
            assertThrows(it, IllegalArgumentException::class.java) { CoffeeTalkProtocol.remoteAddress(it) }
        }
    }

    /** Runs against a real CoffeeTalk server when ASTRAVOICE_COFFEETALK_URL points at one. */
    @Test fun realServer() {
        val url = System.getenv("ASTRAVOICE_COFFEETALK_URL"); assumeTrue(url != null)
        val client = CoffeeTalkClient(url!!, System.getenv("ASTRAVOICE_COFFEETALK_KEY"))
        val check = client.check("")
        println("LIVE check: $check")
        val missing = runCatching { client.ask("Ornith-1.5-9B Q8_0", "Hi") }.exceptionOrNull()?.message
        println("LIVE missing model: $missing")
        assertTrue(missing!!.contains("isn't installed"))
        check.models.lastOrNull()?.let { model ->
            val answer = client.ask(model.id, "Which color did I say? Answer in one word.", listOf(Turn("user", "My favorite color is blue."), Turn("assistant", "Noted.")), "You are brief.")
            println("LIVE answer from ${model.name}: $answer")
            assertTrue(answer, answer.contains("blue", true))
        }
    }
}
