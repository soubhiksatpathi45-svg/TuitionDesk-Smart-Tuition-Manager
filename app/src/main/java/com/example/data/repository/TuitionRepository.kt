package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.TuitionDeskDatabase
import com.example.data.entity.AllocationDetail
import com.example.data.entity.AppSettingEntity
import com.example.data.entity.AttendanceRecordEntity
import com.example.data.entity.AttendanceStats
import com.example.data.entity.AttendanceStatus
import com.example.data.entity.AttendanceWithStudent
import com.example.data.entity.AuditLogEntity
import com.example.data.entity.BatchEntity
import com.example.data.entity.BatchWithStudentCount
import com.example.data.entity.ClassSessionEntity
import com.example.data.entity.ExpenseEntity
import com.example.data.entity.FeeInvoiceEntity
import com.example.data.entity.InvoiceWithDetails
import com.example.data.entity.PaymentAllocationEntity
import com.example.data.entity.PaymentEntity
import com.example.data.entity.PaymentMethod
import com.example.data.entity.PaymentWithDetails
import com.example.data.entity.StudentBatchEntity
import com.example.data.entity.StudentEntity
import com.example.data.entity.TeacherSettings
import com.example.utils.DateUtils
import com.example.utils.MoneyUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Locale

data class InvoiceGenerationResult(
    val createdCount: Int,
    val skippedExistingCount: Int
)

data class PaymentAllocationInput(
    val invoiceId: Long,
    val amountPaise: Long
)

data class PaymentReceiptData(
    val payment: PaymentWithDetails,
    val allocations: List<AllocationDetail>,
    val settings: TeacherSettings
)

class TuitionRepository(private val db: TuitionDeskDatabase) {

    private val studentDao = db.studentDao()
    private val batchDao = db.batchDao()
    private val feeDao = db.feeDao()
    private val attendanceDao = db.attendanceDao()
    private val expenseDao = db.expenseDao()
    private val settingsDao = db.settingsDao()
    private val auditLogDao = db.auditLogDao()

    // region Observable Streams

    val allStudents: Flow<List<StudentEntity>> = studentDao.observeAllStudents()
    val activeStudents: Flow<List<StudentEntity>> = studentDao.observeActiveStudents()
    val recentStudents: Flow<List<StudentEntity>> = studentDao.observeRecentStudents(5)
    val activeStudentCount: Flow<Int> = studentDao.observeActiveStudentCount()

    val allBatchesWithCount: Flow<List<BatchWithStudentCount>> = batchDao.observeAllBatchesWithCount()
    val activeBatches: Flow<List<BatchEntity>> = batchDao.observeActiveBatches()
    val allActiveAssignments: Flow<List<StudentBatchEntity>> = batchDao.observeAllActiveAssignments()

    val allInvoices: Flow<List<InvoiceWithDetails>> = feeDao.observeAllInvoicesWithDetails()
    val allPayments: Flow<List<PaymentWithDetails>> = feeDao.observeAllPaymentsWithDetails()

    val allAttendance: Flow<List<AttendanceWithStudent>> = attendanceDao.observeAllAttendance()
    val allSessions: Flow<List<ClassSessionEntity>> = attendanceDao.observeAllSessions()

    val allExpenses: Flow<List<ExpenseEntity>> = expenseDao.observeAllExpenses()
    val recentAuditLogs: Flow<List<AuditLogEntity>> = auditLogDao.observeRecentLogs(100)

    val settingsFlow: Flow<TeacherSettings> = settingsDao.observeAllSettings().map { list ->
        mapSettings(list)
    }

    fun observeStudent(studentId: Long): Flow<StudentEntity?> = studentDao.observeStudentById(studentId)
    fun observeBatchesForStudent(studentId: Long): Flow<List<BatchEntity>> = batchDao.observeBatchesForStudent(studentId)
    fun observeInvoicesForStudent(studentId: Long): Flow<List<InvoiceWithDetails>> = feeDao.observeInvoicesForStudent(studentId)
    fun observePaymentsForStudent(studentId: Long): Flow<List<PaymentWithDetails>> = feeDao.observePaymentsForStudent(studentId)
    fun observeAttendanceForStudent(studentId: Long): Flow<List<AttendanceWithStudent>> = attendanceDao.observeAttendanceForStudent(studentId)
    fun observeStudentsInBatch(batchId: Long): Flow<List<StudentEntity>> = batchDao.observeStudentsInBatch(batchId)
    fun observeAttendanceForBatch(batchId: Long): Flow<List<AttendanceWithStudent>> = attendanceDao.observeAttendanceForBatch(batchId)
    fun observeAttendanceForDate(date: String): Flow<List<AttendanceRecordEntity>> = attendanceDao.observeAttendanceForDate(date)

