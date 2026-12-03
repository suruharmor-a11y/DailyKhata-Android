package com.dailykhata.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets

@RunWith(AndroidJUnit4::class)
class ReportPdfInstrumentationTest {
    @Test
    fun pdfExportProducesValidPdfDocument() {
        val output = ByteArrayOutputStream()
        ReportExport.writePdf(
            output,
            listOf(
                KhataTransaction(
                    amountPaise = 50000,
                    kind = "INCOME",
                    paymentMode = "CASH",
                    party = "Test Party",
                    note = "Test record",
                    createdAt = 1L,
                    fingerprint = "pdf-test"
                )
            )
        )
        val signature = String(output.toByteArray().copyOfRange(0, 5), StandardCharsets.US_ASCII)
        assertTrue(signature.startsWith("%PDF-"))
        assertTrue(output.size() > 500)
    }
}
