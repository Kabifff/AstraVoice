package com.kabifff.astravoice

import android.content.Context
import com.kabifff.astravoice.features.Assistants
import com.kabifff.astravoice.features.Limits
import com.kabifff.astravoice.features.Price
import com.kabifff.astravoice.features.Tokens
import com.kabifff.astravoice.features.UsageMonth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.time.YearMonth

/** Counts requests on this phone and enforces the user's limits. Never records what was asked. */
object Usage {
    val paid = Assistants.answering - Assistants.COFFEETALK
    private val live = MutableStateFlow(UsageMonth(""))
    val month: StateFlow<UsageMonth> = live

    private fun prefs(context: Context) = context.getSharedPreferences("usage", Context.MODE_PRIVATE)

    @Synchronized fun load(context: Context): UsageMonth {
        val now = YearMonth.now().toString()
        if (live.value.month != now) live.value = UsageMonth.read(prefs(context).getString("current", null), now)
        return live.value
    }

    @Synchronized private fun change(context: Context, how: (UsageMonth) -> UsageMonth) {
        live.value = how(load(context))
        prefs(context).edit().putString("current", live.value.toJson()).apply()
    }

    /** Counted before it is sent, so questions asked at the same moment can't slip past the limit together. */
    @Synchronized fun begin(context: Context, assistant: String) {
        if (assistant in paid) load(context).refusal(limits(context), paid, prices(context))?.let { throw IllegalStateException(it) }
        change(context) { it.started(assistant) }
    }

    fun end(context: Context, assistant: String, tokens: Tokens?, answered: Boolean) = change(context) { it.finished(assistant, tokens, answered) }
    fun reset(context: Context) = change(context) { UsageMonth(it.month) }

    fun overBudget(context: Context) = load(context).refusal(limits(context), paid, prices(context)) != null

    fun limits(context: Context) = prefs(context).let { Limits(it.getInt("limit_requests", 0), it.getFloat("limit_dollars", 0f).toDouble()) }
    fun setLimits(context: Context, limits: Limits) = prefs(context).edit().putInt("limit_requests", limits.requests).putFloat("limit_dollars", limits.dollars.toFloat()).apply()

    fun price(context: Context, assistant: String): Price? = prefs(context).let {
        if (!it.contains("price_in_$assistant") || !it.contains("price_out_$assistant")) null
        else Price(it.getFloat("price_in_$assistant", 0f).toDouble(), it.getFloat("price_out_$assistant", 0f).toDouble())
    }
    fun setPrice(context: Context, assistant: String, price: Price?) = prefs(context).edit().apply {
        if (price == null) { remove("price_in_$assistant"); remove("price_out_$assistant") }
        else { putFloat("price_in_$assistant", price.input.toFloat()); putFloat("price_out_$assistant", price.output.toFloat()) }
    }.apply()
    fun prices(context: Context): Map<String, Price> = paid.mapNotNull { id -> price(context, id)?.let { id to it } }.toMap()
}