    // endregion

    // region Students

    suspend fun addStudent(
        name: String,
        admissionDate: String,
        monthlyFeePaise: Long,
        phone: String = "",
        guardianName: String = "",
        guardianPhone: String = "",
        schoolName: String = "",
        classGrade: String = "",
        subjects: String = "",
        address: String = "",
        notes: String = "",
        assignedBatchIds: List<Long> = emptyList()
    ): Long {
        val trimmedName = name.trim()
        require(trimmedName.isNotEmpty()) { "Student name is required." }
        require(DateUtils.isValidIsoDate(admissionDate)) { "Valid admission date (YYYY-MM-DD) is required." }
        require(monthlyFeePaise >= 0L) { "Monthly tuition fee cannot be negative." }

        return db.withTransaction {
            val now = DateUtils.nowIso()
            val id = studentDao.insert(
                StudentEntity(
                    name = trimmedName,
                    admissionDate = admissionDate,
                    monthlyFeePaise = monthlyFeePaise,
                    phone = phone.trim(),
                    guardianName = guardianName.trim(),
                    guardianPhone = guardianPhone.trim(),
                    schoolName = schoolName.trim(),
                    classGrade = classGrade.trim(),
                    subjects = subjects.trim(),
                    address = address.trim(),
                    notes = notes.trim(),
                    isActive = true,
                    createdAt = now,
                    updatedAt = now
                )
            )
            assignedBatchIds.distinct().forEach { batchId ->
                assignStudentToBatchInternal(id, batchId, admissionDate)
            }
            logAudit("STUDENT", id, "CREATE", "Added student #$id (${MoneyUtils.formatPaise(monthlyFeePaise)}/mo)")
            id
        }
    }

    /**
     * Updates student profile. Intentionally NEVER mutates historical fee_invoices when monthlyFeePaise changes.
     */
    suspend fun updateStudent(
        student: StudentEntity,
        assignedBatchIds: List<Long>? = null
    ) {
        require(student.name.trim().isNotEmpty()) { "Student name is required." }
        require(DateUtils.isValidIsoDate(student.admissionDate)) { "Valid admission date is required." }
        require(student.monthlyFeePaise >= 0L) { "Monthly tuition fee cannot be negative." }

        db.withTransaction {
            val now = DateUtils.nowIso()
            studentDao.update(student.copy(name = student.name.trim(), updatedAt = now))
            if (assignedBatchIds != null) {
                val targetSet = assignedBatchIds.toSet()
                val currentBatches = batchDao.getActiveBatchIdsForStudentOnce(student.id).toSet()
                val today = DateUtils.todayIso()
                (currentBatches - targetSet).forEach { removedBatchId ->
                    batchDao.updateAssignmentStatus(student.id, removedBatchId, false, today)
                }
                (targetSet - currentBatches).forEach { addedBatchId ->
                    assignStudentToBatchInternal(student.id, addedBatchId, today)
                }
            }
            logAudit("STUDENT", student.id, "UPDATE", "Updated student #${student.id}")
        }
    }

    suspend fun archiveStudent(studentId: Long) {
        db.withTransaction {
            val now = DateUtils.nowIso()
            studentDao.archiveStudent(studentId, now)
            logAudit("STUDENT", studentId, "ARCHIVE", "Archived student #$studentId (history preserved)")
        }
    }

    suspend fun restoreStudent(studentId: Long) {
        db.withTransaction {
            val now = DateUtils.nowIso()
            studentDao.restoreStudent(studentId, now)
            logAudit("STUDENT", studentId, "RESTORE", "Restored student #$studentId")
        }
    }

    suspend fun getStudentById(studentId: Long): StudentEntity? = studentDao.getStudentById(studentId)

    // endregion

    // region Batches

