package com.dailykhata.app

import org.junit.Assert.assertThrows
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

    @Test fun customDateRangeIncludesBothBoundaryDates() {
        val zone = ZoneId.of("UTC")
        val first = row(100, "INCOME", at = java.time.Instant.parse("2025-01-01T00:00:00Z").toEpochMilli())
        val middle = row(200, "EXPENSE", at = java.time.Instant.parse("2025-01-15T12:00:00Z").toEpochMilli())
        val last = row(300, "INCOME", at = java.time.Instant.parse("2025-01-31T23:59:59Z").toEpochMilli())
        val outside = row(400, "INCOME", at = java.time.Instant.parse("2025-02-01T00:00:00Z").toEpochMilli())
        assertEquals(listOf(first, middle, last), KhataAnalytics.forDateRange(
            listOf(first, middle, last, outside), LocalDate.of(2025, 1, 1), LocalDate.of(2025, 1, 31), zone
        ))
    }

    @Test fun customDateRangeRejectsReversedDates() {
        assertThrows(IllegalArgumentException::class.java) {
            KhataAnalytics.forDateRange(emptyList(), LocalDate.of(2025, 2, 1), LocalDate.of(2025, 1, 1), ZoneId.of("UTC"))
        }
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

    @Test fun turnoverCountsOnlySuccessfulTaggedBusinessIncome() {
        val rows = listOf(
            KhataTransaction(amountPaise = 10000, kind = "INCOME", paymentMode = "UPI", businessReceipt = true),
            KhataTransaction(amountPaise = 5000, kind = "INCOME", paymentMode = "CASH", businessReceipt = false),
            KhataTransaction(amountPaise = 3000, kind = "INCOME", paymentMode = "CASH", businessReceipt = true, transactionStatus = "PENDING"),
            KhataTransaction(amountPaise = 2000, kind = "UDHAR_TAKEN", paymentMode = "CASH", businessReceipt = true),
            KhataTransaction(amountPaise = 4000, kind = "TRANSFER_IN", paymentMode = "BANK_TRANSFER", businessReceipt = true)
        )
        assertEquals(10000L, KhataAnalytics.businessTurnover(rows))
        assertEquals(10000L, KhataAnalytics.summary(rows).businessTurnoverPaise)
    }

    @Test fun weeklyAndYearlyRangesUseLocalCalendarBoundaries() {
        val zone = ZoneId.of("UTC")
        val monday = row(100, "INCOME", at = java.time.Instant.parse("2025-02-03T00:00:00Z").toEpochMilli())
        val sunday = row(200, "INCOME", at = java.time.Instant.parse("2025-02-09T23:59:59Z").toEpochMilli())
        val nextMonday = row(300, "INCOME", at = java.time.Instant.parse("2025-02-10T00:00:00Z").toEpochMilli())
        assertEquals(listOf(monday, sunday), KhataAnalytics.forWeek(listOf(monday, sunday, nextMonday), LocalDate.of(2025, 2, 5), zone))
        assertEquals(listOf(monday, sunday, nextMonday), KhataAnalytics.forYear(listOf(monday, sunday, nextMonday), 2025, zone))
    }

    @Test fun dashboardUdharSummaryUsesLinkedRepaymentsAndIntegerPaise() {
        val records = listOf(
            UdharRecord(id = 11, partyId = 1, kind = "UDHAR_GIVEN", amountPaise = 10_000),
            UdharRecord(id = 12, partyId = 2, kind = "UDHAR_TAKEN", amountPaise = 5_000)
        )
        val repayments = listOf(
            Repayment(id = 21, udharId = 11, amountPaise = 2_500),
            Repayment(id = 22, udharId = 12, amountPaise = 1_000),
            Repayment(id = 23, udharId = 999, amountPaise = 9_000)
        )
        val summary = KhataAnalytics.udharBalance(records, repayments)
        assertEquals(10_000L, summary.givenPaise)
        assertEquals(5_000L, summary.takenPaise)
        assertEquals(2_500L, summary.recoveredPaise)
        assertEquals(1_000L, summary.paidPaise)
        assertEquals(7_500L, summary.receivablePaise)
        assertEquals(4_000L, summary.payablePaise)
        assertEquals(11_500L, summary.outstandingPaise)
        assertEquals(3_500L, summary.netPaise)
    }

}
