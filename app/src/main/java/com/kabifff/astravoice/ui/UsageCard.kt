package com.kabifff.astravoice.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.kabifff.astravoice.Usage
import com.kabifff.astravoice.features.Assistants
import com.kabifff.astravoice.features.Limits
import com.kabifff.astravoice.features.Price
import com.kabifff.astravoice.features.UsageMonth

@Composable
private fun NumberField(label: String, value: String, modifier: Modifier = Modifier, onChange: (String) -> Unit) = OutlinedTextField(
    value, { text -> if (text.length <= 10 && text.all { it.isDigit() || it == '.' } && text.count { it == '.' } <= 1) onChange(text) },
    label = { Text(label) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = modifier,
)

private fun plain(number: Double) = if (number == 0.0) "" else number.toBigDecimal().setScale(4, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()

@Composable
fun UsageCard() = Section("Use this month") {
    val context = LocalContext.current
    val month by Usage.month.collectAsState()
    var revision by remember { mutableIntStateOf(0) }
    val prices = remember(revision) { Usage.prices(context) }
    val used = Assistants.answering.filter { (month.uses[it]?.requests ?: 0) > 0 }
    if (used.isEmpty()) Note("No questions yet.")
    used.forEach { id ->
        val use = month.uses.getValue(id)
        Text(id, fontWeight = FontWeight.Bold)
        Note(buildString {
            append("${use.answered} answered")
            if (use.failed > 0) append(", ${use.failed} failed or cancelled")
            if (id in Usage.paid) append(". %,d tokens in, %,d out".format(use.input, use.output))
            if (id in Usage.paid && use.unreported > 0) append(", not counting ${use.unreported} answers without a report")
            append(".")
        })
    }
    val paidUsed = used.any { it in Usage.paid }
    if (paidUsed) Text(month.cost(Usage.paid, prices)?.let { "Estimated cost: ${UsageMonth.dollars(it)}" } ?: "No cost estimate: add the price for each assistant you used.")
    Text("Prices", fontWeight = FontWeight.Bold)
    Note("Dollars per million tokens, from your provider's pricing page for the model you chose. AstraVoice doesn't guess prices.")
    Usage.paid.forEach { id ->
        var input by remember { mutableStateOf(prices[id]?.let { plain(it.input) }.orEmpty()) }
        var output by remember { mutableStateOf(prices[id]?.let { plain(it.output) }.orEmpty()) }
        fun save() { val a = input.toDoubleOrNull(); val b = output.toDoubleOrNull(); Usage.setPrice(context, id, if (a == null || b == null) null else Price(a, b)); revision++ }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumberField("$id in", input, Modifier.weight(1f)) { input = it; save() }
            NumberField("$id out", output, Modifier.weight(1f)) { output = it; save() }
        }
    }
    Text("Monthly limits", fontWeight = FontWeight.Bold)
    Note("For Claude, ChatGPT and Gemini together. When a limit is reached they stop answering until next month. Leave empty for no limit.")
    val saved = remember { Usage.limits(context) }
    var requests by remember { mutableStateOf(if (saved.requests == 0) "" else saved.requests.toString()) }
    var dollars by remember { mutableStateOf(plain(saved.dollars)) }
    fun saveLimits() = Usage.setLimits(context, Limits(requests.toIntOrNull() ?: 0, dollars.toDoubleOrNull() ?: 0.0))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NumberField("Questions", requests, Modifier.weight(1f)) { requests = it.filter(Char::isDigit); saveLimits() }
        NumberField("Dollars", dollars, Modifier.weight(1f)) { dollars = it; saveLimits() }
    }
    if (dollars.isNotEmpty() && Usage.paid.any { it !in prices }) Note("The dollar limit only counts assistants that have a price.")
    if (used.isNotEmpty()) TextButton(onClick = { Usage.reset(context) }) { Text("Reset counts") }
}