    suspend fun createBatch(
        name: String,
        subject: String,
        classGrade: String = "",
        startTime: String = "16:00",
        endTime: String = "17:00",
        teachingDays: String = "MON,WED,FRI",
        description: String = ""
    ): Long {
        val trimmedName = name.trim()
        require(trimmedName.isNotEmpty()) { "Batch name is required." }
        require(subject.trim().isNotEmpty()) { "Subject is required." }
        return db.withTransaction {
            val id = batchDao.insertBatch(
                BatchEntity(
                    name = trimmedName,
                    subject = subject.trim(),
                    classGrade = classGrade.trim(),
                    startTime = startTime.trim(),
                    endTime = endTime.trim(),
                    teachingDays = teachingDays.trim().uppercase(Locale.US),
                    description = description.trim(),
                    isActive = true,
                    createdAt = DateUtils.nowIso()
                )
            )
            logAudit("BATCH", id, "CREATE", "Created batch #$id")
            id
        }
    }

    suspend fun updateBatch(batch: BatchEntity) {
        require(batch.name.trim().isNotEmpty()) { "Batch name is required." }
        db.withTransaction {
            batchDao.updateBatch(batch.copy(name = batch.name.trim()))
            logAudit("BATCH", batch.id, "UPDATE", "Updated batch #${batch.id}")
        }
    }

    suspend fun setBatchArchived(batchId: Long, archive: Boolean) {
        db.withTransaction {
            batchDao.setBatchActive(batchId, !archive)
            logAudit("BATCH", batchId, if (archive) "ARCHIVE" else "RESTORE", "Batch #$batchId active=${!archive}")
        }
    }

    suspend fun assignStudentToBatch(studentId: Long, batchId: Long): Boolean {
        return db.withTransaction {
            assignStudentToBatchInternal(studentId, batchId, DateUtils.todayIso())
        }
    }

    private suspend fun assignStudentToBatchInternal(
        studentId: Long,
        batchId: Long,
        assignedDate: String
    ): Boolean {
        val existing = batchDao.findAssignment(studentId, batchId)
        return if (existing == null) {
            batchDao.insertAssignment(
                StudentBatchEntity(
                    studentId = studentId,
                    batchId = batchId,
                    assignedDate = assignedDate,
                    isActive = true
                )
            )
            true
        } else if (!existing.isActive) {
            batchDao.updateAssignmentStatus(studentId, batchId, true, assignedDate)
            true
        } else {
            false // Already assigned — no duplicate created
        }
    }

    suspend fun removeStudentFromBatch(studentId: Long, batchId: Long) {
        db.withTransaction {
            batchDao.updateAssignmentStatus(studentId, batchId, false, DateUtils.todayIso())
        }
    }

    suspend fun getStudentsInBatchOnce(batchId: Long): List<StudentEntity> =
        batchDao.getStudentsInBatchOnce(batchId)

    // endregion

    // region Monthly Invoices & Fee Ledger

    /**
     * Generates monthly invoices for all active students (or a single student if studentId is provided).
     * Business Rules:
     * - Never generates duplicate invoices for the same student, month, and year.
     * - Snapshots student's current monthlyFeePaise into originalAmountPaise.
     */
    suspend fun generateMonthlyInvoices(
        month: Int,
        year: Int,
        studentId: Long? = null
    ): InvoiceGenerationResult {
        require(month in 1..12) { "Invalid month: $month" }
        require(year in 2000..2100) { "Invalid year: $year" }

        return db.withTransaction {
            val settings = getSettingsOnce()
            val dueDate = DateUtils.buildIsoDate(year, month, settings.feeDueDay)
            val now = DateUtils.nowIso()
            val targetStudents = if (studentId != null) {
                listOfNotNull(studentDao.getStudentById(studentId))
            } else {
                studentDao.getActiveStudentsOnce()
            }

            var created = 0
            var skipped = 0
            for (student in targetStudents) {
                val existing = feeDao.findInvoice(student.id, month, year)
                if (existing != null) {
                    skipped++
                    continue
                }
                val invoice = FeeInvoiceEntity(
                    studentId = student.id,
                    feeMonth = month,
                    feeYear = year,
                    originalAmountPaise = student.monthlyFeePaise,
                    discountPaise = 0L,
                    adjustmentPaise = 0L,
                    finalPayablePaise = student.monthlyFeePaise,
                    dueDate = dueDate,
                    notes = "",
                    createdAt = now,
                    updatedAt = now
                )
                val insertedId = feeDao.insertInvoice(invoice)
                if (insertedId != -1L) {
                    created++
                } else {
                    skipped++
                }
            }
            if (created > 0) {
                logAudit(
                    "INVOICE",
                    0L,
                    "CREATE",
                    "Generated $created invoices for ${DateUtils.monthYearLabel(month, year)}"
                )
            }
            InvoiceGenerationResult(created, skipped)
        }
    }

