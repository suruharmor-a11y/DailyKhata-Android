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

    @Test
    fun csvNeutralizesSpreadsheetFormulaPrefixesInUserFields() {
        val csv = ReportExport.toCsv(
            listOf(
                KhataTransaction(
                    id = 8,
                    amountPaise = 2500,
                    kind = "EXPENSE",
                    paymentMode = "UPI",
                    party = "  =HYPERLINK(\"https://bad.example\")",
                    note = "+cmd|' /C calc'!A0",
                    category = "@SUM(1,1)",
                    createdAt = 1L,
                    fingerprint = "formula-test"
                )
            )
        )
        assertTrue(csv.contains("\"'  =HYPERLINK(\"\"https://bad.example\"\" )\"") ||
            csv.contains("\"'  =HYPERLINK(\"\"https://bad.example\"")"))
        assertTrue(csv.contains("\"'+cmd|'"))
        assertTrue(csv.contains("\"'@SUM(1,1)\""))
    }

    @Test
    fun csvKeepsHindiAndUtf8BomIsWrittenByExportLayer() {
        val csv = ReportExport.toCsv(
            listOf(
                KhataTransaction(
                    id = 9,
                    amountPaise = 100,
                    kind = "INCOME",
                    paymentMode = "CASH",
                    party = "सुरेश मीणा",
                    note = "हिंदी विवरण",
                    category = "OTHER",
                    createdAt = 2L,
                    fingerprint = "hindi-test"
                )
            )
        )
        assertTrue(csv.contains("सुरेश मीणा"))
        assertTrue(csv.contains("हिंदी विवरण"))
    }

}
