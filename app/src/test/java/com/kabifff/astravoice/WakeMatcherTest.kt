package com.kabifff.astravoice

import com.kabifff.astravoice.features.Assistants
import com.kabifff.astravoice.features.WakeMatcher
import com.kabifff.astravoice.features.WakeSensitivity.BALANCED
import com.kabifff.astravoice.features.WakeSensitivity.RELAXED
import com.kabifff.astravoice.features.WakeSensitivity.STRICT
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class WakeMatcherTest {
    private val defaults = (Assistants.all + Assistants.pip).associate { it.id to it.defaultWake }

    /** Exact output of vosk-model-small-en-us-0.15 for four synthetic voices speaking the default phrases. */
    @Test fun matchesWhatVoskReallyHears() {
        val heard = mapOf(
            "hey coffee talk what is the capital of norway" to "CoffeeTalk", "a coffee talk what is the capital of norway" to "CoffeeTalk",
            "hey coffee talk" to "CoffeeTalk", "computer tell me a joke" to "Claude", "hey gemini tell me a joke" to "Gemini",
            "hey g p t tell me a joke" to "ChatGPT", "hey gp t tell me a joke" to "ChatGPT", "hey copilot" to "Copilot", "hey pip what time is it" to "Pip", "hey pit stop listening" to "Pip",
        )
        heard.forEach { (text, id) -> assertEquals(text, id, WakeMatcher.best(text, defaults, BALANCED)?.first) }
        assertEquals("tell me a joke", WakeMatcher.match("hey g p t tell me a joke", "Hey GPT", STRICT)?.remainder)
        assertEquals("what is the capital of norway", WakeMatcher.match("a coffee talk what is the capital of norway", "Hey CoffeeTalk")?.remainder)
    }

    @Test fun ordinarySpeechDoesNotActivate() {
        listOf("i bought a new computer yesterday", "we had coffee and a long talk", "they cloud the issue hey", "the computers are down",
            "computers are useful", "compute the total", "a talk about coffee", "hey", "hey jimmy how are you", "hey there coffee is ready", "", "   ")
            .forEach { assertNull(it, WakeMatcher.best(it, defaults, BALANCED)) }
    }

    @Test fun ignoresCasePunctuationAndSpacing() {
        assertEquals("what time is it", WakeMatcher.match("  HEY,  Coffee-Talk!  What time is it? ", "Hey CoffeeTalk", STRICT)?.remainder)
        assertEquals("", WakeMatcher.match("hey coffeetalk", "Hey Coffee Talk", STRICT)?.remainder)
    }

    @Test fun sensitivityLevelsDiffer() {
        assertNull(WakeMatcher.match("a coffee talk", "Hey CoffeeTalk", STRICT))
        assertNotNull(WakeMatcher.match("a coffee talk", "Hey CoffeeTalk", BALANCED))
        assertNull(WakeMatcher.match("okay so hey gemini", "Hey Gemini", BALANCED))
        assertNotNull(WakeMatcher.match("okay so hey gemini", "Hey Gemini", RELAXED))
    }

    @Test fun customPhrasesWorkInOtherLanguages() {
        assertEquals("hva er klokka", WakeMatcher.match("hei kjære venn hva er klokka", "Hei kjære venn", STRICT)?.remainder)
    }

    @Test fun exactPhraseBeatsNearMiss() {
        val wakes = mapOf("A" to "Hey Nova", "B" to "Hey Nona")
        assertEquals("B", WakeMatcher.best("hey nona hello", wakes, BALANCED)?.first)
    }

    @Test fun findsConfusablePhrases() {
        assertEquals("Gemini", WakeMatcher.conflict("Claude", "hey gemini", defaults, BALANCED))
        assertEquals("CoffeeTalk", WakeMatcher.conflict("Claude", "Hey Coffee Talk please", defaults, BALANCED))
        assertNull(WakeMatcher.conflict("Claude", "Hey Claude", defaults, BALANCED))
        defaults.forEach { (id, wake) -> assertNull(id, WakeMatcher.conflict(id, wake, defaults, BALANCED)) }
    }
}