    /**
     * Applies discount and/or fee adjustment to an invoice safely.
     * Validates that finalPayablePaise is never less than already allocated payments.
     */
    suspend fun updateInvoiceDiscountOrAdjustment(
        invoiceId: Long,
        discountPaise: Long,
        adjustmentPaise: Long,
        notes: String
    ) {
        require(discountPaise >= 0L) { "Discount cannot be negative." }
        db.withTransaction {
            val details = feeDao.getInvoiceWithDetailsById(invoiceId)
                ?: throw IllegalArgumentException("Invoice not found.")
            val entity = feeDao.getInvoiceEntityById(invoiceId)
                ?: throw IllegalArgumentException("Invoice not found.")

            val newFinalPayable = (entity.originalAmountPaise - discountPaise + adjustmentPaise)
                .coerceAtLeast(0L)
            if (newFinalPayable < details.allocatedPaidPaise) {
                throw IllegalArgumentException(
                    "Final payable (${MoneyUtils.formatPaise(newFinalPayable)}) cannot be less than already paid amount (${MoneyUtils.formatPaise(details.allocatedPaidPaise)})."
                )
            }
            feeDao.updateInvoice(
                entity.copy(
                    discountPaise = discountPaise,
                    adjustmentPaise = adjustmentPaise,
                    finalPayablePaise = newFinalPayable,
                    notes = notes.trim(),
                    updatedAt = DateUtils.nowIso()
                )
            )
            logAudit(
                "INVOICE",
                invoiceId,
                "ADJUST_FEE",
                "Invoice #$invoiceId adjusted: discount=${MoneyUtils.formatPaise(discountPaise)}, adj=${MoneyUtils.formatPaise(adjustmentPaise)}, final=${MoneyUtils.formatPaise(newFinalPayable)}"
            )
        }
    }

    suspend fun getStudentOutstandingPaise(studentId: Long): Long {
        return feeDao.getInvoicesForStudentOnce(studentId).sumOf { it.remainingBalancePaise }
    }

    suspend fun getStudentInvoicesOnce(studentId: Long): List<InvoiceWithDetails> =
        feeDao.getInvoicesForStudentOnce(studentId)

    // endregion

    // region Payments & Allocations

