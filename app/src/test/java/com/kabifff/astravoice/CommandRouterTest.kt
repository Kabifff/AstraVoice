package com.kabifff.astravoice

import com.kabifff.astravoice.features.CommandRouter.route
import com.kabifff.astravoice.features.PipCommand.Ask
import com.kabifff.astravoice.features.PipCommand.AskEveryone
import com.kabifff.astravoice.features.PipCommand.CompareAnswers
import com.kabifff.astravoice.features.PipCommand.Debate
import com.kabifff.astravoice.features.PipCommand.NewConversation
import com.kabifff.astravoice.features.PipCommand.Question
import com.kabifff.astravoice.features.PipCommand.Repeat
import com.kabifff.astravoice.features.PipCommand.StopListening
import com.kabifff.astravoice.features.PipCommand.Time
import com.kabifff.astravoice.features.PipCommand.Unknown
import org.junit.Assert.assertEquals
import org.junit.Test

class CommandRouterTest {
    /** Exact output of vosk-model-small-en-us-0.15, after "hey pip". */
    @Test fun understandsWhatVoskReallyHears() = mapOf(
        "ask everyone about black holes" to AskEveryone("Tell me about black holes"), "ask every one about black holes" to AskEveryone("Tell me about black holes"),
        "what time is it" to Time, "stop listening" to StopListening,
        "as coffee talk about black holes" to Ask("CoffeeTalk", "Tell me about black holes"), "ask clot about black holes" to Ask("Claude", "Tell me about black holes"),
        "as claude about black holes" to Ask("Claude", "Tell me about black holes"), "as chat gp t about black holes" to Ask("ChatGPT", "Tell me about black holes"),
        "ask chat gp t about black holes" to Ask("ChatGPT", "Tell me about black holes"),
    ).forEach { (text, command) -> assertEquals(text, command, route(text)) }

    @Test fun keepsDirectQuestionsAsAsked() {
        assertEquals(Ask("Gemini", "what is rain"), route("Ask Gemini: what is rain?"))
        assertEquals(AskEveryone("who painted the scream"), route("ask everybody who painted the scream"))
        assertEquals(Ask("Gemini", ""), route("ask gemini"))
    }
    @Test fun thisMeansTheLastQuestion() {
        assertEquals(AskEveryone("what is rain"), route("ask everyone about this", "what is rain"))
        assertEquals(Unknown, route("ask everyone about this"))
        assertEquals(Unknown, route("ask everyone"))
    }
    @Test fun otherCommands() {
        assertEquals(NewConversation, route("Start over."))
        assertEquals(Repeat, route("say that again"))
        assertEquals(CompareAnswers, route("Compare the answers"))
        assertEquals(Debate("remote work"), route("debate remote work"))
        assertEquals(Debate("cats are better than dogs"), route("have a debate about cats are better than dogs"))
        assertEquals(Unknown, route(""))
        listOf("stop the car", "ask my mother about dinner", "what is rain").forEach { assertEquals(it, Question(it), route(it)) }
    }
}
