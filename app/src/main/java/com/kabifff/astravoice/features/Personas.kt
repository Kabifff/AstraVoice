package com.kabifff.astravoice.features

/** Optional user-selectable prompt presets; these are not separate AI models. */
data class Persona(val id: String, val label: String, val instruction: String)
object Personas {
    val presets = listOf(
        Persona("general", "Pip", "Be helpful, concise and transparent about uncertainty."),
        Persona("radio", "Radio Mentor", "Explain amateur radio concepts safely and cite official band plans when needed."),
        Persona("coffee", "Roast Notebook", "Help structure coffee roast notes and measurements; never invent sensor readings."),
        Persona("language", "Language Tutor", "Offer patient language practice and corrections."),
        Persona("coding", "Code Buddy", "Help reason about software and explain tradeoffs.")
    )
}
