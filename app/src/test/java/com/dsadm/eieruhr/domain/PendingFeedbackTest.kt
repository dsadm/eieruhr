package com.dsadm.eieruhr.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PendingFeedbackTest {
    private val cookedAt = 1_000_000_000L
    private val pending = PendingFeedback(Doneness.SOFT, cookedAt)

    @Test
    fun doesNotAskRightAfterTheAlarm() {
        assertFalse(pending.isDue(cookedAt))
        assertFalse(pending.isDue(cookedAt + PendingFeedback.MIN_AGE_MILLIS - 1))
    }

    @Test
    fun asksOnceTheEggIsProbablyEaten() {
        assertTrue(pending.isDue(cookedAt + PendingFeedback.MIN_AGE_MILLIS))
        assertTrue(pending.isDue(cookedAt + 7 * 24 * 3_600_000L))
    }

    @Test
    fun aClockSetBackDoesNotBlockTheQuestion() {
        assertTrue(pending.isDue(cookedAt - 1))
    }
}
