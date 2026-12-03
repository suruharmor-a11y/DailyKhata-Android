package com.dailykhata.app

import org.junit.Assert.assertTrue
import org.junit.Test

class ReportExportTest {
    @Test
    fun csvContainsAllFieldsAndEscapesQuotesAndCommas() {
        val csv = ReportExport.toCsv(
            listOf(
                KhataTransaction(
                    id = 7,
                    amountPaise = 12345,
                    kind = "INCOME",
                    paymentMode = "UPI",
                    party = "राम, श्याम",
                    note = "किराया \"जनवरी\"",
                    category = "RENT",
                    createdAt = 0L,
                    fingerprint = "test"
                )
            )
        )
        assertTrue(csv.startsWith("id,date,type,category,party,note,payment_mode,amount_inr"))
        assertTrue(csv.contains("\"राम, श्याम\""))
        assertTrue(csv.contains("\"किराया \"\"जनवरी\"\"\""))
        assertTrue(csv.endsWith("\"123.45\"\n"))
    }

    @Test
    fun csvExportsEmptyLedgerWithHeader() {
        assertTrue(ReportExport.toCsv(emptyList()).lines().first() ==
            "id,date,type,category,party,note,payment_mode,amount_inr")
    }
}
