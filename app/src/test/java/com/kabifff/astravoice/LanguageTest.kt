package com.kabifff.astravoice

import com.kabifff.astravoice.features.CommandRouter
import com.kabifff.astravoice.features.Language
import com.kabifff.astravoice.features.PipCommand
import com.kabifff.astravoice.features.PipCommand.Ask
import com.kabifff.astravoice.features.PipCommand.AskEveryone
import com.kabifff.astravoice.features.ReplyMode
import com.kabifff.astravoice.features.WakeMatcher
import com.kabifff.astravoice.features.WakeSensitivity.BALANCED
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.security.MessageDigest

class LanguageTest {
    @get:Rule val temp = TemporaryFolder()
    private val spanish = Language.SPANISH.wakes
    private fun route(text: String, last: String? = null) = CommandRouter.route(text, last, Language.SPANISH)

    /** Exact output of vosk-model-small-es-0.42 for four synthetic voices. */
    @Test fun spanishPhrasesMatchWhatVoskHears() {
        mapOf(
            "oye café cuál es la capital de noruega" to "CoffeeTalk", "oye claudio cuéntame un chiste" to "Claude", "oye gemini cuéntame un chiste" to "Gemini",
            "oye géminis cuéntame un chiste" to "Gemini", "oye profesor que es la lluvia" to "ChatGPT", "oye copiloto" to "Copilot",
            "oye astronauta qué hora es" to "Pip", "hoy astronauta que es la lluvia" to "Pip", "voy astronauta nueva conversación" to "Pip", "oye astronautas solo texto" to "Pip",
        ).forEach { (heard, who) -> assertEquals(heard, who, WakeMatcher.best(heard, spanish, BALANCED)?.first) }
        assertEquals("accents stay in the question", "cuál es la capital de noruega", WakeMatcher.match("oye café cuál es la capital de noruega", "Oye café")?.remainder)
        listOf("oye qué hora es", "el profesor no vino hoy", "vamos a tomar un café", "el astronauta volvió a la tierra", "hoy es lunes").forEach { assertNull(it, WakeMatcher.best(it, spanish, BALANCED)) }
        spanish.forEach { (id, wake) -> assertNull(id, WakeMatcher.conflict(id, wake, spanish, BALANCED)) }
    }
    @Test fun spanishCommandsMatchWhatVoskHears() {
        mapOf(
            "pregunta todo sobre los agujeros negros" to AskEveryone("Háblame sobre los agujeros negros"), "pregunta todos sobre los agujeros negros" to AskEveryone("Háblame sobre los agujeros negros"),
            "pregúntale a claudio sobre los agujeros negros" to Ask("Claude", "Háblame sobre los agujeros negros"), "pregunta la claudio sobre los agujeros negros" to Ask("Claude", "Háblame sobre los agujeros negros"),
            "pregunta la café sobre la lluvia" to Ask("CoffeeTalk", "Háblame sobre la lluvia"), "pregúntale a gemini que es la lluvia" to Ask("Gemini", "que es la lluvia"),
            "qué hora es" to PipCommand.Time, "nueva conversación" to PipCommand.NewConversation, "compara las respuestas" to PipCommand.CompareAnswers, "para las respuestas" to PipCommand.CompareAnswers,
            "repite eso" to PipCommand.Repeat, "habla bajo" to PipCommand.Speak(ReplyMode.WHISPER), "solo texto" to PipCommand.Speak(ReplyMode.SILENT), "habla normal" to PipCommand.Speak(ReplyMode.NORMAL),
            "deja de escuchar" to PipCommand.StopListening, "deje de escuchar" to PipCommand.StopListening, "dejé de escuchar" to PipCommand.StopListening, "para" to PipCommand.StopListening,
            "debate sobre el trabajo remoto" to PipCommand.Debate("el trabajo remoto"), "cuál es la capital de noruega" to PipCommand.Question("cuál es la capital de noruega"),
        ).forEach { (heard, command) -> assertEquals(heard, command, route(heard)) }
        assertEquals(AskEveryone("qué es la lluvia"), route("pregunta a todos sobre esto", "qué es la lluvia"))
    }
    @Test fun eachLanguageKeepsItsOwnPhrases() {
        assertEquals("existing English phrases must survive the update", "Claude", Language.ENGLISH.wakeKey("Claude"))
        assertEquals("SPANISH:Claude", Language.SPANISH.wakeKey("Claude"))
        assertEquals(Language.ENGLISH.wakes.keys, Language.SPANISH.wakes.keys)
        assertEquals("vosk-model", Language.ENGLISH.folder)
    }
    @Test fun modelsAreInstalledAndDeletedSeparately() {
        for (language in Language.entries) File(temp.newFolder(language.folder), "a").writeText("12345")
        ModelInstall.delete(temp.root, Language.SPANISH)
        assertFalse(File(temp.root, "vosk-model-es").exists())
        assertEquals(5L, ModelInstall.size(temp.root, Language.ENGLISH)); assertEquals(0L, ModelInstall.size(temp.root, Language.SPANISH))
    }
    @Test fun downloadAcceptsOnlyTheExactFile() {
        val server = MockWebServer(); val good = "a real model"; val target = File(temp.root, "zip")
        val sum = MessageDigest.getInstance("SHA-256").digest(good.toByteArray()).joinToString("") { "%02x".format(it) }
        fun get(body: String, size: Long = good.length.toLong(), stop: Boolean = false) { server.enqueue(MockResponse().setBody(body)); ModelDownload.fetch(server.url("/m.zip").toUrl(), target, sum, size, { stop }) {} }
        get(good); assertEquals(good, target.readText())
        listOf("a fake model", "$good and more").forEach { assertTrue(assertThrows(IllegalStateException::class.java) { get(it) }.message!!.contains("isn't the expected file")) }
        assertThrows(IllegalStateException::class.java) { get(good, stop = true) }
        server.enqueue(MockResponse().setResponseCode(302).setHeader("Location", "http://example.com/"))
        assertThrows(IllegalStateException::class.java) { ModelDownload.fetch(server.url("/m.zip").toUrl(), target, sum, 99, { false }) {} }
        server.shutdown()
    }
}
