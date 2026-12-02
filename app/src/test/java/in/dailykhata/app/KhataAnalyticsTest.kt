package com.dailykhata.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

class KhataAnalyticsTest {
    private fun row(amount: Long, kind: String, party: String = "Ravi", mode: String = "CASH", at: Long = 1_735_689_600_000L, fingerprint: String = "") =
        KhataTransaction(amountPaise = amount, kind = kind, paymentMode = mode, party = party, createdAt = at, fingerprint = fingerprint)

    @Test fun cashBalanceTreatsUdharGivenAsCashOutAndTakenAsCashIn() {
        val rows = listOf(row(10_000, "INCOME"), row(2_000, "EXPENSE"), row(3_000, "UDHAR_GIVEN"), row(4_000, "UDHAR_TAKEN"))
        assertEquals(9_000L, MoneyMath.balance(rows))
    }

    @Test fun partyLedgerCalculatesRemainingReceivableAndPayable() {
        val rows = listOf(row(5_000, "UDHAR_GIVEN"), row(1_500, "REPAYMENT_IN"), row(2_000, "UDHAR_TAKEN"), row(500, "REPAYMENT_OUT"))
        val ledger = KhataAnalytics.partyLedger(rows, "ravi")
        assertEquals(3_500L, ledger.receivablePaise)
        assertEquals(1_500L, ledger.payablePaise)
        assertEquals(2_000L, ledger.netPositionPaise)
    }

    @Test fun reportsFilterByLocalDayAndMonth() {
        val zone = ZoneId.of("UTC")
        val jan = row(100, "INCOME", at = 1_735_689_600_000L)
        val feb = row(200, "EXPENSE", at = 1_738_368_000_000L)
        assertEquals(1, KhataAnalytics.forDay(listOf(jan, feb), LocalDate.of(2025, 1, 1), zone).size)
        assertEquals(1, KhataAnalytics.forMonth(listOf(jan, feb), YearMonth.of(2025, 2), zone).size)
    }

    @Test fun duplicateUpiFingerprintIsDetectedOnlyWhenPresent() {
        val rows = listOf(row(100, "UPI_REVIEW", fingerprint = "abc"))
        assertTrue(KhataAnalytics.isDuplicateUpi(rows, "abc"))
        assertFalse(KhataAnalytics.isDuplicateUpi(rows, ""))
        assertFalse(KhataAnalytics.isDuplicateUpi(rows, "different"))
    }

    @Test fun supportedPaymentModesIncludeCommonUpiApps() {
        assertTrue(KhataAnalytics.supportedPaymentModes.containsAll(listOf("CASH", "UPI", "GOOGLE_PAY", "PHONEPE", "PAYTM", "BANK_TRANSFER", "OTHER")))
    }
    @Test fun categoryTotalsAreGroupedWithoutFloatingPoint() {
        val rows = listOf(
            KhataTransaction(amountPaise = 125, kind = "EXPENSE", paymentMode = "CASH", category = "किराना"),
            KhataTransaction(amountPaise = 250, kind = "EXPENSE", paymentMode = "CASH", category = "किराना"),
            KhataTransaction(amountPaise = 300, kind = "EXPENSE", paymentMode = "CASH", category = "बिजली")
        )
        assertEquals(375L, KhataAnalytics.categoryTotals(rows)["किराना"])
        assertEquals(300L, KhataAnalytics.categoryTotals(rows)["बिजली"])
    }

}