    /**
     * Records a payment and allocates it explicitly to one or more outstanding invoices in a single atomic transaction.
     * Enforces all strict accounting rules:
     * - Amount must be > 0.
     * - Allocations must be non-empty and sum EXACTLY to amountPaise.
     * - Every allocated invoice must belong to studentId and not be over-allocated.
     * - Never automatically applies money to an unrequested month.
     * - Assigns a strictly unique receipt number that never repeats.
     */
    suspend fun recordPayment(
        studentId: Long,
        amountPaise: Long,
        paymentDate: String,
        paymentMethod: PaymentMethod,
        allocations: List<PaymentAllocationInput>,
        note: String = ""
    ): Long {
        require(amountPaise > 0L) { "Payment amount must be greater than zero." }
        require(DateUtils.isValidIsoDate(paymentDate)) { "Invalid payment date." }
        val nonZeroAllocations = allocations.filter { it.amountPaise > 0L }
        require(nonZeroAllocations.isNotEmpty()) { "Select at least one invoice to allocate payment." }
        require(nonZeroAllocations.map { it.invoiceId }.distinct().size == nonZeroAllocations.size) {
            "Duplicate invoice allocation detected."
        }
        val allocatedSum = nonZeroAllocations.sumOf { it.amountPaise }
        require(allocatedSum == amountPaise) {
            "Allocated sum (${MoneyUtils.formatPaise(allocatedSum)}) must match payment amount (${MoneyUtils.formatPaise(amountPaise)})."
        }

        return db.withTransaction {
            val studentInvoices = feeDao.getInvoicesForStudentOnce(studentId)
            val invoiceMap = studentInvoices.associateBy { it.id }

            val previousOutstanding = studentInvoices.sumOf { it.remainingBalancePaise }

            for (alloc in nonZeroAllocations) {
                val inv = invoiceMap[alloc.invoiceId]
                    ?: throw IllegalArgumentException("Selected invoice does not belong to this student.")
                if (alloc.amountPaise > inv.remainingBalancePaise) {
                    throw IllegalArgumentException(
                        "Allocation (${MoneyUtils.formatPaise(alloc.amountPaise)}) exceeds remaining balance (${MoneyUtils.formatPaise(inv.remainingBalancePaise)}) for ${DateUtils.monthYearLabel(inv.feeMonth, inv.feeYear)}."
                    )
                }
            }

            val receiptNumber = generateUniqueReceiptNumber(paymentDate)
            val remainingOutstanding = (previousOutstanding - amountPaise).coerceAtLeast(0L)
            val now = DateUtils.nowIso()

            val paymentId = feeDao.insertPayment(
                PaymentEntity(
                    receiptNumber = receiptNumber,
                    studentId = studentId,
                    amountPaise = amountPaise,
                    paymentDate = paymentDate,
                    paymentMethod = paymentMethod.code,
                    note = note.trim(),
                    isReversed = false,
                    previousOutstandingPaise = previousOutstanding,
                    remainingOutstandingPaise = remainingOutstanding,
                    createdAt = now
                )
            )

            for (alloc in nonZeroAllocations) {
                feeDao.insertAllocation(
                    PaymentAllocationEntity(
                        paymentId = paymentId,
                        invoiceId = alloc.invoiceId,
                        allocatedAmountPaise = alloc.amountPaise,
                        createdAt = now
                    )
                )
            }

            logAudit(
                "PAYMENT",
                paymentId,
                "CREATE",
                "Receipt $receiptNumber recorded (${MoneyUtils.formatPaise(amountPaise)} via ${paymentMethod.label})"
            )
            paymentId
        }
    }

    /**
     * Reverses an existing payment without deleting it, maintaining a complete audit trail.
     * Automatically restores balances on all allocated invoices.
     */
    suspend fun reversePayment(paymentId: Long, reason: String) {
        val cleanReason = reason.trim()
        require(cleanReason.isNotEmpty()) { "Please provide a reason for reversing this payment." }

        db.withTransaction {
            val payment = feeDao.getPaymentWithDetails(paymentId)
                ?: throw IllegalArgumentException("Payment not found.")
            if (payment.isReversed) {
                throw IllegalStateException("This payment has already been reversed.")
            }
            val now = DateUtils.nowIso()
            val updatedRows = feeDao.markPaymentReversed(paymentId, now, cleanReason)
            if (updatedRows == 0) {
                throw IllegalStateException("Could not reverse payment.")
            }
            logAudit(
                "PAYMENT",
                paymentId,
                "REVERSE_PAYMENT",
                "Reversed receipt ${payment.receiptNumber} (${MoneyUtils.formatPaise(payment.amountPaise)}): $cleanReason"
            )
        }
    }

    suspend fun getReceiptData(paymentId: Long): PaymentReceiptData? {
        val payment = feeDao.getPaymentWithDetails(paymentId) ?: return null
        val allocations = feeDao.getAllocationsForPayment(paymentId)
        val settings = getSettingsOnce()
        return PaymentReceiptData(payment, allocations, settings)
    }

    private suspend fun generateUniqueReceiptNumber(paymentDate: String): String {
        val ym = paymentDate.replace("-", "").take(6).ifBlank { "202601" }
        val lastSeq = settingsDao.getValue(KEY_RECEIPT_SEQ)?.toLongOrNull() ?: 0L
        val maxId = feeDao.getMaxPaymentId()
        var seq = maxOf(lastSeq, maxId) + 1L
        while (true) {
            val candidate = String.format(Locale.US, "TD-%s-%04d", ym, seq)
            if (feeDao.countReceiptNumber(candidate) == 0) {
                settingsDao.upsert(AppSettingEntity(KEY_RECEIPT_SEQ, seq.toString(), DateUtils.nowIso()))
                return candidate
            }
            seq++
        }
    }

    // endregion

    // region Attendance & Class Sessions

