package com.kabifff.astravoice.features

import java.util.Locale

/** Pure routing layer. Does not perform external actions without explicit confirmation. */
sealed interface VoiceCommand {
    data class Ask(val provider: String, val prompt: String) : VoiceCommand
    data class Compare(val prompt: String) : VoiceCommand
    data class Switch(val provider: String) : VoiceCommand
    data object StopListening : VoiceCommand
    data object TimeNow : VoiceCommand
    data class Unknown(val utterance: String) : VoiceCommand
}

object CommandRouter {
    private val providers = listOf("claude", "chatgpt", "gemini", "copilot")
    fun route(utterance: String): VoiceCommand {
        val text = utterance.trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")
        if (text == "stop listening" || text == "go to sleep") return VoiceCommand.StopListening
        if (text == "what time is it" || text == "tell me the time") return VoiceCommand.TimeNow
        val compare = Regex("^(?:ask everyone|compare answers|roundtable)(?: about)? (.+)$").matchEntire(text)
        if (compare != null) return VoiceCommand.Compare(compare.groupValues[1])
        val switch = Regex("^(?:switch to|ask) (claude|chatgpt|gemini|copilot)(?: instead)?$").matchEntire(text)
        if (switch != null) return VoiceCommand.Switch(switch.groupValues[1])
        for (provider in providers) {
            val match = Regex("^ask $provider (?:about )?(.+)$").matchEntire(text)
            if (match != null) return VoiceCommand.Ask(provider, match.groupValues[1])
        }
        return VoiceCommand.Unknown(utterance)
    }
}
