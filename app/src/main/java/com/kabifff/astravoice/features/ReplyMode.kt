package com.kabifff.astravoice.features

/** How replies reach the user. */
enum class ReplyMode(val label: String, val explanation: String, val volume: Float = 1f) {
    NORMAL("Out loud", "Full replies at the phone's volume"),
    WHISPER("Whisper", "Short replies at a low volume", .3f),
    HEADPHONES("Headphones only", "Speaks only when headphones are connected"),
    SILENT("On screen only", "Never speaks");

    fun speaks(headphones: Boolean) = when (this) { SILENT -> false; HEADPHONES -> headphones; else -> true }

    companion object {
        const val BRIEF = "The user wants a discreet reply: answer in one short sentence."
        fun of(name: String?) = entries.firstOrNull { it.name == name } ?: NORMAL
    }
}
