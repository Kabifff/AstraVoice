package com.kabifff.astravoice

import com.kabifff.astravoice.features.Limits
import com.kabifff.astravoice.features.Price
import com.kabifff.astravoice.features.Tokens
import com.kabifff.astravoice.features.UsageMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UsageTest {
    private val paid = listOf("Claude", "ChatGPT", "Gemini")
    private fun UsageMonth.asked(id: String, tokens: Tokens?, answered: Boolean = true) = started(id).finished(id, tokens, answered)
    private val month = UsageMonth("2027-01").asked("Claude", Tokens(1_000_000, 500_000)).asked("Claude", null, answered = false)

    @Test fun countsFailuresApart() {
        val use = month.uses.getValue("Claude")
        assertEquals(listOf(2, 1, 1), listOf(use.requests, use.answered, use.failed))
        assertEquals(0, use.unreported)
        assertEquals("billed even though it gave no answer", 7L, UsageMonth("m").asked("Claude", Tokens(3, 7), false).uses.getValue("Claude").output)
        assertEquals(1, UsageMonth("m").asked("Claude", null).uses.getValue("Claude").unreported)
    }
    @Test fun costNeedsEveryPrice() {
        val prices = mapOf("Claude" to Price(3.0, 15.0))
        assertEquals(10.5, month.cost(paid, prices)!!, 1e-9)
        assertNull(month.cost(paid, emptyMap()))
        assertNull(month.asked("Gemini", Tokens(1, 1)).cost(paid, prices))
        assertEquals("$10.50", UsageMonth.dollars(10.5)); assertEquals("$0.0021", UsageMonth.dollars(.0021))
    }
    @Test fun limitsStopAtTheLimitNotAfterIt() {
        assertNull(month.refusal(Limits(3), paid, emptyMap()))
        assertNotNull(month.refusal(Limits(2), paid, emptyMap()))
        assertNull("0 is no limit", month.refusal(Limits(), paid, emptyMap()))
        assertNotNull(month.refusal(Limits(dollars = 10.0), paid, mapOf("Claude" to Price(3.0, 15.0))))
        assertNotNull("an assistant without a price must not switch the limit off",
            month.asked("Gemini", Tokens(1, 1)).refusal(Limits(dollars = 10.0), paid, mapOf("Claude" to Price(3.0, 15.0))))
    }
    @Test fun coffeeTalkIsFree() {
        val free = UsageMonth("m").asked("CoffeeTalk", Tokens(null, 9))
        assertNull(free.refusal(Limits(1), paid, emptyMap()))
        assertEquals(0, free.paidRequests(paid))
        assertEquals(0.0, free.cost(paid, emptyMap())!!, 0.0)
    }
    @Test fun warnsFromEightyPercent() {
        assertFalse(month.nearLimit(Limits(3), paid, emptyMap()))
        assertTrue(month.nearLimit(Limits(2), paid, emptyMap()))
        assertFalse(month.nearLimit(Limits(), paid, emptyMap()))
    }
    @Test fun savesAndStartsOverEachMonth() {
        assertEquals(month, UsageMonth.read(month.toJson(), "2027-01"))
        assertEquals(UsageMonth("2027-02"), UsageMonth.read(month.toJson(), "2027-02"))
        listOf(null, "", "{broken").forEach { assertEquals(UsageMonth("2027-01"), UsageMonth.read(it, "2027-01")) }
    }
}
