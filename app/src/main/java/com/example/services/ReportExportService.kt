package com.example.services

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.utils.DateUtils
import java.io.File
import java.io.FileOutputStream

data class ReportTableData(
    val title: String,
    val subtitle: String,
    val summaryPairs: List<Pair<String, String>>,
    val headers: List<String>,
    val rows: List<List<String>>
)

object ReportExportService {

    fun exportToCsv(context: Context, report: ReportTableData, filePrefix: String): File {
        val dir = File(context.filesDir, "reports").apply { mkdirs() }
        val safeName = filePrefix.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val file = File(dir, "${safeName}_${DateUtils.todayIso()}.csv")
        val sb = StringBuilder()
        sb.appendLine(csvEscape(report.title))
        sb.appendLine(csvEscape(report.subtitle))
        sb.appendLine()
        for ((k, v) in report.summaryPairs) {
            sb.appendLine("${csvEscape(k)},${csvEscape(v)}")
        }
        sb.appendLine()
        sb.appendLine(report.headers.joinToString(",") { csvEscape(it) })
        for (row in report.rows) {
            sb.appendLine(row.joinToString(",") { csvEscape(it) })
        }
        file.writeText(sb.toString(), Charsets.UTF_8)
        return file
    }

    fun exportToPdf(context: Context, report: ReportTableData, filePrefix: String): File {
        val dir = File(context.filesDir, "reports").apply { mkdirs() }
        val safeName = filePrefix.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val file = File(dir, "${safeName}_${DateUtils.todayIso()}.pdf")

        try {
            val document = PdfDocument()
            val pageWidth = 595
            val pageHeight = 842
            val margin = 36f
            val contentWidth = pageWidth - margin * 2

            val navyBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#14213D") }
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 18f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#E5E7EB")
                textSize = 10.5f
            }
            val summaryLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#6B7280")
                textSize = 10f
            }
            val summaryValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#111827")
                textSize = 11.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val headerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#2563EB") }
            val headerText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 9.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val rowText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#111827")
                textSize = 9.5f
            }
            val altRowBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F5F7FB") }
            val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#E5E7EB")
                strokeWidth = 0.8f
            }

            var pageNumber = 1
            var page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            var canvas = page.canvas

            canvas.drawRect(0f, 0f, pageWidth.toFloat(), 84f, navyBg)
            canvas.drawText("TUITIONDESK — ${report.title}", margin, 36f, titlePaint)
            canvas.drawText(report.subtitle, margin, 58f, subtitlePaint)

            var y = 106f

            if (report.summaryPairs.isNotEmpty()) {
                val cols = report.summaryPairs.size.coerceAtMost(3)
                val colWidth = contentWidth / cols
                report.summaryPairs.chunked(3).forEach { chunk ->
                    chunk.forEachIndexed { idx, (label, value) ->
                        val x = margin + idx * colWidth
                        canvas.drawText(label, x, y, summaryLabelPaint)
                        canvas.drawText(value, x, y + 15f, summaryValuePaint)
                    }
                    y += 36f
                }
                y += 6f
            }

            val colCount = report.headers.size.coerceAtLeast(1)
            val colWidth = contentWidth / colCount

            fun drawTableHeader() {
                canvas.drawRect(margin, y, pageWidth - margin, y + 24f, headerBg)
                report.headers.forEachIndexed { idx, h ->
                    canvas.drawText(h.take(18), margin + idx * colWidth + 4f, y + 15f, headerText)
                }
                y += 24f
            }

            drawTableHeader()

            report.rows.forEachIndexed { rowIdx, row ->
                if (y > pageHeight - 60f) {
                    document.finishPage(page)
                    pageNumber++
                    page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                    canvas = page.canvas
                    y = 44f
                    drawTableHeader()
                }
                if (rowIdx % 2 == 1) {
                    canvas.drawRect(margin, y, pageWidth - margin, y + 22f, altRowBg)
                }
                row.forEachIndexed { idx, cell ->
                    canvas.drawText(cell.take(22), margin + idx * colWidth + 4f, y + 14f, rowText)
                }
                canvas.drawLine(margin, y + 22f, pageWidth - margin, y + 22f, linePaint)
                y += 22f
            }

            document.finishPage(page)
            FileOutputStream(file).use { document.writeTo(it) }
            document.close()
        } catch (_: Throwable) {
            val lines = buildList {
                add("TUITIONDESK - ${report.title}")
                add(report.subtitle)
                report.summaryPairs.forEach { (k, v) -> add("$k: $v") }
                add(report.headers.joinToString(" | "))
                report.rows.take(40).forEach { row -> add(row.joinToString(" | ")) }
            }
            SimplePdfWriter.writeTextPdf(file, lines)
        }
        return file
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newRawUri(chooserTitle, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, chooserTitle).apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (context !is android.app.Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(chooser)
        } catch (_: Exception) {
            Toast.makeText(context, "No compatible app found to share this file.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun csvEscape(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }
}
