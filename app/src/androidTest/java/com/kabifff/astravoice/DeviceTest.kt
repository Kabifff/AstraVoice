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
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import com.kabifff.astravoice.features.Assistants
import com.kabifff.astravoice.features.WakeMatcher
import com.kabifff.astravoice.features.WakeSensitivity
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
import java.util.concurrent.CountDownLatch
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
        listOf("Home", "Assistants", "Conversations", "Settings").forEach { tab ->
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

    /** Speaks each default phrase with the phone's own voice and recognizes it with the real offline model. */
    @Test fun recognizesSpokenWakePhrases() {
        val folder = installModel()
        val ready = CountDownLatch(1); var status = TextToSpeech.ERROR
        lateinit var tts: TextToSpeech
        InstrumentationRegistry.getInstrumentation().runOnMainSync { tts = TextToSpeech(context) { status = it; ready.countDown() } }
        assumeTrue("no text-to-speech on this device", ready.await(30, TimeUnit.SECONDS) && status == TextToSpeech.SUCCESS)
        val wakes = VoiceSettings.wakes(context)
        val report = StringBuilder(); var right = 0
        Model(folder.absolutePath).use { model ->
            wakes.forEach { (id, wake) ->
                val file = File(context.cacheDir, "phrase.wav")
                val done = CountDownLatch(1); var spoken = false
                tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(u: String?) = Unit
                    override fun onDone(u: String?) { spoken = true; done.countDown() }
                    @Suppress("OVERRIDE_DEPRECATION") override fun onError(u: String?) = done.countDown()
                })
                tts.synthesizeToFile("$wake, tell me about the moon.", Bundle(), file, "u")
                assumeTrue("no voice installed", done.await(60, TimeUnit.SECONDS) && spoken)
                val wav = file.readBytes()
                val rate = (0..3).sumOf { (wav[24 + it].toInt() and 255) shl (8 * it) }
                val heard = Recognizer(model, rate.toFloat()).use { r -> r.acceptWaveForm(wav.copyOfRange(44, wav.size), wav.size - 44); JSONObject(r.finalResult).optString("text") }
                val match = WakeMatcher.best(heard, wakes, WakeSensitivity.BALANCED)
                if (match?.first == id) right++
                report.append("$id: \"$heard\" -> ${match?.first}\n")
            }
        }
        tts.shutdown()
        InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")?.let { File(it).mkdirs(); File(it, "recognition.txt").writeText(report.toString()) }
        Log.i("DeviceTest", report.toString())
        assertTrue("Too few phrases recognized:\n$report", right >= wakes.size - 1)
    }
}
