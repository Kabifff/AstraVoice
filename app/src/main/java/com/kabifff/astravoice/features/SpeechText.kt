package com.kabifff.astravoice.features

/** Turns a written reply into text that sounds right aloud, in pieces a speech engine accepts. */
object SpeechText {
    private const val PART = 3000
    private const val MAX = 12_000

    fun clean(text: String): String = text
        .replace(Regex("```[\\s\\S]*?(```|$)"), " Code is shown on screen. ")
        .replace(Regex("!?\\[([^\\]]+)]\\([^)]*\\)"), "$1")
        .replace(Regex("(?m)^\\s{0,3}(#{1,6}|>|[-*+])\\s+"), "")
        .replace(Regex("\\*\\*|__|`"), "")
        .replace(Regex("(?<=\\s|^)\\*(?=\\S)|(?<=\\S)\\*(?=\\s|[.,!?]|$)"), "")
        .replace(Regex("[ \\t]+"), " ").trim()

    /** Splits at sentence ends so nothing is cut off mid-word. Extremely long replies stop at [MAX]. */
    fun parts(text: String): List<String> {
        var rest = clean(text)
        if (rest.length > MAX) rest = rest.take(MAX).substringBeforeLast(' ') + ". The rest is shown on screen."
        val out = mutableListOf<String>()
        while (rest.length > PART) {
            val window = rest.take(PART)
            val cut = window.indexOfLast { it == '.' || it == '!' || it == '?' || it == '\n' }.takeIf { it > PART / 2 }
                ?: window.lastIndexOf(' ').takeIf { it > 0 } ?: (PART - 1)
            out += rest.take(cut + 1).trim()
            rest = rest.drop(cut + 1).trim()
        }
        if (rest.isNotEmpty()) out += rest
        return out
    }
}
