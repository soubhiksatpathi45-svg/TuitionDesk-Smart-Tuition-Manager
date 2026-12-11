package com.example.services

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.data.entity.InvoiceWithDetails
import com.example.data.entity.StudentEntity
import com.example.data.entity.TeacherSettings
import com.example.utils.DateUtils
import com.example.utils.MoneyUtils
import java.net.URLEncoder

enum class ReminderTemplateStyle(val label: String) {
    POLITE("Polite"),
    DUE_SOON("Gentle"),
    OVERDUE("Overdue"),
    SHORT_SMS("Short SMS"),
    HINGLISH("Hinglish"),
    CUSTOM("My Template")
}

data class ParentDueSummary(
    val studentId: Long,
    val studentName: String,
    val classGrade: String,
    val guardianName: String,
    val guardianPhone: String,
    val studentPhone: String,
    val pendingInvoices: List<InvoiceWithDetails>,
    val totalDuePaise: Long,
    val earliestDueDate: String,
    val isOverdue: Boolean
) {
    val preferredPhone: String
        get() = studentPhone.ifBlank { guardianPhone }.trim()

    val preferredRecipientLabel: String
        get() = when {
            studentPhone.isNotBlank() -> "$studentName (Student)"
            guardianPhone.isNotBlank() && guardianName.isNotBlank() -> "$guardianName (Guardian)"
            guardianPhone.isNotBlank() -> "Parent / Guardian"
            else -> "No phone saved"
        }

    val monthsSummary: String
        get() = pendingInvoices
            .sortedWith(compareBy<InvoiceWithDetails> { it.feeYear }.thenBy { it.feeMonth })
            .joinToString(", ") { DateUtils.monthShortLabel(it.feeMonth, it.feeYear) }
}

data class ReminderDispatchResult(
    val launched: Boolean,
    val message: String
)

/**
 * Generates customized fee reminder messages for students and launches WhatsApp or SMS
 * using zero-permission standard Android Intents (strictly compliant with Google Play SMS policies).
 */
object ParentReminderService {

    const val DEFAULT_CUSTOM_TEMPLATE =
        "Hello {student_name}, this is a gentle reminder from {centre_name} that your tuition fee of {due_amount} ({months}) is pending (Due: {due_date}). Kindly clear it at your convenience. Thank you! - {teacher_name}"

    fun buildDueSummaries(
        students: List<StudentEntity>,
        invoices: List<InvoiceWithDetails>,
        todayIso: String = DateUtils.todayIso()
    ): List<ParentDueSummary> {
        val studentMap = students.associateBy { it.id }
        val pendingByStudent = invoices
            .filter { it.remainingBalancePaise > 0L }
            .groupBy { it.studentId }

        return pendingByStudent.map { (studentId, invList) ->
            val stu = studentMap[studentId]
            val sorted = invList.sortedWith(
                compareBy<InvoiceWithDetails> { it.dueDate }
                    .thenBy { it.feeYear }
                    .thenBy { it.feeMonth }
            )
            val earliestDue = sorted.firstOrNull()?.dueDate ?: todayIso
            val totalDue = sorted.sumOf { it.remainingBalancePaise }
            ParentDueSummary(
                studentId = studentId,
                studentName = stu?.name ?: sorted.first().studentName,
                classGrade = stu?.classGrade ?: "",
                guardianName = stu?.guardianName?.trim() ?: "",
                guardianPhone = stu?.guardianPhone?.trim() ?: "",
                studentPhone = stu?.phone?.trim() ?: "",
                pendingInvoices = sorted,
                totalDuePaise = totalDue,
                earliestDueDate = earliestDue,
                isOverdue = sorted.any { it.dueDate < todayIso }
            )
        }.sortedWith(
            compareByDescending<ParentDueSummary> { it.isOverdue }
                .thenBy { it.earliestDueDate }
                .thenByDescending { it.totalDuePaise }
        )
    }

    fun buildSummaryForInvoice(
        student: StudentEntity?,
        invoice: InvoiceWithDetails,
        todayIso: String = DateUtils.todayIso()
    ): ParentDueSummary {
        return ParentDueSummary(
            studentId = invoice.studentId,
            studentName = student?.name ?: invoice.studentName,
            classGrade = student?.classGrade ?: "",
            guardianName = student?.guardianName?.trim() ?: "",
            guardianPhone = student?.guardianPhone?.trim() ?: "",
            studentPhone = student?.phone?.trim() ?: "",
            pendingInvoices = listOf(invoice),
            totalDuePaise = invoice.remainingBalancePaise,
            earliestDueDate = invoice.dueDate,
            isOverdue = invoice.dueDate < todayIso
        )
    }

