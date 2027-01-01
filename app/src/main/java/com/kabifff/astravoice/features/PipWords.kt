package com.kabifff.astravoice.features

/** What Pip says aloud. */
data class PipWords(
    val fresh: String, val nothingToRepeat: String, val help: String, val whisper: String, val silent: String, val normal: String,
    val nobody: String, val needTwo: String, val needAnswers: String, val debateRunning: String,
    val itIs: (String) -> String, val today: (String) -> String, val says: (String, String) -> String, val steppedIn: (String, String) -> String, val summary: (String) -> String, val side: (Int) -> String,
) {
    companion object {
        private val english = PipWords("Okay, starting fresh.", "There's nothing to repeat yet.", "I can answer questions, ask everyone, compare answers, hold a debate, or stop listening.",
            "Okay, quietly.", "Replies now appear on screen only.", "Okay, speaking normally.", "Set up at least one assistant for the roundtable first.",
            "A debate needs at least two assistants that are set up.", "Ask everyone something first, then I can compare the answers.", "A debate is already running.",
            { "It's $it." }, { "It's $it." }, { who, what -> "$who says: $what" }, { wanted, who -> "$wanted isn't available, so $who is answering. " }, { "To sum up: $it" }, Prompts::side)
        private val spanish = PipWords("De acuerdo, empezamos de nuevo.", "Todavía no hay nada que repetir.", "Puedo responder preguntas, preguntar a todos, comparar respuestas, hacer un debate o dejar de escuchar.",
            "De acuerdo, en voz baja.", "Ahora las respuestas solo aparecen en la pantalla.", "De acuerdo, hablo normal.", "Primero configura al menos un asistente.",
            "Un debate necesita al menos dos asistentes configurados.", "Primero pregunta algo a todos y luego puedo comparar las respuestas.", "Ya hay un debate en marcha.",
            { "La hora: $it." }, { "Hoy es $it." }, { who, what -> "$who dice: $what" }, { wanted, who -> "$wanted no está disponible, así que responde $who. " }, { "En resumen: $it" },
            { listOf("a favor", "en contra", "otra perspectiva", "una postura escéptica")[it.coerceIn(0, 3)] })

        fun of(language: Language) = when (language) { Language.ENGLISH -> english; Language.SPANISH -> spanish }
    }
}
