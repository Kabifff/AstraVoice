package com.kabifff.astravoice

import android.media.AudioManager
import android.media.ToneGenerator

/** Short, synthesized cues. No microphone audio is uploaded or stored. */
object SoundFeedback {
    private val successTones = mapOf(
        "Claude" to ToneGenerator.TONE_PROP_ACK,
        "Copilot" to ToneGenerator.TONE_PROP_BEEP2,
        "Gemini" to ToneGenerator.TONE_PROP_BEEP,
        "ChatGPT" to ToneGenerator.TONE_PROP_PROMPT
    )
    private val errorTones = mapOf(
        "Claude" to ToneGenerator.TONE_PROP_NACK,
        "Copilot" to ToneGenerator.TONE_SUP_ERROR,
        "Gemini" to ToneGenerator.TONE_PROP_NACK,
        "ChatGPT" to ToneGenerator.TONE_SUP_ERROR
    )
    fun play(provider: String, success: Boolean) {
        val tone = if (success) successTones[provider] else errorTones[provider]
        if (tone == null) return
        try {
            val generator = ToneGenerator(AudioManager.STREAM_MUSIC, 55)
            generator.startTone(tone, if (success) 130 else 250)
            // ToneGenerator is a native resource; release after the cue ends.
            Thread {
                try { Thread.sleep(if (success) 220 else 340) } catch (_: InterruptedException) { }
                generator.release()
            }.start()
        } catch (_: Exception) { /* Never crash voice recognition because a cue failed. */ }
    }
}
