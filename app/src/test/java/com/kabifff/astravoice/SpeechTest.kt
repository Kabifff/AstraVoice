package com.kabifff.astravoice

import com.kabifff.astravoice.features.SpeechText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeechTest {
    @Test fun removesMarkup() {
        assertEquals("Title\nBold and plain, see docs.\nfirst", SpeechText.clean("## Title\n**Bold** and *plain*, see [docs](https://x.y).\n- first"))
        assertEquals("2 * 3 is 6", SpeechText.clean("2 * 3 is 6"))
        assertTrue(SpeechText.clean("Try ```val x = 1``` now").contains("Code is shown on screen"))
    }
    @Test fun splitsLongRepliesAtSentencesWithoutLoss() {
        val text = (1..300).joinToString(" ") { "This is sentence number $it." }
        val parts = SpeechText.parts(text)
        assertTrue(parts.size > 1 && parts.all { it.length <= 3000 })
        assertEquals(text, parts.joinToString(" "))
        assertTrue(parts.dropLast(1).all { it.endsWith(".") })
    }
    @Test fun handlesTextWithoutBreaks() {
        assertEquals(7000, SpeechText.parts("a".repeat(7000)).sumOf { it.length })
        assertTrue(SpeechText.parts("  ").isEmpty())
    }
    @Test fun microphoneLevelAndBackoff() {
        assertEquals(0, Microphone.level(ByteArray(100), 100))
        assertEquals(0, Microphone.level(ByteArray(1), 1))
        assertEquals(100, Microphone.level(ByteArray(100) { if (it % 2 == 1) 0x7f else 0 }, 100))
        assertEquals(listOf(500L, 1000L, 2000L, 4000L, 8000L, 8000L), listOf(0, 1, 2, 3, 4, 99).map(Microphone::retryDelay))
    }
}
