package com.example.services

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.entity.PaymentMethod
import com.example.data.repository.PaymentReceiptData
import com.example.utils.DateUtils
import com.example.utils.MoneyUtils
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

object PdfReceiptService {

    /**
     * Generates a professional printable PDF receipt and returns the saved File.
     */
    fun generateReceiptPdf(context: Context, data: PaymentReceiptData, outputFile: File? = null): File {
        val receiptsDir = File(context.filesDir, "receipts").apply { mkdirs() }
        val safeReceiptNo = data.payment.receiptNumber.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val targetFile = outputFile ?: File(receiptsDir, "Receipt_$safeReceiptNo.pdf")

        try {
            val document = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4 in points
            val page = document.startPage(pageInfo)
            drawReceiptPage(page.canvas, data)
            document.finishPage(page)

            FileOutputStream(targetFile).use { fos ->
                document.writeTo(fos)
            }
            document.close()
        } catch (_: Throwable) {
            writeFallbackReceiptPdf(targetFile, data)
        }
        return targetFile
    }

    private fun writeFallbackReceiptPdf(targetFile: File, data: PaymentReceiptData) {
        val currency = if (data.settings.currencySymbol == "₹") "Rs." else data.settings.currencySymbol
        val lines = buildList {
            add("TUITIONDESK - PAYMENT RECEIPT")
            if (data.settings.centreName.isNotBlank()) add(data.settings.centreName)
            if (data.settings.teacherName.isNotBlank()) add("Teacher: ${data.settings.teacherName}")
            add("Receipt No: ${data.payment.receiptNumber}")
            add("Date: ${DateUtils.formatDisplayDate(data.payment.paymentDate, data.settings.dateFormat)}")
            add("Student: ${data.payment.studentName}")
            add("Payment Method: ${PaymentMethod.fromCode(data.payment.paymentMethod).label}")
            data.allocations.forEach { a ->
                add("Month: ${DateUtils.monthYearLabel(a.feeMonth, a.feeYear)} - ${MoneyUtils.formatPaise(a.allocatedAmountPaise, currency, true)}")
            }
            add("Previous Outstanding: ${MoneyUtils.formatPaise(data.payment.previousOutstandingPaise, currency, true)}")
            add("Amount Paid: ${MoneyUtils.formatPaise(data.payment.amountPaise, currency, true)}")
            add("Remaining Balance: ${MoneyUtils.formatPaise(data.payment.remainingOutstandingPaise, currency, true)}")
            add("Thank you for your payment.")
        }
        SimplePdfWriter.writeTextPdf(targetFile, lines)
    }

