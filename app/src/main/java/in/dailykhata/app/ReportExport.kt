package com.dailykhata.app

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import java.io.OutputStreamWriter
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ReportExport {
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT)

    private fun csv(value: String): String {
        // Prevent spreadsheet formula execution when user-entered text begins with
        // =, +, -, or @ (including values preceded by whitespace).
        val first = value.trimStart().firstOrNull()
        val safeValue = if (first == '=' || first == '+' || first == '-' || first == '@') "'$value" else value
        return "\"" + safeValue.replace("\"", "\"\"").replace("\r", " ").replace("\n", " ") + "\""
    }

    fun toCsv(rows: List<KhataTransaction>): String = buildString {
        appendLine("id,date,type,category,party,note,payment_mode,amount_inr")
        rows.sortedBy { it.createdAt }.forEach { row ->
            val fields = listOf(
                row.id.toString(),
                dateFormat.format(Date(row.createdAt)),
                row.kind,
                row.category,
                row.party,
                row.note,
                row.paymentMode,
                String.format(Locale.ROOT, "%.2f", row.amountPaise / 100.0)
            )
            appendLine(fields.joinToString(",") { csv(it) })
        }
    }

    fun writeCsv(context: Context, uri: Uri, rows: List<KhataTransaction>) {
        val output = context.contentResolver.openOutputStream(uri)
            ?: error("CSV file could not be opened")
        writeCsv(output, rows)
    }

    fun writeCsv(output: OutputStream, rows: List<KhataTransaction>) {
        OutputStreamWriter(output, StandardCharsets.UTF_8).use { writer ->
            writer.write("\uFEFF")
            writer.write(toCsv(rows))
            writer.flush()
        }
    }

    fun writePdf(context: Context, uri: Uri, rows: List<KhataTransaction>) {
        val output = context.contentResolver.openOutputStream(uri)
            ?: error("PDF file could not be opened")
        output.use { writePdf(it, rows) }
    }

    fun writePdf(output: OutputStream, rows: List<KhataTransaction>) {
        val document = PdfDocument()
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 18f
        }
        // Android's sans-serif family has system fallback for Devanagari glyphs.
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            textSize = 9f
        }
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 9f
        }
        val sorted = rows.sortedBy { it.createdAt }
        val pageSize = 42
        val pages = maxOf(1, (sorted.size + pageSize - 1) / pageSize)
        try {
            for (pageNumber in 0 until pages) {
                val page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNumber + 1).create())
                val canvas = page.canvas
                canvas.drawText("DailyKhata - Transaction Report", 32f, 42f, titlePaint)
                canvas.drawText("Generated: ${dateFormat.format(Date())}", 32f, 60f, bodyPaint)
                val yHeader = 88f
                canvas.drawText("Date", 32f, yHeader, headerPaint)
                canvas.drawText("Type", 125f, yHeader, headerPaint)
                canvas.drawText("Party / Note", 215f, yHeader, headerPaint)
                canvas.drawText("Mode", 435f, yHeader, headerPaint)
                canvas.drawText("Amount (INR)", 495f, yHeader, headerPaint)
                val start = pageNumber * pageSize
                val end = minOf(sorted.size, start + pageSize)
                var y = 108f
                for (index in start until end) {
                    val row = sorted[index]
                    val partyText = (row.party.ifBlank { row.note }).take(34)
                    canvas.drawText(dateFormat.format(Date(row.createdAt)).take(16), 32f, y, bodyPaint)
                    canvas.drawText(row.kind.take(14), 125f, y, bodyPaint)
                    canvas.drawText(partyText, 215f, y, bodyPaint)
                    canvas.drawText(row.paymentMode.take(10), 435f, y, bodyPaint)
                    canvas.drawText(String.format(Locale.ROOT, "%.2f", row.amountPaise / 100.0), 495f, y, bodyPaint)
                    y += 16f
                }
                canvas.drawText("Page ${pageNumber + 1} of $pages  •  Records: ${sorted.size}", 32f, 820f, bodyPaint)
                document.finishPage(page)
            }
            document.writeTo(output)
        } finally {
            document.close()
        }
    }
}
