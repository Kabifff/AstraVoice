package com.kabifff.astravoice

import android.Manifest
import android.content.Context
import android.graphics.Bitmap
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import com.kabifff.astravoice.features.Assistants
import com.kabifff.astravoice.features.Limits
import com.kabifff.astravoice.features.WakeMatcher
import com.kabifff.astravoice.features.WakeSensitivity
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.vosk.Model
import org.vosk.Recognizer
import java.io.File
import java.net.InetAddress
import java.util.concurrent.CountDownLatch
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/** Checks that need real Android: the keystore, the foreground service, the native recognizer and the screens. */
@RunWith(AndroidJUnit4::class)
class DeviceTest {
    @get:Rule(order = 0) val permissions: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS)
    @get:Rule(order = 1) val app = createAndroidComposeRule<MainActivity>()
    private val context: Context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @After fun stop() { ListeningService.stop(context); waitFor("service to stop") { !VoiceDiagnostics.snapshot.value.running } }

    private fun waitFor(what: String, seconds: Int = 30, done: () -> Boolean) {
        val end = SystemClock.elapsedRealtime() + seconds * 1000
        while (!done()) { assertTrue("Timed out waiting for $what: ${VoiceDiagnostics.snapshot.value}", SystemClock.elapsedRealtime() < end); Thread.sleep(50) }
    }

    private fun screenshot(name: String) {
        app.waitForIdle(); Thread.sleep(400)
        val folder = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir") ?: return
        val image = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
        File(folder).mkdirs()
        File(folder, "$name.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** The real model, pushed by CI. Read through the shell because apps can't open that folder. */
    private fun installModel(): File {
        val target = File(context.filesDir, "vosk-model")
        if (!ModelInstall.isComplete(target)) {
            val pipe = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand("cat /data/local/tmp/model.zip")
            runCatching { ModelInstall.importZip(context.filesDir, ParcelFileDescriptor.AutoCloseInputStream(pipe)) }.onFailure { Log.w("DeviceTest", "no model", it) }
        }
        assumeTrue("speech model was not pushed", ModelInstall.isComplete(target))
        return target
    }

    @Test fun everyTabOpens() {
        listOf("Home", "Assistants", "Roundtable", "Chats", "Settings").forEach { tab ->
            app.onAllNodesWithText(tab)[0].performClick()
            screenshot("tab-$tab")
        }
        app.onNodeWithText("Wake sensitivity").assertExists()
        app.onNodeWithText("OLED Black").performScrollTo().performClick()
        screenshot("theme-oled")
        assertEquals("OLED Black", VoiceSettings.prefs(context).getString("theme", null))
        app.onNodeWithText("Cosmic").performScrollTo().performClick()
    }

    @Test fun keysAreEncryptedAndRemovable() {
        val vault = SecureKeys(context)
        vault.put("Test", "kp_secret_value")
        assertEquals("kp_secret_value", SecureKeys(context).get("Test"))
        assertFalse(context.getSharedPreferences("secrets", Context.MODE_PRIVATE).getString("Test", "")!!.contains("secret"))
        vault.put("Test", "")
        assertNull(vault.get("Test"))
    }

    @Test fun listeningStartsStopsAndRestarts() {
        installModel()
        repeat(2) { round ->
            ListeningService.start(context)
            waitFor("listening, round $round", 60) { VoiceDiagnostics.snapshot.value.let { it.running && it.source.isNotBlank() && it.state.startsWith("Listening") } }
            if (round == 0) { app.onAllNodesWithText("Home")[0].performClick(); screenshot("listening") }
            ListeningService.stop(context)
            waitFor("stop, round $round") { !VoiceDiagnostics.snapshot.value.running }
            assertEquals("", VoiceDiagnostics.snapshot.value.error)
        }
    }

    @Test fun speakerAlwaysReportsBack() {
        lateinit var speaker: Speaker
        InstrumentationRegistry.getInstrumentation().runOnMainSync { speaker = Speaker(context) }
        listOf("", "Hello from Pip.").forEach { text ->
            val done = CountDownLatch(1)
            speaker.speak(text) { done.countDown() }
            assertTrue("never finished: '$text'", done.await(60, TimeUnit.SECONDS))
        }
        val cut = CountDownLatch(1)
        speaker.speak("This is a long sentence. ".repeat(40)) { cut.countDown() }
        Thread.sleep(500)
        speaker.stop()
        assertTrue("stopping never reported back", cut.await(5, TimeUnit.SECONDS))
        speaker.shutdown()
    }

    /** Android's own voice, or a skipped test where the device has none. */
    private fun withVoice(use: (say: (String) -> ShortArray) -> Unit) {
        val ready = CountDownLatch(1); var status = TextToSpeech.ERROR
        lateinit var tts: TextToSpeech
        InstrumentationRegistry.getInstrumentation().runOnMainSync { tts = TextToSpeech(context) { status = it; ready.countDown() } }
        assumeTrue("no text-to-speech on this device", ready.await(30, TimeUnit.SECONDS) && status == TextToSpeech.SUCCESS)
        try {
            use { text ->
                val file = File(context.cacheDir, "phrase.wav")
                val done = CountDownLatch(1); var spoken = false
                tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(u: String?) = Unit
                    override fun onDone(u: String?) { spoken = true; done.countDown() }
                    @Suppress("OVERRIDE_DEPRECATION") override fun onError(u: String?) = done.countDown()
                })
                tts.synthesizeToFile(text, Bundle(), file, "u")
                assumeTrue("no voice installed", done.await(60, TimeUnit.SECONDS) && spoken)
                to16k(file.readBytes())
            }
        } finally { tts.shutdown() }
    }

    private fun to16k(wav: ByteArray): ShortArray {
        val rate = (0..3).sumOf { (wav[24 + it].toInt() and 255) shl (8 * it) }
        val source = ShortArray((wav.size - 44) / 2) { i -> ((wav[45 + 2 * i].toInt() shl 8) or (wav[44 + 2 * i].toInt() and 255)).toShort() }
        return ShortArray((source.size.toLong() * 16_000 / rate).toInt()) { i ->
            val at = i.toDouble() * rate / 16_000; val left = at.toInt().coerceAtMost(source.size - 1); val right = (left + 1).coerceAtMost(source.size - 1)
            (source[left] + (source[right] - source[left]) * (at - left)).toInt().toShort()
        }
    }

    private fun evidence(name: String, text: String) {
        Log.i("DeviceTest", text)
        InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")?.let { File(it).mkdirs(); File(it, name).writeText(text) }
    }

    /** Speaks each default phrase with the phone's own voice and recognizes it with the real offline model. */
    @Test fun recognizesSpokenWakePhrases() = withVoice { say ->
        val folder = installModel()
        val wakes = VoiceSettings.wakes(context)
        val report = StringBuilder(); var right = 0
        Model(folder.absolutePath).use { model ->
            wakes.forEach { (id, wake) ->
                val audio = say("$wake, tell me about the moon.")
                val heard = Recognizer(model, 16_000f).use { r -> r.acceptWaveForm(audio, audio.size); JSONObject(r.finalResult).optString("text") }
                val match = WakeMatcher.best(heard, wakes, WakeSensitivity.BALANCED)
                if (match?.first == id) right++
                report.append("$id: \"$heard\" -> ${match?.first}\n")
            }
        }
        evidence("recognition.txt", report.toString())
        assertTrue("Too few phrases recognized:\n$report", right >= wakes.size - 1)
    }

    /** Stands in for CoffeeTalk on this phone, at its real address. */
    private fun withCoffeeTalk(use: () -> Unit) {
        val config = CoffeeTalkConfig(context); config.direct = true; config.remote = false; config.setModel("")
        val server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val body = request.body.readUtf8()
                return when {
                    request.path == "/api/status" -> MockResponse().setBody("""{"name":"CoffeeTalk"}""")
                    request.path == "/api/tags" -> MockResponse().setBody("""{"models":[{"name":"tiny","model":"tiny"}]}""")
                    "weather" in body.substringAfterLast("content") -> MockResponse().setResponseCode(502).setBody("""{"error":"out of memory"}""")
                    else -> MockResponse().setBody("""{"message":{"role":"assistant","content":"The moon is made of rock."},"done":true}""")
                }
            }
        }
        server.start(InetAddress.getByName("127.0.0.1"), 11_500)
        try { use() } finally { server.shutdown(); config.direct = false; SavedConversations.deleteAll(context) }
    }

    /** The whole loop with real parts: spoken audio, offline recognition, a request, a spoken reply, listening again. */
    @Test fun answersByVoiceAndRecoversFromFailure() = withVoice { say ->
        installModel()
        val clips = listOf("Hey CoffeeTalk, tell me about the moon.", "Hey CoffeeTalk, tell me about the weather.", "Hey CoffeeTalk, tell me about the moon.", "Hey Pip, stop listening.").map(say)
        val queue = LinkedBlockingQueue<ShortArray>()
        val original = ListeningService.input
        withCoffeeTalk {
            ListeningService.input = { running -> AudioInput { events ->
                events.opened("Test audio")
                while (running()) {
                    val clip = queue.poll() ?: ShortArray(1600)
                    (clip + if (clip.size > 1600) ShortArray(24_000) else ShortArray(0)).toList().chunked(1600).forEach { part ->
                        if (!running()) return@AudioInput
                        val bytes = ByteArray(part.size * 2) { i -> (part[i / 2].toInt() shr (8 * (i % 2))).toByte() }
                        events.level(Microphone.level(bytes, bytes.size), false)
                        events.audio(bytes, bytes.size)
                        Thread.sleep(20)
                    }
                }
            } }
            try {
                val log = StringBuilder()
                ListeningService.start(context)
                waitFor("listening", 60) { VoiceDiagnostics.snapshot.value.state.startsWith("Listening") }
                listOf("The moon is made of rock.", "out of memory", "The moon is made of rock.").forEachIndexed { i, expected ->
                    VoiceDiagnostics.update { it.copy(reply = "", words = "") }
                    queue.add(clips[i])
                    waitFor("reply $i", 60) { expected in VoiceDiagnostics.snapshot.value.reply }
                    log.append("heard \"${VoiceDiagnostics.snapshot.value.words}\" -> said \"${VoiceDiagnostics.snapshot.value.reply}\"\n")
                    waitFor("listening again after reply $i", 60) { VoiceDiagnostics.snapshot.value.state.startsWith("Listening") }
                    if (i == 0) { app.onAllNodesWithText("Home")[0].performClick(); screenshot("voice-reply") }
                }
                evidence("voice-loop.txt", log.toString())
                assertEquals("the failed question must not be remembered", 4, LiveConversationMemory.sessions.history("CoffeeTalk").size)
                queue.add(clips[3])
                waitFor("Pip to stop listening", 30) { !VoiceDiagnostics.snapshot.value.running }
            } finally { ListeningService.input = original }
        }
    }

    /** Limits and private mode must hold for every way of asking. */
    @Test fun limitsAndPrivateModeBlockRequests() = withCoffeeTalk {
        val prefs = VoiceSettings.prefs(context); val vault = SecureKeys(context)
        prefs.edit().putString("model_Claude", "test-model").apply(); vault.put("Claude", "not-a-key")
        try {
            VoiceSettings.setPrivateOnly(context, true)
            assertFalse(Answers.isReady(context, "Claude"))
            assertTrue(runCatching { Answers.ask(context, "Claude", "hello") }.exceptionOrNull()!!.message!!.contains("Private mode"))
            assertTrue(runCatching { Answers.once(context, "Claude", "hello", "") }.exceptionOrNull()!!.message!!.contains("Private mode"))
            assertEquals("The moon is made of rock.", Answers.ask(context, Assistants.COFFEETALK, "the moon"))
            VoiceSettings.setPrivateOnly(context, false)
            Usage.reset(context); Usage.begin(context, "Claude"); Usage.setLimits(context, Limits(requests = 1))
            assertTrue(runCatching { Answers.ask(context, "Claude", "hello") }.exceptionOrNull()!!.message!!.contains("limit of 1"))
            assertEquals("a refused question isn't counted", 1, Usage.load(context).uses.getValue("Claude").requests)
            assertEquals("The moon is made of rock.", Answers.ask(context, Assistants.COFFEETALK, "the moon"))
        } finally {
            VoiceSettings.setPrivateOnly(context, false); Usage.setLimits(context, Limits()); Usage.reset(context)
            vault.put("Claude", ""); prefs.edit().remove("model_Claude").apply()
        }
    }

    @Test fun roundtableAnswersAndHistoryIsEncrypted() = withCoffeeTalk {
        VoiceSettings.setSavesHistory(context, true); VoiceSettings.setIncognito(context, false)
        try {
            app.onAllNodesWithText("Roundtable")[0].performClick()
            app.onNodeWithText("Question").performTextInput("What is the moon?")
            app.onNodeWithText("Ask CoffeeTalk").performScrollTo().performClick()
            app.waitUntil(20_000) { app.onAllNodesWithText("The moon is made of rock.").fetchSemanticsNodes().isNotEmpty() }
            screenshot("roundtable")
            waitFor("the conversation to be saved") { SavedConversations.store(context).load().chats.size == 1 }
            File(context.filesDir, "history").listFiles()!!.forEach { assertFalse(String(it.readBytes(), Charsets.ISO_8859_1).contains("moon")) }
            app.onAllNodesWithText("Chats")[0].performClick()
            app.waitUntil(10_000) { app.onAllNodesWithText("What is the moon?").fetchSemanticsNodes().isNotEmpty() }
            app.onNodeWithText("What is the moon?").performScrollTo()
            screenshot("saved-chat")
            SavedConversations.setIncognito(context, true)
            Answers.ask(context, Assistants.COFFEETALK, "A private question")
            assertEquals("incognito must not save", 1, SavedConversations.store(context).load().chats.single().turns.size / 2)
            SavedConversations.deleteAll(context)
            assertFalse(File(context.filesDir, "history").exists())
        } finally { SavedConversations.setIncognito(context, false); VoiceSettings.setSavesHistory(context, false) }
    }
}