    private fun drawReceiptPage(canvas: Canvas, data: PaymentReceiptData) {
        val currency = data.settings.currencySymbol
        val datePattern = data.settings.dateFormat

        val navyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#14213D") }
        val bluePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#2563EB") }
        val lightBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F5F7FB") }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D1D5DB")
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E5E7EB")
            textSize = 11f
        }
        val headingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#14213D")
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6B7280")
            textSize = 11f
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111827")
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111827")
            textSize = 11.5f
        }
        val rightValuePaint = Paint(valuePaint).apply { textAlign = Paint.Align.RIGHT }
        val rightBodyPaint = Paint(bodyPaint).apply { textAlign = Paint.Align.RIGHT }

        // Header banner
        canvas.drawRect(0f, 0f, 595f, 118f, navyPaint)
        canvas.drawRect(0f, 118f, 595f, 124f, bluePaint)

        canvas.drawText("TUITIONDESK", 40f, 44f, titlePaint)
        val centre = data.settings.centreName.ifBlank { "Fee Payment Receipt" }
        canvas.drawText(centre, 40f, 66f, subtitlePaint)

        val teacherLine = buildString {
            if (data.settings.teacherName.isNotBlank()) append(data.settings.teacherName)
            if (data.settings.phone.isNotBlank()) {
                if (isNotEmpty()) append("  |  ")
                append(data.settings.phone)
            }
        }
        if (teacherLine.isNotBlank()) {
            canvas.drawText(teacherLine, 40f, 84f, subtitlePaint)
        }
        if (data.settings.address.isNotBlank()) {
            canvas.drawText(data.settings.address.take(80), 40f, 100f, subtitlePaint)
        }

        // Receipt Meta Box (right-aligned in header)
        val rightHeaderPaint = Paint(subtitlePaint).apply { textAlign = Paint.Align.RIGHT }
        val rightBoldWhite = Paint(titlePaint).apply {
            textSize = 14f
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("RECEIPT NO.", 555f, 40f, rightHeaderPaint)
        canvas.drawText(data.payment.receiptNumber, 555f, 60f, rightBoldWhite)
        canvas.drawText(
            "Date: ${DateUtils.formatDisplayDate(data.payment.paymentDate, datePattern)}",
            555f,
            82f,
            rightHeaderPaint
        )
        if (data.payment.isReversed) {
            val redBadge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#DC2626")
                textSize = 12f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText("STATUS: REVERSED", 555f, 102f, redBadge)
        }

        // Student Info Card
        var y = 152f
        canvas.drawRoundRect(40f, y, 555f, y + 96f, 8f, 8f, lightBgPaint)
        canvas.drawRoundRect(40f, y, 555f, y + 96f, 8f, 8f, borderPaint)

        canvas.drawText("STUDENT DETAILS", 56f, y + 22f, headingPaint)
        canvas.drawText("Student Name", 56f, y + 44f, labelPaint)
        canvas.drawText(data.payment.studentName, 160f, y + 44f, valuePaint)

        if (data.payment.studentClass.isNotBlank()) {
            canvas.drawText("Class / Grade", 340f, y + 44f, labelPaint)
            canvas.drawText(data.payment.studentClass, 430f, y + 44f, valuePaint)
        }

        if (data.payment.guardianName.isNotBlank()) {
            canvas.drawText("Guardian", 56f, y + 66f, labelPaint)
            canvas.drawText(data.payment.guardianName, 160f, y + 66f, bodyPaint)
        }
        if (data.payment.studentPhone.isNotBlank()) {
            canvas.drawText("Phone", 340f, y + 66f, labelPaint)
            canvas.drawText(data.payment.studentPhone, 430f, y + 66f, bodyPaint)
        }
        canvas.drawText("Payment Mode", 56f, y + 86f, labelPaint)
        canvas.drawText(
            PaymentMethod.fromCode(data.payment.paymentMethod).label,
            160f,
            y + 86f,
            valuePaint
        )

        // Allocated Fee Months Table
        y += 126f
        canvas.drawText("FEE BREAKDOWN", 40f, y, headingPaint)
        y += 14f
        canvas.drawRect(40f, y, 555f, y + 28f, navyPaint)
        val tableHeaderWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val tableHeaderRight = Paint(tableHeaderWhite).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("Fee Month", 56f, y + 18f, tableHeaderWhite)
        canvas.drawText("Allocated Amount", 539f, y + 18f, tableHeaderRight)
        y += 28f

        for (alloc in data.allocations) {
            canvas.drawRect(40f, y, 555f, y + 28f, borderPaint)
            canvas.drawText(
                DateUtils.monthYearLabel(alloc.feeMonth, alloc.feeYear),
                56f,
                y + 18f,
                bodyPaint
            )
            canvas.drawText(
                MoneyUtils.formatPaise(alloc.allocatedAmountPaise, currency, true),
                539f,
                y + 18f,
                rightBodyPaint
            )
            y += 28f
        }

        // Totals Summary Box
        y += 24f
        canvas.drawRoundRect(250f, y, 555f, y + 114f, 8f, 8f, lightBgPaint)
        canvas.drawRoundRect(250f, y, 555f, y + 114f, 8f, 8f, borderPaint)

        canvas.drawText("Previous Outstanding", 266f, y + 26f, labelPaint)
        canvas.drawText(
            MoneyUtils.formatPaise(data.payment.previousOutstandingPaise, currency, true),
            539f,
            y + 26f,
            rightBodyPaint
        )

        val greenPaint = Paint(rightValuePaint).apply {
            color = Color.parseColor("#16A34A")
            textSize = 14f
        }
        canvas.drawText("Amount Paid", 266f, y + 58f, headingPaint)
        canvas.drawText(
            MoneyUtils.formatPaise(data.payment.amountPaise, currency, true),
            539f,
            y + 58f,
            greenPaint
        )

        canvas.drawLine(266f, y + 72f, 539f, y + 72f, borderPaint)

        canvas.drawText("Remaining Balance", 266f, y + 96f, headingPaint)
        canvas.drawText(
            MoneyUtils.formatPaise(data.payment.remainingOutstandingPaise, currency, true),
            539f,
            y + 96f,
            rightValuePaint
        )

        if (data.payment.note.isNotBlank()) {
            y += 136f
            canvas.drawText("Note: ${data.payment.note}", 40f, y, labelPaint)
        }

        if (data.payment.isReversed && !data.payment.reversalReason.isNullOrBlank()) {
            y += 24f
            val redText = Paint(bodyPaint).apply { color = Color.parseColor("#DC2626") }
            canvas.drawText("Reversal Reason: ${data.payment.reversalReason}", 40f, y, redText)
        }

        // Footer
        canvas.drawLine(40f, 770f, 555f, 770f, borderPaint)
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#14213D")
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val footerSub = Paint(labelPaint).apply { textAlign = Paint.Align.CENTER }
        canvas.drawText("Thank you for your payment.", 297.5f, 794f, footerPaint)
        canvas.drawText("Generated offline by TuitionDesk — Your Tuition, Organized.", 297.5f, 814f, footerSub)
    }

    fun sharePdfFile(context: Context, file: File, title: String = "Share Receipt PDF") {
        try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, title)
                // Required on MIUI/HyperOS, ColorOS, Realme UI & FuntouchOS so target apps (e.g. WhatsApp) receive URI read permission cleanly
                clipData = ClipData.newRawUri(title, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, title).apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (context !is android.app.Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(chooser)
        } catch (_: Exception) {
            Toast.makeText(context, "No compatible app found to share this PDF.", Toast.LENGTH_SHORT).show()
        }
    }

    fun printPdfFile(context: Context, file: File, jobName: String) {
        try {
            val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            if (printManager == null) {
                Toast.makeText(context, "Print service is not available on this device.", Toast.LENGTH_SHORT).show()
                return
            }
            val adapter = object : PrintDocumentAdapter() {
                override fun onLayout(
                    oldAttributes: PrintAttributes?,
                    newAttributes: PrintAttributes,
                    cancellationSignal: CancellationSignal?,
                    callback: LayoutResultCallback,
                    extras: Bundle?
                ) {
                    if (cancellationSignal?.isCanceled == true) {
                        callback.onLayoutCancelled()
                        return
                    }
                    val info = PrintDocumentInfo.Builder(file.name)
                        .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                        .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                        .build()
                    callback.onLayoutFinished(info, true)
                }

                override fun onWrite(
                    pages: Array<out PageRange>?,
                    destination: ParcelFileDescriptor,
                    cancellationSignal: CancellationSignal?,
                    callback: WriteResultCallback
                ) {
                    try {
                        FileInputStream(file).use { input ->
                            FileOutputStream(destination.fileDescriptor).use { output ->
                                input.copyTo(output)
                            }
                        }
                        callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                    } catch (e: Exception) {
                        callback.onWriteFailed(e.message)
                    }
                }
            }
            printManager.print(jobName, adapter, PrintAttributes.Builder().build())
        } catch (_: Exception) {
            Toast.makeText(context, "Unable to start system print service on this device.", Toast.LENGTH_SHORT).show()
        }
    }
}
