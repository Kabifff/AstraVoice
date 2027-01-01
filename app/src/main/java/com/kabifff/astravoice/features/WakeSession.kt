package com.kabifff.astravoice.features

/** What a recognized phrase means, given what was said just before it. */
sealed interface Heard {
    data object Ignored : Heard
    data class Activated(val assistant: String) : Heard
    data class Question(val assistant: String, val text: String, val justActivated: Boolean) : Heard
}

/** Tracks "wake phrase, then question". Pure so that timing and matching can be tested without a microphone. */
class WakeSession(private val timeoutMs: Long = 12_000) {
    private var waitingFor: String? = null
    private var deadline = 0L

    @Synchronized fun hear(spoken: String, now: Long, wakes: Map<String, String>, sensitivity: WakeSensitivity): Heard {
        val text = WakeMatcher.normalize(spoken)
        if (text.isEmpty()) return Heard.Ignored
        val waiting = waitingFor?.takeIf { now < deadline }
        val match = WakeMatcher.best(text, wakes, sensitivity)
        // While a question is awaited only an exact phrase switches assistants; anything looser is part of the question.
        if (waiting != null && (match == null || match.second.edits > 0)) {
            waitingFor = null
            return Heard.Question(waiting, text, justActivated = false)
        }
        if (match == null) { waitingFor = null; return Heard.Ignored }
        val (assistant, found) = match
        if (found.remainder.isNotEmpty()) {
            waitingFor = null
            return Heard.Question(assistant, found.remainder, justActivated = true)
        }
        waitingFor = assistant
        deadline = now + timeoutMs
        return Heard.Activated(assistant)
    }

    /** True once, when an activation ran out without a question. */
    @Synchronized fun expired(now: Long): Boolean {
        if (waitingFor == null || now < deadline) return false
        waitingFor = null
        return true
    }

    /** Treats the next phrase as a question for [assistant], as if its own wake phrase had been said. */
    @Synchronized fun expect(assistant: String, now: Long) { waitingFor = assistant; deadline = now + timeoutMs }
}
