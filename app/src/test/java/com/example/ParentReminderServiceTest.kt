package com.example

import com.example.data.entity.InvoiceWithDetails
import com.example.data.entity.StudentEntity
import com.example.data.entity.TeacherSettings
import com.example.services.ParentReminderService
import com.example.services.ReminderTemplateStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ParentReminderServiceTest {

    @Test
    fun normalizePhoneForWhatsApp_handlesIndianAndInternationalNumbers() {
        assertEquals("919876543210", ParentReminderService.normalizePhoneForWhatsApp("9876543210"))
        assertEquals("919876543210", ParentReminderService.normalizePhoneForWhatsApp("098765 43210"))
        assertEquals("919876543210", ParentReminderService.normalizePhoneForWhatsApp("+91 98765-43210"))
        assertEquals("14155552671", ParentReminderService.normalizePhoneForWhatsApp("+1 (415) 555-2671"))
        assertEquals("", ParentReminderService.normalizePhoneForWhatsApp("123"))
    }

    @Test
    fun normalizePhoneForSms_preservesLeadingPlusAndDigits() {
        assertEquals("+919876543210", ParentReminderService.normalizePhoneForSms("+91 98765-43210"))
        assertEquals("9876543210", ParentReminderService.normalizePhoneForSms("98765 43210"))
    }

    @Test
    fun buildDueSummaries_consolidatesMultiplePendingInvoicesPerStudent() {
        val student = StudentEntity(
            id = 1L,
            name = "Aarav Sharma",
            admissionDate = "2026-01-01",
            monthlyFeePaise = 150000L,
            phone = "9000011111",
            guardianName = "Rajesh Sharma",
            guardianPhone = "9876543210",
            classGrade = "Class 10",
            createdAt = "2026-01-01T10:00:00",
            updatedAt = "2026-01-01T10:00:00"
        )
        val inv1 = InvoiceWithDetails(
            id = 10L,
            studentId = 1L,
            studentName = "Aarav Sharma",
            studentClass = "Class 10",
            studentActive = true,
            feeMonth = 2,
            feeYear = 2026,
            originalAmountPaise = 150000L,
            discountPaise = 0L,
            adjustmentPaise = 0L,
            finalPayablePaise = 150000L,
            dueDate = "2026-02-10",
            notes = "",
            allocatedPaidPaise = 50000L
        )
        val inv2 = InvoiceWithDetails(
            id = 11L,
            studentId = 1L,
            studentName = "Aarav Sharma",
            studentClass = "Class 10",
            studentActive = true,
            feeMonth = 3,
            feeYear = 2026,
            originalAmountPaise = 150000L,
            discountPaise = 0L,
            adjustmentPaise = 0L,
            finalPayablePaise = 150000L,
            dueDate = "2026-03-10",
            notes = "",
            allocatedPaidPaise = 0L
        )

        val summaries = ParentReminderService.buildDueSummaries(
            students = listOf(student),
            invoices = listOf(inv1, inv2),
            todayIso = "2026-03-15"
        )

        assertEquals(1, summaries.size)
        val summary = summaries.first()
        assertEquals(250000L, summary.totalDuePaise)
        assertEquals("9000011111", summary.preferredPhone)
        assertTrue(summary.isOverdue)
        assertEquals("Feb 26, Mar 26", summary.monthsSummary)

        val settings = TeacherSettings(
            teacherName = "Soubhik Sir",
            centreName = "Bright Tuition",
            customReminderTemplate = "Hi {student_name}, pay {due_amount} ({months}) by {due_date} - {teacher_name}"
        )
        val politeMsg = ParentReminderService.generateMessage(summary, settings, ReminderTemplateStyle.POLITE)
        assertTrue(politeMsg.contains("Dear Aarav Sharma"))
        val customMsg = ParentReminderService.generateMessage(summary, settings, ReminderTemplateStyle.CUSTOM)
        assertTrue(customMsg.contains("Aarav Sharma"))
        assertTrue(customMsg.contains("2,500"))
        assertTrue(customMsg.contains("Feb 26, Mar 26"))
        assertTrue(customMsg.contains("Soubhik Sir"))
    }
}
