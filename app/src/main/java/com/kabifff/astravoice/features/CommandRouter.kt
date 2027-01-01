package com.kabifff.astravoice.features

/** What someone asked Pip to do. */
sealed interface PipCommand {
    data object StopListening : PipCommand
    data object Time : PipCommand
    data object Date : PipCommand
    data object NewConversation : PipCommand
    data object Repeat : PipCommand
    data class AskEveryone(val question: String) : PipCommand
    /** An empty question means the assistant should wait for one. */
    data class Ask(val assistant: String, val question: String) : PipCommand
    data class Speak(val mode: ReplyMode) : PipCommand
    data object CompareAnswers : PipCommand
    data class Debate(val topic: String) : PipCommand
    /** Not a command, so Pip passes it to an assistant. */
    data class Question(val text: String) : PipCommand
    data object Unknown : PipCommand
}

/** Understands Pip's few commands. Pure; the service carries them out. */
object CommandRouter {
    private val phrases = mapOf(
        PipCommand.Speak(ReplyMode.WHISPER) to setOf("whisper", "whisper mode", "speak quietly"),
        PipCommand.Speak(ReplyMode.SILENT) to setOf("text only", "stop talking", "silent mode", "be silent"),
        PipCommand.Speak(ReplyMode.NORMAL) to setOf("speak normally", "speak up", "normal mode", "talk to me"),
        PipCommand.StopListening to setOf("stop listening", "stop", "go to sleep", "good night", "goodnight"),
        PipCommand.Time to setOf("what time is it", "whats the time", "what is the time", "tell me the time"),
        PipCommand.Date to setOf("what day is it", "whats the date", "what is the date", "what is todays date", "whats todays date"),
        PipCommand.NewConversation to setOf("new conversation", "start a new conversation", "start over", "forget this conversation", "end conversation", "end the conversation"),
        PipCommand.CompareAnswers to setOf("compare the answers", "compare their answers", "compare them", "summarize the answers", "how do they differ"),
        PipCommand.Repeat to setOf("repeat that", "say that again", "repeat the answer"),
    )
    // "Ask" before a name is often heard as "as".
    private val ask = Regex("^(?:please )?(?:ask|as|asked) (.+)$")
    private val everyone = Regex("^(?:everyone|every one|everybody|every body|them all|all of them|the round ?table)(?: (.*))?$")
    private val debate = Regex("^(?:have a |hold a |start a )?debate (?:about |on |whether )?(.+)$")
    private val earlier = setOf("this", "that", "it", "the same thing", "the same question")

    fun route(spoken: String, lastQuestion: String? = null): PipCommand {
        val text = WakeMatcher.normalize(spoken)
        phrases.entries.firstOrNull { text in it.value }?.let { return it.key }
        if (text.isEmpty()) return PipCommand.Unknown
        debate.matchEntire(text)?.let { return PipCommand.Debate(it.groupValues[1]) }
        val rest = ask.matchEntire(text)?.groupValues?.get(1) ?: return PipCommand.Question(text)
        everyone.matchEntire(rest)?.let { return question(it.groupValues[1], lastQuestion)?.let(PipCommand::AskEveryone) ?: PipCommand.Unknown }
        val (assistant, remainder) = named(rest) ?: return PipCommand.Question(text)
        return PipCommand.Ask(assistant, question(remainder, lastQuestion).orEmpty())
    }

    /** The assistant named at the start of [text], forgiving one wrong letter in longer names, and what follows. */
    private fun named(text: String): Pair<String, String>? {
        val words = text.split(' ')
        return Assistants.all.flatMap { assistant ->
            assistant.spokenNames.flatMap { name ->
                (1..minOf(4, words.size)).mapNotNull { count ->
                    val edits = WakeMatcher.distance(words.take(count).joinToString(""), name)
                    if (edits <= (if (name.length >= 6) 1 else 0)) Triple(edits, count, assistant.id) else null
                }
            }
        }.minWithOrNull(compareBy({ it.first }, { -it.second }))?.let { (_, count, id) -> id to words.drop(count).joinToString(" ") }
    }

    private fun question(text: String, lastQuestion: String?): String? {
        val topic = text.removePrefix("about ").trim()
        return when {
            topic.isEmpty() || topic == "about" -> null
            topic in earlier -> lastQuestion
            topic != text.trim() -> "Tell me about $topic"
            else -> topic
        }
    }
}
