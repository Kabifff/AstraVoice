package com.kabifff.astravoice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.TimeUnit

class RoundtableTest {
    private fun finish(what: () -> Boolean) { val end = System.nanoTime() + 5_000_000_000; while (!what()) { check(System.nanoTime() < end) { "timed out" }; Thread.sleep(5) } }

    @Test fun asksEveryoneAtOnceAndKeepsGoingWhenOneFails() {
        val together = CyclicBarrier(3); val told = CountDownLatch(3)
        Roundtable.ask(listOf("Claude", "Gemini", "ChatGPT"), "q", { name ->
            together.await(5, TimeUnit.SECONDS) // Only passes if all three run at the same time.
            if (name == "Gemini") error("No key") else "$name answer"
        }) { told.countDown() }
        assertTrue(told.await(5, TimeUnit.SECONDS))
        val round = Roundtable.round.value
        assertTrue(round.finished)
        assertEquals(listOf("Claude answer", null, "ChatGPT answer"), round.seats.map { it.answer })
        assertEquals("No key", round.seats[1].problem)
    }
    @Test fun lateAnswerDoesNotLandUnderANewerQuestion() {
        val release = CountDownLatch(1); val late = CountDownLatch(1)
        Roundtable.ask(listOf("Claude"), "first", { release.await(5, TimeUnit.SECONDS); "stale" }) { late.countDown() }
        Roundtable.ask(listOf("Claude"), "second", { "fresh" })
        finish { Roundtable.round.value.finished }
        release.countDown(); late.await(5, TimeUnit.SECONDS)
        assertEquals("fresh", Roundtable.round.value.seats.single().answer)
    }
    @Test fun needsSomeone() { assertThrows(IllegalArgumentException::class.java) { Roundtable.ask(emptyList(), "q", { "" }) } }
}
