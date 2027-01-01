package com.kabifff.astravoice.features

/** The assistants AstraVoice knows about. [id] is also the settings key that stores the wake phrase. */
data class Assistant(val id: String, val defaultWake: String, val spokenNames: List<String>, val hasApi: Boolean = true)

object Assistants {
    const val PIP = "Pip"
    const val COFFEETALK = "CoffeeTalk"

    val all = listOf(
        Assistant(COFFEETALK, "Hey CoffeeTalk", listOf("coffeetalk")),
        // "Claude" is a common word for speech models to mishear, so the other spellings count when it is named.
        Assistant("Claude", "Computer", listOf("claude", "cloud", "clod", "clot")),
        Assistant("ChatGPT", "Hey GPT", listOf("chatgpt", "gpt")),
        Assistant("Gemini", "Hey Gemini", listOf("gemini")),
        // No supported consumer voice API exists for Copilot.
        Assistant("Copilot", "Hey Copilot", listOf("copilot"), hasApi = false),
    )
    /** Pip handles commands ("ask everyone…", "stop listening") and never sends anything by itself. */
    val pip = Assistant(PIP, "Hey Pip", listOf("pip"), hasApi = false)

    /** Assistants that can answer, in the order they are shown. */
    val answering = all.filter { it.hasApi }.map { it.id }
    fun find(id: String): Assistant? = (all + pip).firstOrNull { it.id == id }
}
