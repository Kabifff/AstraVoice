package com.kabifff.astravoice.features

/** What someone asked Pip to do. */
sealed interface PipCommand {
    data object StopListening : PipCommand
    data object Time : PipCommand
    data object Date : PipCommand
    data object NewConversation : PipCommand
    data object Repeat : PipCommand
    data object CompareAnswers : PipCommand
    data class Speak(val mode: ReplyMode) : PipCommand
    data class Debate(val topic: String) : PipCommand
    data class AskEveryone(val question: String) : PipCommand
    /** An empty question means the assistant should wait for one. */
    data class Ask(val assistant: String, val question: String) : PipCommand
    /** Not a command, so Pip passes it to an assistant. */
    data class Question(val text: String) : PipCommand
    data object Unknown : PipCommand
}

/** The words of one language, including the ways its offline model tends to mishear them. Written without accents. */
private class Grammar(
    val phrases: Map<PipCommand, Set<String>>, val ask: Regex, val everyone: Regex, val debate: Regex, val about: String, val tellMe: String,
    val earlier: Set<String>, val names: Map<String, List<String>>,
)

/** Understands Pip's commands. Pure; the service carries them out. */
object CommandRouter {
    private val english = Grammar(
        phrases = mapOf(
            PipCommand.Speak(ReplyMode.WHISPER) to setOf("whisper", "whisper mode", "speak quietly"),
            PipCommand.Speak(ReplyMode.SILENT) to setOf("text only", "stop talking", "silent mode", "be silent"),
            PipCommand.Speak(ReplyMode.NORMAL) to setOf("speak normally", "speak up", "normal mode", "talk to me"),
            PipCommand.StopListening to setOf("stop listening", "stopped listening", "stop", "go to sleep", "good night", "goodnight"),
            PipCommand.Time to setOf("what time is it", "whats the time", "what is the time", "tell me the time"),
            PipCommand.Date to setOf("what day is it", "whats the date", "what is the date", "what is todays date", "whats todays date"),
            PipCommand.NewConversation to setOf("new conversation", "start a new conversation", "start over", "forget this conversation", "end conversation", "end the conversation"),
            PipCommand.CompareAnswers to setOf("compare the answers", "compare their answers", "compare them", "summarize the answers", "how do they differ"),
            PipCommand.Repeat to setOf("repeat that", "say that again", "repeat the answer"),
        ),
        // "Ask" before a name is often heard as "as".
        ask = Regex("^(?:please )?(?:ask|as|asked) (.+)$"),
        everyone = Regex("^(?:everyone|every one|everybody|every body|them all|all of them|the round ?table)(?: (.*))?$"),
        debate = Regex("^(?:have a |hold a |start a )?debate (?:about |on |whether )?(.+)$"),
        about = "about ", tellMe = "Tell me about ", earlier = setOf("this", "that", "it", "the same thing", "the same question"),
        names = Assistants.all.associate { it.id to it.spokenNames },
    )
    private val spanish = Grammar(
        phrases = mapOf(
            PipCommand.Speak(ReplyMode.WHISPER) to setOf("habla bajo", "habla mas bajo", "susurra", "modo susurro"),
            PipCommand.Speak(ReplyMode.SILENT) to setOf("solo texto", "no hables", "modo silencioso"),
            PipCommand.Speak(ReplyMode.NORMAL) to setOf("habla normal", "habla mas alto", "modo normal"),
            PipCommand.StopListening to setOf("deja de escuchar", "deje de escuchar", "para", "a dormir", "buenas noches"),
            PipCommand.Time to setOf("que hora es", "dime la hora"),
            PipCommand.Date to setOf("que dia es", "que dia es hoy", "que fecha es", "que fecha es hoy", "dime la fecha"),
            PipCommand.NewConversation to setOf("nueva conversacion", "una nueva conversacion", "empieza de nuevo", "olvida esta conversacion", "termina la conversacion"),
            PipCommand.CompareAnswers to setOf("compara las respuestas", "para las respuestas", "compara sus respuestas", "en que se diferencian"),
            PipCommand.Repeat to setOf("repite eso", "repitelo", "dilo otra vez", "repite la respuesta"),
        ),
        // "Pregúntale a" is often heard as "pregunta la" or "pregunta de".
        ask = Regex("^(?:pregunta|preguntale|preguntales)(?: (?:a|la|de))? (.+)$"),
        everyone = Regex("^(?:todos|todo|todas)(?: (.*))?$"),
        debate = Regex("^(?:haz un |empieza un )?debate (?:sobre |si )?(.+)$"),
        about = "sobre ", tellMe = "Háblame sobre ", earlier = setOf("esto", "eso", "lo mismo", "la misma pregunta"),
        names = mapOf(Assistants.COFFEETALK to listOf("cafe", "coffeetalk"), "Claude" to listOf("claude", "claudio"), "ChatGPT" to listOf("profesor", "chatgpt"),
            "Gemini" to listOf("gemini", "geminis"), "Copilot" to listOf("copiloto", "copilot")),
    )

    fun route(spoken: String, lastQuestion: String? = null, language: Language = Language.ENGLISH): PipCommand {
        val words = when (language) { Language.ENGLISH -> english; Language.SPANISH -> spanish }
        val original = WakeMatcher.normalize(spoken)
        // Accents are ignored when matching but kept in what is passed on. Folding keeps every letter's position.
        val text = WakeMatcher.fold(original)
        if (text.isEmpty()) return PipCommand.Unknown
        words.phrases.entries.firstOrNull { text in it.value }?.let { return it.key }
        words.debate.matchEntire(text)?.let { return PipCommand.Debate(original.takeLast(it.groupValues[1].length)) }
        val asked = words.ask.matchEntire(text)?.groupValues?.get(1) ?: return PipCommand.Question(original)
        val rest = original.takeLast(asked.length)
        words.everyone.matchEntire(asked)?.let { return question(rest.takeLast(it.groupValues[1].length), lastQuestion, words)?.let(PipCommand::AskEveryone) ?: PipCommand.Unknown }
        val (assistant, remainder) = named(rest, words) ?: return PipCommand.Question(original)
        return PipCommand.Ask(assistant, question(remainder, lastQuestion, words).orEmpty())
    }

    /** The assistant named at the start of [text], forgiving one wrong letter in longer names, and what follows. */
    private fun named(text: String, grammar: Grammar): Pair<String, String>? {
        val words = text.split(' ')
        return grammar.names.flatMap { (id, names) ->
            names.flatMap { name ->
                (1..minOf(4, words.size)).mapNotNull { count ->
                    val edits = WakeMatcher.distance(WakeMatcher.fold(words.take(count).joinToString("")), name)
                    if (edits <= (if (name.length >= 6) 1 else 0)) Triple(edits, count, id) else null
                }
            }
        }.minWithOrNull(compareBy({ it.first }, { -it.second }))?.let { (_, count, id) -> id to words.drop(count).joinToString(" ") }
    }

    private fun question(text: String, lastQuestion: String?, grammar: Grammar): String? {
        val topic = text.trim().removePrefix(grammar.about).trim()
        return when {
            topic.isEmpty() || topic == grammar.about.trim() -> null
            WakeMatcher.fold(topic) in grammar.earlier -> lastQuestion
            topic != text.trim() -> grammar.tellMe + topic
            else -> topic
        }
    }
}
