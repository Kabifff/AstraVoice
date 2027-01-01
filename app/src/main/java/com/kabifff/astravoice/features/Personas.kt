package com.kabifff.astravoice.features

/** A conversational style, sent as an instruction and never mixed into the conversation itself. */
enum class Persona(val label: String, val instruction: String) {
    STANDARD("Standard", ""),
    FRIENDLY("Friendly", "Be warm, upbeat and encouraging, like a good friend."),
    CONCISE("Concise", "Answer in as few words as possible, ideally one sentence."),
    TECHNICAL("Technical", "Be precise. Use correct technical terms and mention important trade-offs."),
    CREATIVE("Creative", "Be imaginative and playful, with vivid comparisons, while staying accurate."),
    PROFESSIONAL("Professional", "Be polite, clear and businesslike."),
    CUSTOM("My own", "");

    companion object {
        const val MAX_CUSTOM = 1500
        fun of(name: String?): Persona = entries.firstOrNull { it.name == name } ?: STANDARD

        /** The instruction sent along with every question. An empty custom style is the same as Standard. */
        fun system(base: String, persona: Persona, custom: String): String {
            val extra = if (persona == CUSTOM) custom.trim().take(MAX_CUSTOM) else persona.instruction
            return if (extra.isEmpty()) base else "$base\n\n$extra"
        }
    }
}
