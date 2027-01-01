package com.kabifff.astravoice.features

/**
 * Decides which audio is worth recognizing. Recognition is the expensive part of listening, so in a quiet room most of it
 * can be skipped. The gate follows the room's own noise level, replays the moment before a sound so that first syllables
 * survive, and stays open long enough for the recognizer to notice the end of a sentence.
 */
class SpeechGate(private val chunkMs: Int = 128, preRollMs: Int = 640, holdMs: Int = 1_800) {
    private val preRoll = preRollMs / chunkMs
    private val hold = holdMs / chunkMs
    private val waiting = ArrayDeque<ByteArray>()
    private var floor = START
    private var left = 0
    val open get() = left > 0

    /** [loudness] is the RMS of the chunk, 0 to 32768. Returns the chunks to recognize now, oldest first. */
    fun pass(chunk: ByteArray, loudness: Double): List<ByteArray> {
        val speech = loudness > maxOf(floor * 2.2, QUIETEST)
        // The floor drops quickly and rises slowly, so speech doesn't teach it to ignore speech.
        floor = if (loudness < floor) floor * .7 + loudness * .3 else floor * .995 + loudness * .005
        if (speech) {
            val first = left == 0
            left = hold
            if (first) { val all = waiting.toList() + chunk; waiting.clear(); return all }
            return listOf(chunk)
        }
        if (left > 0) { left--; return listOf(chunk) }
        waiting.addLast(chunk)
        while (waiting.size > preRoll) waiting.removeFirst()
        return emptyList()
    }

    private companion object { const val START = 200.0; const val QUIETEST = 60.0 }
}
