package com.dailykhata.app

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

data class KhataSummary(
    val incomePaise: Long,
    val expensePaise: Long,
    val cashNetPaise: Long,
    val upiNetPaise: Long,
    val udharGivenPaise: Long,
    val udharTakenPaise: Long,
    val recoveredPaise: Long,
    val paidPaise: Long,
    val businessTurnoverPaise: Long
)

data class UdharBalanceSummary(
    val givenPaise: Long,
    val takenPaise: Long,
    val recoveredPaise: Long,
    val paidPaise: Long,
    val receivablePaise: Long,
    val payablePaise: Long
) {
    val outstandingPaise: Long get() = Math.addExact(receivablePaise, payablePaise)
    val netPaise: Long get() = receivablePaise - payablePaise
}

data class PartyLedgerSummary(
    val party: String,
    val udharGivenPaise: Long,
    val udharTakenPaise: Long,
    val recoveredPaise: Long,
    val paidPaise: Long
) {
    val receivablePaise: Long get() = udharGivenPaise - recoveredPaise
    val payablePaise: Long get() = udharTakenPaise - paidPaise
    val netPositionPaise: Long get() = receivablePaise - payablePaise
}

object KhataAnalytics {
    val supportedPaymentModes = listOf("CASH", "UPI", "GOOGLE_PAY", "PHONEPE", "PAYTM", "BANK_TRANSFER", "OTHER")

    private fun sum(rows: List<KhataTransaction>, kind: String): Long =
        rows.asSequence().filter { it.kind == kind && it.transactionStatus == "SUCCESS" }
            .fold(0L) { a, x -> Math.addExact(a, x.amountPaise) }

    fun businessTurnover(rows: List<KhataTransaction>): Long =
        rows.asSequence().filter {
            it.kind == "INCOME" && it.transactionStatus == "SUCCESS" && it.businessReceipt
        }.fold(0L) { total, row -> Math.addExact(total, row.amountPaise) }

    fun forWeek(rows: List<KhataTransaction>, anyDay: LocalDate, zone: ZoneId = ZoneId.systemDefault()): List<KhataTransaction> {
        val monday = anyDay.with(java.time.DayOfWeek.MONDAY)
        return forDateRange(rows, monday, monday.plusDays(6), zone)
    }

    fun forYear(rows: List<KhataTransaction>, year: Int, zone: ZoneId = ZoneId.systemDefault()): List<KhataTransaction> =
        forDateRange(rows, LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31), zone)

    private fun dateOf(row: KhataTransaction, zone: ZoneId): LocalDate =
        Instant.ofEpochMilli(row.createdAt).atZone(zone).toLocalDate()

    fun forDay(rows: List<KhataTransaction>, day: LocalDate, zone: ZoneId = ZoneId.systemDefault()): List<KhataTransaction> =
        rows.filter { dateOf(it, zone) == day }

    fun forMonth(rows: List<KhataTransaction>, month: YearMonth, zone: ZoneId = ZoneId.systemDefault()): List<KhataTransaction> =
        rows.filter { YearMonth.from(dateOf(it, zone)) == month }

    fun forDateRange(rows: List<KhataTransaction>, start: LocalDate, end: LocalDate, zone: ZoneId = ZoneId.systemDefault()): List<KhataTransaction> {
        require(!end.isBefore(start)) { "अंतिम तारीख शुरुआती तारीख से पहले नहीं हो सकती" }
        return rows.filter { val date = dateOf(it, zone); !date.isBefore(start) && !date.isAfter(end) }
    }

    fun summary(rows: List<KhataTransaction>): KhataSummary = KhataSummary(
        incomePaise = sum(rows, "INCOME"),
        expensePaise = sum(rows, "EXPENSE"),
        cashNetPaise = MoneyMath.balance(rows.filter { it.paymentMode == "CASH" }),
        upiNetPaise = MoneyMath.balance(rows.filter { it.paymentMode in setOf("UPI", "GOOGLE_PAY", "PHONEPE", "PAYTM") }),
        udharGivenPaise = sum(rows, "UDHAR_GIVEN"),
        udharTakenPaise = sum(rows, "UDHAR_TAKEN"),
        recoveredPaise = sum(rows, "REPAYMENT_IN"),
        paidPaise = sum(rows, "REPAYMENT_OUT"),
        businessTurnoverPaise = businessTurnover(rows)
    )

    fun partyLedger(rows: List<KhataTransaction>, party: String): PartyLedgerSummary {
        val matching = rows.filter { it.party.trim().equals(party.trim(), ignoreCase = true) }
        return PartyLedgerSummary(
            party = party.trim(),
            udharGivenPaise = sum(matching, "UDHAR_GIVEN"),
            udharTakenPaise = sum(matching, "UDHAR_TAKEN"),
            recoveredPaise = sum(matching, "REPAYMENT_IN"),
            paidPaise = sum(matching, "REPAYMENT_OUT")
        )
    }

    fun udharBalance(records: List<UdharRecord>, repayments: List<Repayment>): UdharBalanceSummary {
        val givenIds = records.filter { it.kind == "UDHAR_GIVEN" }.mapTo(HashSet()) { it.id }
        val takenIds = records.filter { it.kind == "UDHAR_TAKEN" }.mapTo(HashSet()) { it.id }
        fun total(values: Sequence<Long>): Long = values.fold(0L) { acc, amount -> Math.addExact(acc, amount) }
        val given = total(records.asSequence().filter { it.kind == "UDHAR_GIVEN" }.map { it.amountPaise })
        val taken = total(records.asSequence().filter { it.kind == "UDHAR_TAKEN" }.map { it.amountPaise })
        val recovered = total(repayments.asSequence().filter { it.udharId in givenIds }.map { it.amountPaise })
        val paid = total(repayments.asSequence().filter { it.udharId in takenIds }.map { it.amountPaise })
        val receivable = Math.subtractExact(given, recovered).coerceAtLeast(0L)
        val payable = Math.subtractExact(taken, paid).coerceAtLeast(0L)
        return UdharBalanceSummary(given, taken, recovered, paid, receivable, payable)
    }

    fun categoryTotals(rows: List<KhataTransaction>): Map<String, Long> =
        rows.asSequence().filter { it.transactionStatus == "SUCCESS" }
            .groupBy { it.category.ifBlank { "OTHER" } }.mapValues { (_, entries) ->
                entries.fold(0L) { total, row -> Math.addExact(total, row.amountPaise) }
            }

    fun isDuplicateUpi(rows: List<KhataTransaction>, fingerprint: String): Boolean =
        fingerprint.isNotBlank() && rows.any { it.fingerprint == fingerprint }
}
