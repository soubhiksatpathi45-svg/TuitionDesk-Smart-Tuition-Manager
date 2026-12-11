package com.example.services

import java.io.ByteArrayOutputStream
import java.io.File

/**
 * Minimal standards-compliant PDF 1.4 writer used strictly as a fallback when Android's native
 * Skia PdfDocument is unavailable (such as in JVM Robolectric tests).
 */
internal object SimplePdfWriter {
    fun writeTextPdf(targetFile: File, lines: List<String>) {
        val streamContent = buildString {
            append("BT\n/F1 12 Tf\n50 780 Td\n16 TL\n")
            lines.forEachIndexed { idx, line ->
                val safe = line
                    .replace("\\", "\\\\")
                    .replace("(", "\\(")
                    .replace(")", "\\)")
                    .replace(Regex("[^\\x20-\\x7E]"), " ")
                if (idx == 0) append("($safe) Tj\n") else append("T* ($safe) Tj\n")
            }
            append("ET\n")
        }.toByteArray(Charsets.US_ASCII)

        val out = ByteArrayOutputStream()
        val offsets = mutableListOf<Int>()

        fun writeStr(s: String) = out.write(s.toByteArray(Charsets.US_ASCII))

        writeStr("%PDF-1.4\n")
        offsets.add(out.size())
        writeStr("1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n")

        offsets.add(out.size())
        writeStr("2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n")

        offsets.add(out.size())
        writeStr("3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents 4 0 R /Resources << /Font << /F1 5 0 R >> >> >>\nendobj\n")

        offsets.add(out.size())
        writeStr("4 0 obj\n<< /Length ${streamContent.size} >>\nstream\n")
        out.write(streamContent)
        writeStr("\nendstream\nendobj\n")

        offsets.add(out.size())
        writeStr("5 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>\nendobj\n")

        val xrefStart = out.size()
        writeStr("xref\n0 ${offsets.size + 1}\n")
        writeStr("0000000000 65535 f \n")
        offsets.forEach { offset ->
            writeStr(String.format("%010d 00000 n \n", offset))
        }
        writeStr("trailer\n<< /Size ${offsets.size + 1} /Root 1 0 R >>\nstartxref\n$xrefStart\n%%EOF\n")
        targetFile.writeBytes(out.toByteArray())
    }
}
