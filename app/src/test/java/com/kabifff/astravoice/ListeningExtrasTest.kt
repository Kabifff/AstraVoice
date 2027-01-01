package com.kabifff.astravoice

import com.kabifff.astravoice.features.CommandRouter.route
import com.kabifff.astravoice.features.PipCommand
import com.kabifff.astravoice.features.ReplyMode
import com.kabifff.astravoice.features.SpeechGate
import com.kabifff.astravoice.features.WakeMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

class ListeningExtrasTest {
    private fun chunk(id: Int) = byteArrayOf(id.toByte())
    private fun ids(list: List<ByteArray>) = list.map { it[0].toInt() }

    @Test fun gateSkipsSilenceAndKeepsTheFirstSyllable() {
        val gate = SpeechGate()
        repeat(40) { assertTrue(gate.pass(chunk(it), 30.0).isEmpty()) }
        assertEquals("the moment before speech comes first", listOf(35, 36, 37, 38, 39, 50), ids(gate.pass(chunk(50), 2000.0)))
        val after = (0 until 20).count { gate.pass(chunk(1), 30.0).isNotEmpty() }
        assertEquals("stays open long enough to hear the sentence end", 14, after)
        assertFalse(gate.open)
    }
    @Test fun gateAdaptsToASteadyNoise() {
        val gate = SpeechGate()
        repeat(2_000) { gate.pass(chunk(0), 900.0) }
        assertTrue("a fan alone stops counting as speech", gate.pass(chunk(1), 900.0).isEmpty())
        assertFalse("speech over the fan still gets through", gate.pass(chunk(2), 4_000.0).isEmpty())
    }
    @Test fun onlyACompleteStopCommandInterrupts() {
        listOf("hey pip stop", "the moon is far away hey pip stop", "rain is water hey pit stop", "hey pip be quiet", "so hey pip that's enough").forEach { assertTrue(it, WakeMatcher.interrupts(it, "Hey Pip")) }
        listOf("", "stop", "please stop", "hey pip", "hey pip stop the car", "the bus will stop", "you can stop hey pip and", "pip stop").forEach { assertFalse(it, WakeMatcher.interrupts(it, "Hey Pip")) }
    }
    @Test fun replyModes() {
        assertEquals(PipCommand.Speak(ReplyMode.WHISPER), route("whisper mode"))
        assertEquals(PipCommand.Speak(ReplyMode.SILENT), route("text only"))
        assertEquals(PipCommand.Speak(ReplyMode.NORMAL), route("speak normally"))
        assertFalse(ReplyMode.HEADPHONES.speaks(false)); assertTrue(ReplyMode.HEADPHONES.speaks(true))
        assertFalse(ReplyMode.SILENT.speaks(true)); assertTrue(ReplyMode.NORMAL.speaks(false))
    }

    @Test fun updateOnlyAcceptsOurReleases() {
        val ok = "https://github.com/Kabifff/AstraVoice/releases/download/v1/a.apk"
        assertTrue(UpdateManager.isOurs(ok))
        listOf("http://github.com/Kabifff/AstraVoice/releases/download/v1/a.apk", "https://github.com.evil.io/Kabifff/AstraVoice/releases/download/a.apk", "https://github.com/Other/AstraVoice/releases/download/a.apk",
            "https://x@github.com/Kabifff/AstraVoice/releases/download/a.apk", "https://github.com/Kabifff/AstraVoice/releases/download/../../../Other/a.apk", "", "nonsense").forEach { assertFalse(it, UpdateManager.isOurs(it)) }
        val sum = "a".repeat(64)
        val body = """{"tag_name":"v0.4.0","assets":[{"name":"notes.txt","browser_download_url":"x"},{"name":"a.apk","browser_download_url":"$ok","digest":"sha256:$sum"}]}"""
        assertEquals(UpdateManager.Release("v0.4.0", ok, sum), UpdateManager.parse(body))
        assertEquals(null, UpdateManager.parse("""{"tag_name":"v1","assets":[]}"""))
    }
    @Test fun comparesVersions() {
        fun newer(a: String, b: String) = UpdateManager.isNewer(a, b)
        assertTrue(newer("v0.10.0-alpha", "0.9.1")); assertTrue(newer("v1.0", "0.9.9")); assertTrue(newer("v0.3.0", "0.3.0-alpha"))
        listOf("v0.3.0-alpha" to "0.3.0-alpha", "0.3" to "0.3.0", "v0.2.9" to "0.3.0-alpha", "v0.3.0-alpha" to "0.3.0", "junk" to "0.1").forEach { (a, b) -> assertFalse("$a $b", newer(a, b)) }
    }

    /** Filters recordings for an outside recognizer to check, when ASTRAVOICE_WAVS names a folder of 16 kHz files. */
    @Test fun filterRecordings() {
        val folder = System.getenv("ASTRAVOICE_WAVS")?.let(::File); assumeTrue(folder != null)
        File(folder, "gated").mkdirs()
        folder!!.listFiles { f -> f.name.endsWith(".wav") }!!.forEach { file ->
            val audio = file.readBytes().drop(44).toByteArray(); val gate = SpeechGate()
            val kept = audio.toList().chunked(4096).flatMap { part -> val bytes = part.toByteArray(); gate.pass(bytes, Microphone.loudness(bytes, bytes.size)) }
            File(folder, "gated/${file.nameWithoutExtension}.raw").outputStream().use { out -> kept.forEach(out::write) }
        }
    }
}