    fun generateMessage(
        summary: ParentDueSummary,
        settings: TeacherSettings,
        style: ReminderTemplateStyle,
        customTemplateOverride: String? = null
    ): String {
        val parentLabel = summary.guardianName.ifBlank { "Parent" }
        val amountStr = MoneyUtils.formatPaise(summary.totalDuePaise, settings.currencySymbol)
        val dueDateStr = DateUtils.formatDisplayDate(summary.earliestDueDate, settings.dateFormat)
        val monthsStr = summary.monthsSummary
        val centre = settings.centreName.ifBlank { "TuitionDesk Classes" }
        val teacher = settings.teacherName.ifBlank { centre }

        val rawTemplate = when (style) {
            ReminderTemplateStyle.POLITE ->
                "Dear {student_name},\n\nThis is a polite reminder regarding your tuition fee for {months}.\n\n• Due Amount: {due_amount}\n• Due Date: {due_date}\n\nKindly clear the fee at your earliest convenience. Please ignore if already paid.\n\nWarm regards,\n{teacher_name}\n{centre_name}"

            ReminderTemplateStyle.DUE_SOON ->
                "Hello {student_name}, a friendly reminder from {centre_name} that your tuition fee of {due_amount} for {months} is due on {due_date}. Thank you! - {teacher_name}"

            ReminderTemplateStyle.OVERDUE ->
                "Dear {student_name},\n\nYour tuition fee of {due_amount} ({months}) was due on {due_date} and is currently pending.\n\nPlease clear the overdue balance soon.\n\nThank you,\n{teacher_name} ({centre_name})"

            ReminderTemplateStyle.SHORT_SMS ->
                "Fee Reminder ({centre_name}): Hi {student_name}, your {months} tuition fee {due_amount} is due ({due_date}). Kindly pay soon. - {teacher_name}"

            ReminderTemplateStyle.HINGLISH ->
                "Namaste {student_name},\n\nAapki {months} ki tuition fee {due_amount} pending hai (Due date: {due_date}). Kripya jaldi clear kar dijiye. Agar pay kar chuke hain toh kripya ignore karein.\n\nDhanyawad,\n{teacher_name}\n{centre_name}"

            ReminderTemplateStyle.CUSTOM ->
                customTemplateOverride?.takeIf { it.isNotBlank() }
                    ?: settings.customReminderTemplate.takeIf { it.isNotBlank() }
                    ?: DEFAULT_CUSTOM_TEMPLATE
        }

        return applyPlaceholders(
            template = rawTemplate,
            parentName = parentLabel,
            studentName = summary.studentName,
            dueAmount = amountStr,
            months = monthsStr,
            dueDate = dueDateStr,
            centreName = centre,
            teacherName = teacher
        )
    }

    fun applyPlaceholders(
        template: String,
        parentName: String,
        studentName: String,
        dueAmount: String,
        months: String,
        dueDate: String,
        centreName: String,
        teacherName: String
    ): String {
        return template
            .replace("{parent_name}", parentName)
            .replace("{student_name}", studentName)
            .replace("{due_amount}", dueAmount)
            .replace("{months}", months)
            .replace("{due_date}", dueDate)
            .replace("{centre_name}", centreName)
            .replace("{teacher_name}", teacherName)
    }

    /**
     * Normalizes Indian and international phone numbers for wa.me / WhatsApp deep links.
     * Returns digits-only string without leading '+' (e.g., "919876543210"), or empty if invalid.
     */
    fun normalizePhoneForWhatsApp(rawPhone: String, defaultCountryCode: String = "91"): String {
        val trimmed = rawPhone.trim()
        if (trimmed.isEmpty()) return ""
        val hasPlus = trimmed.startsWith("+")
        val digits = trimmed.filter { it.isDigit() }
        if (digits.length < 7) return ""
        return when {
            hasPlus -> digits
            digits.length == 10 -> "$defaultCountryCode$digits"
            digits.length == 11 && digits.startsWith("0") -> "$defaultCountryCode${digits.drop(1)}"
            else -> digits
        }
    }

