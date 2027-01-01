package com.kabifff.astravoice.features

import java.util.Locale

/** A published offline model. The checksum is pinned so a changed download is refused. */
data class SpeechModel(val name: String, val url: String, val sha256: String, val bytes: Long)

/**
 * A language AstraVoice can listen in. Each has its own offline model and wake phrases, chosen by what that model really
 * recognizes. Norwegian is missing because no Norwegian Vosk model has been published.
 */
enum class Language(val label: String, val locale: Locale, val folder: String, val model: SpeechModel, val wakes: Map<String, String>, val instruction: String) {
    ENGLISH("English", Locale.US, "vosk-model",
        SpeechModel("vosk-model-small-en-us-0.15", "https://alphacephei.com/vosk/models/vosk-model-small-en-us-0.15.zip", "30f26242c4eb449f948e42cb302dd7a686cb29a3423a8367f99ff41780942498", 41_205_931),
        (Assistants.all + Assistants.pip).associate { it.id to it.defaultWake }, ""),
    SPANISH("Español", Locale("es"), "vosk-model-es",
        SpeechModel("vosk-model-small-es-0.42", "https://alphacephei.com/vosk/models/vosk-model-small-es-0.42.zip", "09b239888f633ef2f0b4e09736e3d9936acfd810bc65d53fad45261762c6511f", 39_817_833),
        mapOf(Assistants.COFFEETALK to "Oye café", "Claude" to "Oye Claudio", "ChatGPT" to "Oye profesor", "Gemini" to "Oye Gemini", "Copilot" to "Oye copiloto", Assistants.PIP to "Oye astronauta"),
        "The user speaks Spanish. Answer in Spanish unless they ask for another language.");

    /** Settings key for a wake phrase. English keeps the original keys, so existing phrases survive. */
    fun wakeKey(assistant: String) = if (this == ENGLISH) assistant else "$name:$assistant"

    companion object { fun of(name: String?) = entries.firstOrNull { it.name == name } ?: ENGLISH }
}
