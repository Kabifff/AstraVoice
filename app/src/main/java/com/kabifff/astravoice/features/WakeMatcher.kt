package com.kabifff.astravoice.features

/** How closely speech must match a wake phrase. */
enum class WakeSensitivity(val label: String, val explanation: String) {
    STRICT("Strict", "Exact words only. Fewest accidental activations."),
    BALANCED("Balanced", "Forgives one misheard sound in phrases of two or more words."),
    RELAXED("Relaxed", "Forgives more, and a word or two before the phrase. Most accidental activations.");

    companion object {
        fun of(name: String?): WakeSensitivity = entries.firstOrNull { it.name == name } ?: BALANCED
    }
}

/**
 * Finds a wake phrase at the start of recognized speech.
 *
 * Offline models only output words from their dictionary, so a name such as "CoffeeTalk" or "GPT" comes back in pieces
 * ("coffee talk", "g p t", "gp t"). Phrases are therefore compared with the spaces removed, always ending on a word
 * boundary so "computers" never counts as "computer".
 */
object WakeMatcher {
    data class Match(val remainder: String, val edits: Int, val wakeLength: Int)

    private val junk = Regex("[^\\p{L}\\p{N} ]")
    private val spaces = Regex("\\s+")
    /** What models hear instead of a short first word. */
    private val firstSounds = mapOf("hey" to setOf("a", "hay", "eh", "hi"), "oye" to setOf("hoy", "voy", "okay", "oy"))

    fun normalize(text: String): String = text.lowercase().replace("'", "").replace(junk, " ").replace(spaces, " ").trim()

    /** Removes accents, which speech models add and drop freely. Every letter keeps its position. */
    fun fold(text: String): String = buildString(text.length) {
        text.forEach { append(java.text.Normalizer.normalize(it.toString(), java.text.Normalizer.Form.NFD).first()) }
    }

    fun match(heard: String, wake: String, sensitivity: WakeSensitivity = WakeSensitivity.BALANCED): Match? {
        val words = normalize(heard).split(' ').filter { it.isNotEmpty() }
        val wakeWords = normalize(wake).split(' ').filter { it.isNotEmpty() }
        if (words.isEmpty() || wakeWords.isEmpty()) return null
        val first = fold(wakeWords.first())
        val target = fold(wakeWords.joinToString(""))
        val allowed = allowedEdits(target.length, wakeWords.size, sensitivity)
        val lastStart = if (sensitivity == WakeSensitivity.RELAXED) minOf(2, words.size - 1) else 0
        var best: Match? = null
        for (start in 0..lastStart) {
            // A leading "hey" is the sound models lose most often; hearing "a" instead costs one edit, not three.
            val softHey = sensitivity != WakeSensitivity.STRICT && wakeWords.size > 1 && fold(words[start]) in firstSounds[first].orEmpty()
            val said = StringBuilder(if (softHey) first else fold(words[start]))
            var end = start + 1
            while (true) {
                if (said.length > target.length + allowed) break
                val edits = distance(said.toString(), target) + if (softHey) 1 else 0
                if (edits <= allowed && (best == null || edits < best.edits)) {
                    best = Match(words.drop(end).joinToString(" "), edits, target.length)
                }
                if (end == words.size) break
                said.append(fold(words[end++]))
            }
        }
        return best
    }

    /** The assistant whose phrase fits best, so a phrase that is a near miss for one can't steal an exact hit from another. */
    fun best(heard: String, wakes: Map<String, String>, sensitivity: WakeSensitivity): Pair<String, Match>? =
        wakes.mapNotNull { (id, wake) -> match(heard, wake, sensitivity)?.let { id to it } }
            .minWithOrNull(compareBy({ it.second.edits }, { -it.second.wakeLength }))

    private val stops = setOf("stop", "be quiet", "quiet", "thats enough", "enough", "para", "callate", "silencio", "basta")

    /**
     * True when unfinished recognition ends with Pip's phrase and a word like "stop". Only the end counts and the phrase must
     * be complete, because while a reply plays the microphone also hears the reply.
     */
    fun interrupts(partial: String, pipWake: String): Boolean {
        val words = fold(normalize(partial)).split(' ').filter { it.isNotEmpty() }
        val wake = fold(normalize(pipWake)).split(' ').filter { it.isNotEmpty() }
        return stops.any { stop ->
            val count = stop.count { it == ' ' } + 1
            words.size > count && words.takeLast(count).joinToString(" ") == stop &&
                words.dropLast(count).takeLast(wake.size).let { said -> said.size == wake.size && distance(said.joinToString(""), wake.joinToString("")) <= 1 }
        }
    }

    /** The assistant already using a phrase that would be confused with [wake], if any. */
    fun conflict(id: String, wake: String, others: Map<String, String>, sensitivity: WakeSensitivity): String? =
        others.entries.firstOrNull { (other, phrase) ->
            other != id && (match(wake, phrase, sensitivity) != null || match(phrase, wake, sensitivity) != null)
        }?.key

    private fun allowedEdits(length: Int, wordCount: Int, sensitivity: WakeSensitivity): Int = when (sensitivity) {
        WakeSensitivity.STRICT -> 0
        WakeSensitivity.BALANCED -> if (wordCount < 2 || length < 6) 0 else if (length >= 12) 2 else 1
        WakeSensitivity.RELAXED -> if (length < 6) 0 else (length / 4).coerceAtMost(3)
    }

    internal fun distance(a: String, b: String): Int {
        var previous = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val row = IntArray(b.length + 1)
            row[0] = i
            for (j in 1..b.length) {
                row[j] = minOf(row[j - 1] + 1, previous[j] + 1, previous[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
            }
            previous = row
        }
        return previous[b.length]
    }
}
