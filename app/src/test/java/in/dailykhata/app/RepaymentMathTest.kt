package com.dailykhata.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class RepaymentMathTest {
    @Test fun noPaymentLeavesPendingBalance() {
        assertEquals(10_000L, RepaymentMath.remaining(10_000L, 0L))
        assertEquals("PENDING", RepaymentMath.status(10_000L, 0L))
    }

    @Test fun partialPaymentUpdatesRemainingBalance() {
        assertEquals(6_500L, RepaymentMath.remaining(10_000L, 3_500L))
        assertEquals("PARTIAL", RepaymentMath.status(10_000L, 3_500L))
    }

    @Test fun fullPaymentCompletesRecord() {
        assertEquals(0L, RepaymentMath.remaining(10_000L, 10_000L))
        assertEquals("COMPLETED", RepaymentMath.status(10_000L, 10_000L))
    }

    @Test fun overpaymentIsRejected() {
        assertThrows(IllegalArgumentException::class.java) { RepaymentMath.remaining(10_000L, 10_001L) }
    }

    @Test fun negativePaymentIsRejected() {
        assertThrows(IllegalArgumentException::class.java) { RepaymentMath.remaining(10_000L, -1L) }
    }
}