    suspend fun getExistingSessionAttendance(
        batchId: Long,
        date: String
    ): Pair<ClassSessionEntity?, Map<Long, AttendanceStatus>> {
        val session = attendanceDao.findSession(batchId, date)
        val records = attendanceDao.getRecordsForBatchDate(batchId, date)
        return session to records.associate { it.studentId to AttendanceStatus.fromCode(it.status) }
    }

    /**
     * Saves or updates attendance for a batch on a specific date inside a single transaction.
     * Prevents duplicate class_sessions and duplicate attendance_records.
     */
    suspend fun saveBatchAttendance(
        batchId: Long,
        date: String,
        statusesByStudent: Map<Long, AttendanceStatus>,
        topic: String = "",
        isHoliday: Boolean = false
    ): Long {
        require(DateUtils.isValidIsoDate(date)) { "Valid date is required." }
        require(statusesByStudent.isNotEmpty()) { "No students to mark attendance for." }

        return db.withTransaction {
            val now = DateUtils.nowIso()
            val existingSession = attendanceDao.findSession(batchId, date)
            val sessionId = if (existingSession == null) {
                attendanceDao.insertSession(
                    ClassSessionEntity(
                        batchId = batchId,
                        sessionDate = date,
                        topic = topic.trim(),
                        isHoliday = isHoliday,
                        createdAt = now
                    )
                )
            } else {
                attendanceDao.updateSession(
                    existingSession.copy(topic = topic.trim(), isHoliday = isHoliday)
                )
                existingSession.id
            }

            val existingRecords = attendanceDao.getRecordsForSession(sessionId).associateBy { it.studentId }
            for ((studentId, status) in statusesByStudent) {
                val effectiveStatus = if (isHoliday) AttendanceStatus.HOLIDAY else status
                val existingRec = existingRecords[studentId]
                if (existingRec == null) {
                    attendanceDao.insertRecord(
                        AttendanceRecordEntity(
                            sessionId = sessionId,
                            studentId = studentId,
                            batchId = batchId,
                            attendanceDate = date,
                            status = effectiveStatus.code,
                            updatedAt = now
                        )
                    )
                } else {
                    attendanceDao.updateRecord(
                        existingRec.copy(
                            status = effectiveStatus.code,
                            updatedAt = now
                        )
                    )
                }
            }

            val action = if (existingSession == null) "CREATE" else "UPDATE"
            logAudit(
                "ATTENDANCE",
                sessionId,
                action,
                "Saved attendance for batch #$batchId on $date (${statusesByStudent.size} students)"
            )
            sessionId
        }
    }

    fun calculateAttendanceStats(records: List<AttendanceWithStudent>): AttendanceStats {
        var p = 0
        var a = 0
        var e = 0
        var h = 0
        records.forEach {
            when (AttendanceStatus.fromCode(it.status)) {
                AttendanceStatus.PRESENT -> p++
                AttendanceStatus.ABSENT -> a++
                AttendanceStatus.EXCUSED -> e++
                AttendanceStatus.HOLIDAY -> h++
            }
        }
        return AttendanceStats(p, a, e, h)
    }

    // endregion

    // region Expenses

    suspend fun addExpense(
        name: String,
        amountPaise: Long,
        date: String,
        category: String,
        description: String = ""
    ): Long {
        require(name.trim().isNotEmpty()) { "Expense name is required." }
        require(amountPaise > 0L) { "Expense amount must be greater than zero." }
        require(DateUtils.isValidIsoDate(date)) { "Invalid expense date." }

        return db.withTransaction {
            val now = DateUtils.nowIso()
            val id = expenseDao.insert(
                ExpenseEntity(
                    name = name.trim(),
                    amountPaise = amountPaise,
                    expenseDate = date,
                    category = category,
                    description = description.trim(),
                    createdAt = now,
                    updatedAt = now
                )
            )
            logAudit("EXPENSE", id, "CREATE", "Recorded expense #$id (${MoneyUtils.formatPaise(amountPaise)})")
            id
        }
    }

    suspend fun updateExpense(expense: ExpenseEntity) {
        require(expense.name.trim().isNotEmpty()) { "Expense name is required." }
        require(expense.amountPaise > 0L) { "Expense amount must be greater than zero." }
        db.withTransaction {
            expenseDao.update(expense.copy(name = expense.name.trim(), updatedAt = DateUtils.nowIso()))
            logAudit("EXPENSE", expense.id, "UPDATE", "Updated expense #${expense.id}")
        }
    }

