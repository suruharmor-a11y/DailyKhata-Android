package com.dailykhata.app

import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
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
        assertTrue(csv.contains("'  =HYPERLINK("))
        assertTrue(csv.contains("\"\"https://bad.example\"\""))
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


    @Test
    fun csvStreamWritesUtf8BomAndValidUtf8Content() {
        val output = ByteArrayOutputStream()
        val row = KhataTransaction(
            id = 10,
            amountPaise = 5050,
            kind = "INCOME",
            paymentMode = "CASH",
            party = "मोहन",
            note = "हिंदी",
            category = "OTHER",
            createdAt = 3L,
            fingerprint = "stream-test"
        )
        ReportExport.writeCsv(output, listOf(row))
        val bytes = output.toByteArray()
        assertTrue(bytes.size > 3)
        assertEquals(0xEF, bytes[0].toInt() and 0xFF)
        assertEquals(0xBB, bytes[1].toInt() and 0xFF)
        assertEquals(0xBF, bytes[2].toInt() and 0xFF)
        assertTrue(String(bytes, StandardCharsets.UTF_8).contains("मोहन"))
    }

}
