package com.kabifff.astravoice.features

/** Which assistant answers a question asked of Pip, and why, in words the user can read. */
sealed interface Route {
    data class To(val assistant: String, val reason: String, val fallback: Boolean = false) : Route
    data object Everyone : Route
    data class Nobody(val reason: String) : Route
}

/** Chooses by fixed, explainable rules. It never sends a question to a company because the private choice failed. */
object Routing {
    data class Situation(
        /** The user's choice for Pip's questions, or null for "choose for me". */
        val preferred: String?, val ready: List<String>, val online: Boolean, val privateOnly: Boolean, val overBudget: Boolean = false,
    )

    // Only at the very start or end, so "how do offline maps work" stays an ordinary question.
    private val private = Regex("^(?:privately|locally|offline)\\b|\\b(?:privately|locally|offline)$")
    private val compare = Regex("^(?:compare answers|what does everyone think|what do (?:they|you) all think|get a second opinion)\\b")

    fun wantsPrivate(question: String) = private.containsMatchIn(WakeMatcher.normalize(question))

    fun choose(question: String, now: Situation): Route {
        val coffee = Assistants.COFFEETALK
        val hasCoffee = coffee in now.ready
        if (now.privateOnly || wantsPrivate(question)) return if (hasCoffee) Route.To(coffee, if (now.privateOnly) "Private mode is on" else "You asked for a private answer") else
            Route.Nobody("CoffeeTalk isn't set up, and this question should stay private, so nobody was asked.")
        if (compare.containsMatchIn(WakeMatcher.normalize(question)) && now.ready.size > 1 && now.online && !now.overBudget) return Route.Everyone
        if (now.ready.isEmpty()) return Route.Nobody("No assistant is set up yet. Add one under Assistants.")
        if (now.preferred == coffee) return if (hasCoffee) Route.To(coffee, "Your choice for Pip's questions") else
            Route.Nobody("You chose CoffeeTalk for Pip's questions, but it isn't set up.")

        val trouble = when { !now.online -> "There's no internet connection"; now.overBudget -> "This month's limit was reached"; else -> null }
        val cloud = now.preferred?.takeIf { it in now.ready } ?: now.ready.firstOrNull { it != coffee }.takeIf { now.preferred == null && !hasCoffee }
        return when {
            cloud != null && trouble == null -> Route.To(cloud, if (now.preferred == null) "The only kind of assistant that's set up" else "Your choice for Pip's questions")
            hasCoffee && now.preferred == null -> Route.To(coffee, "Private and free")
            hasCoffee -> Route.To(coffee, trouble ?: "${now.preferred} isn't set up", fallback = true)
            else -> Route.Nobody("${trouble ?: "${now.preferred} isn't set up"}, and CoffeeTalk isn't set up to step in.")
        }
    }
}