    suspend fun deleteExpense(expenseId: Long) {
        db.withTransaction {
            expenseDao.deleteById(expenseId)
            logAudit("EXPENSE", expenseId, "DELETE", "Deleted expense #$expenseId")
        }
    }

    // endregion

    // region Settings & Audit Logs

    suspend fun getSettingsOnce(): TeacherSettings = mapSettings(settingsDao.getAllSettingsOnce())

    suspend fun saveSettings(settings: TeacherSettings) {
        val now = DateUtils.nowIso()
        val entries = listOf(
            AppSettingEntity("teacher_name", settings.teacherName, now),
            AppSettingEntity("centre_name", settings.centreName, now),
            AppSettingEntity("teacher_phone", settings.phone, now),
            AppSettingEntity("teacher_address", settings.address, now),
            AppSettingEntity("profile_image_uri", settings.profileImageUri, now),
            AppSettingEntity("language", settings.language, now),
            AppSettingEntity("currency_symbol", settings.currencySymbol, now),
            AppSettingEntity("dark_mode", settings.darkMode.toString(), now),
            AppSettingEntity("date_format", settings.dateFormat, now),
            AppSettingEntity("fee_due_day", settings.feeDueDay.coerceIn(1, 28).toString(), now),
            AppSettingEntity("rem_upcoming_fee", settings.upcomingFeeReminders.toString(), now),
            AppSettingEntity("rem_overdue_fee", settings.overdueFeeReminders.toString(), now),
            AppSettingEntity("rem_class_schedule", settings.classScheduleReminders.toString(), now),
            AppSettingEntity("rem_attendance", settings.attendanceReminders.toString(), now),
            AppSettingEntity("pin_enabled", settings.pinEnabled.toString(), now),
            AppSettingEntity("pin_hash", settings.pinHash, now),
            AppSettingEntity("pin_salt", settings.pinSalt, now),
            AppSettingEntity("auto_lock_minutes", settings.autoLockMinutes.toString(), now),
            AppSettingEntity("custom_reminder_template", settings.customReminderTemplate, now)
        )
        db.withTransaction {
            settingsDao.upsertAll(entries)
            logAudit("SETTINGS", 0L, "UPDATE", "Updated application settings")
        }
    }

    suspend fun logAudit(entityType: String, entityId: Long, action: String, summary: String) {
        auditLogDao.insert(
            AuditLogEntity(
                entityType = entityType,
                entityId = entityId,
                action = action,
                summary = summary,
                createdAt = DateUtils.nowIso()
            )
        )
    }

    private fun mapSettings(list: List<AppSettingEntity>): TeacherSettings {
        val map = list.associate { it.key to it.value }
        return TeacherSettings(
            teacherName = map["teacher_name"] ?: "",
            centreName = map["centre_name"] ?: "",
            phone = map["teacher_phone"] ?: "",
            address = map["teacher_address"] ?: "",
            profileImageUri = map["profile_image_uri"] ?: "",
            language = map["language"] ?: "English",
            currencySymbol = map["currency_symbol"] ?: "₹",
            darkMode = map["dark_mode"]?.toBooleanStrictOrNull() ?: true,
            dateFormat = map["date_format"] ?: "DD MMM YYYY",
            feeDueDay = map["fee_due_day"]?.toIntOrNull()?.coerceIn(1, 28) ?: 10,
            upcomingFeeReminders = map["rem_upcoming_fee"]?.toBoolean() ?: true,
            overdueFeeReminders = map["rem_overdue_fee"]?.toBoolean() ?: true,
            classScheduleReminders = map["rem_class_schedule"]?.toBoolean() ?: false,
            attendanceReminders = map["rem_attendance"]?.toBoolean() ?: false,
            pinEnabled = map["pin_enabled"]?.toBoolean() ?: false,
            pinHash = map["pin_hash"] ?: "",
            pinSalt = map["pin_salt"] ?: "",
            autoLockMinutes = map["auto_lock_minutes"]?.toIntOrNull() ?: 5,
            customReminderTemplate = map["custom_reminder_template"] ?: ""
        )
    }

    companion object {
        private const val KEY_RECEIPT_SEQ = "receipt_sequence_counter"
    }
}