    /**
     * Normalizes phone number for Android smsto: URI.
     */
    fun normalizePhoneForSms(rawPhone: String): String {
        val trimmed = rawPhone.trim()
        if (trimmed.isEmpty()) return ""
        val sb = StringBuilder()
        trimmed.forEachIndexed { idx, ch ->
            if (ch.isDigit() || (ch == '+' && idx == 0)) sb.append(ch)
        }
        return sb.toString()
    }

    /**
     * Launches WhatsApp (standard or Business) directly to the parent's chat with the prefilled message.
     * Falls back gracefully to browser/wa.me or system share chooser if WhatsApp is not installed.
     */
    fun sendViaWhatsApp(
        context: Context,
        rawPhone: String,
        message: String
    ): ReminderDispatchResult {
        val cleanMsg = message.trim()
        if (cleanMsg.isEmpty()) {
            return ReminderDispatchResult(false, "Please enter a reminder message first.")
        }
        val waDigits = normalizePhoneForWhatsApp(rawPhone)
        val encodedText = URLEncoder.encode(cleanMsg, "UTF-8")

        if (waDigits.isNotEmpty()) {
            val apiUri = Uri.parse("https://api.whatsapp.com/send?phone=$waDigits&text=$encodedText")
            // 1. Prefer installed WhatsApp or WhatsApp Business directly for instant chat handoff
            for (pkg in listOf("com.whatsapp", "com.whatsapp.w4b")) {
                val directIntent = Intent(Intent.ACTION_VIEW, apiUri).apply {
                    setPackage(pkg)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                try {
                    context.startActivity(directIntent)
                    return ReminderDispatchResult(true, "Opened WhatsApp with prefilled reminder.")
                } catch (_: ActivityNotFoundException) {
                    // Try next package
                } catch (_: SecurityException) {
                    // Try next package
                }
            }
            // 2. Fallback to universal wa.me HTTPS link (works even when OEM hides package visibility)
            val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$waDigits?text=$encodedText")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(webIntent)
                return ReminderDispatchResult(true, "Opened WhatsApp link for student.")
            } catch (_: Exception) {
                // Fall through to share chooser
            }
        }

        // 3. No phone or WhatsApp unavailable -> open WhatsApp text share or standard share chooser
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, cleanMsg)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(Intent.createChooser(shareIntent, "Send Fee Reminder via WhatsApp").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
            ReminderDispatchResult(
                true,
                if (waDigits.isEmpty()) "No student phone saved — choose WhatsApp contact to send." else "Choose WhatsApp to send reminder."
            )
        } catch (_: Exception) {
            ReminderDispatchResult(false, "No messaging app available on this device.")
        }
    }

    /**
     * Opens the device's default SMS app with recipient phone and prefilled reminder body.
     * Uses zero-permission ACTION_SENDTO (smsto:) for full Google Play policy compliance.
     */
    fun sendViaSms(
        context: Context,
        rawPhone: String,
        message: String
    ): ReminderDispatchResult {
        val cleanMsg = message.trim()
        if (cleanMsg.isEmpty()) {
            return ReminderDispatchResult(false, "Please enter a reminder message first.")
        }
        val smsPhone = normalizePhoneForSms(rawPhone)
        val smstoUri = Uri.parse("smsto:${Uri.encode(smsPhone)}")
        val sendToIntent = Intent(Intent.ACTION_SENDTO, smstoUri).apply {
            putExtra("sms_body", cleanMsg)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(sendToIntent)
            return ReminderDispatchResult(true, "Opened SMS app with prefilled reminder.")
        } catch (_: ActivityNotFoundException) {
            // Fallback for OEM SMS apps expecting ACTION_VIEW + sms:
            val viewIntent = Intent(Intent.ACTION_VIEW, Uri.parse("sms:${Uri.encode(smsPhone)}")).apply {
                putExtra("sms_body", cleanMsg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return try {
                context.startActivity(viewIntent)
                ReminderDispatchResult(true, "Opened SMS app with prefilled reminder.")
            } catch (_: Exception) {
                ReminderDispatchResult(false, "No SMS app found on this device.")
            }
        } catch (_: Exception) {
            return ReminderDispatchResult(false, "Unable to launch SMS app on this device.")
        }
    }

    fun copyMessage(context: Context, message: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("Fee Reminder", message))
    }

    fun shareMessage(context: Context, message: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
        }
        try {
            context.startActivity(Intent.createChooser(intent, "Share Fee Reminder").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        } catch (_: Exception) {
            // Handled silently if no share target
        }
    }
}
