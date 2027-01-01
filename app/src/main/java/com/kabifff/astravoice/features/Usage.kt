package com.kabifff.astravoice.features

import org.json.JSONObject
import java.util.Locale

/** Token counts exactly as a provider reported them. Null means it didn't say. */
data class Tokens(val input: Long?, val output: Long?)

/** What the user pays per million tokens. AstraVoice ships no prices, because they change and differ between models. */
data class Price(val input: Double, val output: Double)

/** One assistant's use in one month. Counts only; no questions or answers. */
data class Use(val requests: Int = 0, val failed: Int = 0, val input: Long = 0, val output: Long = 0, val unreported: Int = 0) {
    val answered get() = requests - failed
}

/** Limits for one month over every assistant that bills by use. 0 means no limit. */
data class Limits(val requests: Int = 0, val dollars: Double = 0.0)

/** A month of use. Immutable and pure, so the rules around money are covered by tests. */
data class UsageMonth(val month: String, val uses: Map<String, Use> = emptyMap()) {
    fun started(assistant: String) = change(assistant) { it.copy(requests = it.requests + 1) }

    fun finished(assistant: String, tokens: Tokens?, answered: Boolean) = change(assistant) {
        it.copy(
            failed = it.failed + if (answered) 0 else 1,
            input = it.input + (tokens?.input ?: 0), output = it.output + (tokens?.output ?: 0),
            unreported = it.unreported + if (answered && (tokens?.input == null || tokens.output == null)) 1 else 0,
        )
    }

    private fun change(assistant: String, how: (Use) -> Use) = copy(uses = uses + (assistant to how(uses[assistant] ?: Use())))

    fun paidRequests(paid: Collection<String>) = paid.sumOf { uses[it]?.requests ?: 0 }

    /** Estimated dollars, or null when a price is missing for an assistant that was used. */
    fun cost(paid: Collection<String>, prices: Map<String, Price>): Double? = paid.filter { (uses[it]?.requests ?: 0) > 0 }.fold(0.0 as Double?) { sum, id ->
        val price = prices[id] ?: return@fold null
        sum?.plus(cost(Tokens(uses.getValue(id).input, uses.getValue(id).output), price))
    }

    /** Why another paid request isn't allowed, or null when it is. */
    fun refusal(limits: Limits, paid: Collection<String>, prices: Map<String, Price>): String? = when {
        limits.requests > 0 && paidRequests(paid) >= limits.requests -> "You've reached your limit of ${limits.requests} questions this month. Raise it in Settings to go on."
        limits.dollars > 0 && knownCost(paid, prices) >= limits.dollars -> "You've reached your estimated spending limit of ${dollars(limits.dollars)} this month. Raise it in Settings to go on."
        else -> null
    }

    /** True from 80% of either limit. */
    fun nearLimit(limits: Limits, paid: Collection<String>, prices: Map<String, Price>): Boolean =
        limits.requests > 0 && paidRequests(paid) >= limits.requests * .8 || limits.dollars > 0 && knownCost(paid, prices) >= limits.dollars * .8

    /** Counts what can be priced, so a missing price for one assistant doesn't switch the limit off for the others. */
    private fun knownCost(paid: Collection<String>, prices: Map<String, Price>) =
        paid.sumOf { id -> val use = uses[id]; val price = prices[id]; if (use == null || price == null) 0.0 else cost(Tokens(use.input, use.output), price) }

    fun toJson(): String = JSONObject().put("month", month).put("uses", JSONObject().apply {
        uses.forEach { (id, u) -> put(id, JSONObject().put("requests", u.requests).put("failed", u.failed).put("input", u.input).put("output", u.output).put("unreported", u.unreported)) }
    }).toString()

    companion object {
        fun cost(tokens: Tokens, price: Price) = ((tokens.input ?: 0) * price.input + (tokens.output ?: 0) * price.output) / 1_000_000
        fun dollars(amount: Double): String = String.format(Locale.US, if (amount < .1) "$%.4f" else "$%.2f", amount)

        /** Reads saved use, starting over when it belongs to an earlier month. */
        fun read(json: String?, month: String): UsageMonth = runCatching {
            val saved = JSONObject(json!!)
            if (saved.getString("month") != month) return UsageMonth(month)
            val uses = saved.getJSONObject("uses")
            UsageMonth(month, uses.keys().asSequence().associateWith { id ->
                uses.getJSONObject(id).let { Use(it.getInt("requests"), it.getInt("failed"), it.getLong("input"), it.getLong("output"), it.getInt("unreported")) }
            })
        }.getOrDefault(UsageMonth(month))
    }
}
