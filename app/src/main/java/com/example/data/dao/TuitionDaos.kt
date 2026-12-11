package com.example.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.entity.AllocationDetail
import com.example.data.entity.AppSettingEntity
import com.example.data.entity.AttendanceRecordEntity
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
import com.example.data.entity.PaymentWithDetails
import com.example.data.entity.StudentBatchEntity
import com.example.data.entity.StudentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface StudentDao {
    @Query("SELECT * FROM students ORDER BY is_active DESC, name COLLATE NOCASE ASC")
    fun observeAllStudents(): Flow<List<StudentEntity>>

    @Query("SELECT * FROM students WHERE is_active = 1 ORDER BY name COLLATE NOCASE ASC")
    fun observeActiveStudents(): Flow<List<StudentEntity>>

    @Query("SELECT * FROM students WHERE is_active = 1 ORDER BY created_at DESC LIMIT :limit")
    fun observeRecentStudents(limit: Int = 5): Flow<List<StudentEntity>>

    @Query("SELECT * FROM students WHERE id = :studentId")
    fun observeStudentById(studentId: Long): Flow<StudentEntity?>

    @Query("SELECT * FROM students WHERE id = :studentId")
    suspend fun getStudentById(studentId: Long): StudentEntity?

    @Query("SELECT * FROM students WHERE is_active = 1 ORDER BY name COLLATE NOCASE ASC")
    suspend fun getActiveStudentsOnce(): List<StudentEntity>

    @Query("SELECT COUNT(*) FROM students WHERE is_active = 1")
    fun observeActiveStudentCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM students")
    suspend fun getTotalStudentCount(): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(student: StudentEntity): Long

    @Update
    suspend fun update(student: StudentEntity)

    @Query("UPDATE students SET is_active = 0, archived_at = :archivedAt, updated_at = :archivedAt WHERE id = :studentId")
    suspend fun archiveStudent(studentId: Long, archivedAt: String)

    @Query("UPDATE students SET is_active = 1, archived_at = NULL, updated_at = :updatedAt WHERE id = :studentId")
    suspend fun restoreStudent(studentId: Long, updatedAt: String)
}

@Dao
interface BatchDao {
    @Query("""
        SELECT b.*,
               COUNT(CASE WHEN sb.is_active = 1 AND s.is_active = 1 THEN 1 END) AS student_count
        FROM batches b
        LEFT JOIN student_batches sb ON sb.batch_id = b.id AND sb.is_active = 1
        LEFT JOIN students s ON s.id = sb.student_id AND s.is_active = 1
        GROUP BY b.id
        ORDER BY b.is_active DESC, b.name COLLATE NOCASE ASC
    """)
    fun observeAllBatchesWithCount(): Flow<List<BatchWithStudentCount>>

    @Query("SELECT * FROM batches WHERE id = :batchId")
    fun observeBatchById(batchId: Long): Flow<BatchEntity?>

    @Query("SELECT * FROM batches WHERE id = :batchId")
    suspend fun getBatchById(batchId: Long): BatchEntity?

    @Query("SELECT * FROM batches WHERE is_active = 1 ORDER BY start_time ASC")
    fun observeActiveBatches(): Flow<List<BatchEntity>>

    @Query("SELECT * FROM student_batches WHERE is_active = 1")
    fun observeAllActiveAssignments(): Flow<List<StudentBatchEntity>>

    @Query("""
        SELECT b.* FROM batches b
        INNER JOIN student_batches sb ON sb.batch_id = b.id
        WHERE sb.student_id = :studentId AND sb.is_active = 1
        ORDER BY b.name COLLATE NOCASE ASC
    """)
    fun observeBatchesForStudent(studentId: Long): Flow<List<BatchEntity>>

    @Query("""
        SELECT s.* FROM students s
        INNER JOIN student_batches sb ON sb.student_id = s.id
        WHERE sb.batch_id = :batchId AND sb.is_active = 1 AND s.is_active = 1
        ORDER BY s.name COLLATE NOCASE ASC
    """)
    fun observeStudentsInBatch(batchId: Long): Flow<List<StudentEntity>>

    @Query("""
        SELECT s.* FROM students s
        INNER JOIN student_batches sb ON sb.student_id = s.id
        WHERE sb.batch_id = :batchId AND sb.is_active = 1 AND s.is_active = 1
        ORDER BY s.name COLLATE NOCASE ASC
    """)
    suspend fun getStudentsInBatchOnce(batchId: Long): List<StudentEntity>

    @Query("SELECT batch_id FROM student_batches WHERE student_id = :studentId AND is_active = 1")
    suspend fun getActiveBatchIdsForStudentOnce(studentId: Long): List<Long>

    @Query("SELECT * FROM student_batches WHERE student_id = :studentId AND batch_id = :batchId")
    suspend fun findAssignment(studentId: Long, batchId: Long): StudentBatchEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertBatch(batch: BatchEntity): Long

    @Update
    suspend fun updateBatch(batch: BatchEntity)

    @Query("UPDATE batches SET is_active = :active WHERE id = :batchId")
    suspend fun setBatchActive(batchId: Long, active: Boolean)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAssignment(assignment: StudentBatchEntity): Long

    @Query("UPDATE student_batches SET is_active = :active, assigned_date = :assignedDate WHERE student_id = :studentId AND batch_id = :batchId")
    suspend fun updateAssignmentStatus(studentId: Long, batchId: Long, active: Boolean, assignedDate: String)
}

@Dao
interface FeeDao {
    @Query("""
        SELECT i.id,
               i.student_id,
               s.name AS student_name,
               s.class_grade AS student_class,
               s.is_active AS student_active,
               i.fee_month,
               i.fee_year,
               i.original_amount_paise,
               i.discount_paise,
               i.adjustment_paise,
               i.final_payable_paise,
               COALESCE(alloc.paid_sum, 0) AS allocated_paid_paise,
               i.due_date,
               i.notes
        FROM fee_invoices i
        INNER JOIN students s ON s.id = i.student_id
        LEFT JOIN (
            SELECT pa.invoice_id, SUM(pa.allocated_amount_paise) AS paid_sum
            FROM payment_allocations pa
            INNER JOIN payments p ON p.id = pa.payment_id
            WHERE p.is_reversed = 0
            GROUP BY pa.invoice_id
        ) alloc ON alloc.invoice_id = i.id
        ORDER BY i.fee_year DESC, i.fee_month DESC, s.name COLLATE NOCASE ASC
    """)
    fun observeAllInvoicesWithDetails(): Flow<List<InvoiceWithDetails>>

    @Query("""
        SELECT i.id,
               i.student_id,
               s.name AS student_name,
               s.class_grade AS student_class,
               s.is_active AS student_active,
               i.fee_month,
               i.fee_year,
               i.original_amount_paise,
               i.discount_paise,
               i.adjustment_paise,
               i.final_payable_paise,
               COALESCE(alloc.paid_sum, 0) AS allocated_paid_paise,
               i.due_date,
               i.notes
        FROM fee_invoices i
        INNER JOIN students s ON s.id = i.student_id
        LEFT JOIN (
            SELECT pa.invoice_id, SUM(pa.allocated_amount_paise) AS paid_sum
            FROM payment_allocations pa
            INNER JOIN payments p ON p.id = pa.payment_id
            WHERE p.is_reversed = 0
            GROUP BY pa.invoice_id
        ) alloc ON alloc.invoice_id = i.id
        WHERE i.student_id = :studentId
        ORDER BY i.fee_year DESC, i.fee_month DESC
    """)
    fun observeInvoicesForStudent(studentId: Long): Flow<List<InvoiceWithDetails>>

    @Query("""
        SELECT i.id,
               i.student_id,
               s.name AS student_name,
               s.class_grade AS student_class,
               s.is_active AS student_active,
               i.fee_month,
               i.fee_year,
               i.original_amount_paise,
               i.discount_paise,
               i.adjustment_paise,
               i.final_payable_paise,
               COALESCE(alloc.paid_sum, 0) AS allocated_paid_paise,
               i.due_date,
               i.notes
        FROM fee_invoices i
        INNER JOIN students s ON s.id = i.student_id
        LEFT JOIN (
            SELECT pa.invoice_id, SUM(pa.allocated_amount_paise) AS paid_sum
            FROM payment_allocations pa
            INNER JOIN payments p ON p.id = pa.payment_id
            WHERE p.is_reversed = 0
            GROUP BY pa.invoice_id
        ) alloc ON alloc.invoice_id = i.id
        WHERE i.student_id = :studentId
        ORDER BY i.fee_year ASC, i.fee_month ASC
    """)
    suspend fun getInvoicesForStudentOnce(studentId: Long): List<InvoiceWithDetails>

    @Query("""
        SELECT i.id,
               i.student_id,
               s.name AS student_name,
               s.class_grade AS student_class,
               s.is_active AS student_active,
               i.fee_month,
               i.fee_year,
               i.original_amount_paise,
               i.discount_paise,
               i.adjustment_paise,
               i.final_payable_paise,
               COALESCE((
                   SELECT SUM(pa.allocated_amount_paise)
                   FROM payment_allocations pa
                   INNER JOIN payments p ON p.id = pa.payment_id
                   WHERE pa.invoice_id = i.id AND p.is_reversed = 0
               ), 0) AS allocated_paid_paise,
               i.due_date,
               i.notes
        FROM fee_invoices i
        INNER JOIN students s ON s.id = i.student_id
        WHERE i.id = :invoiceId
    """)
    suspend fun getInvoiceWithDetailsById(invoiceId: Long): InvoiceWithDetails?

    @Query("SELECT * FROM fee_invoices WHERE student_id = :studentId AND fee_month = :month AND fee_year = :year")
    suspend fun findInvoice(studentId: Long, month: Int, year: Int): FeeInvoiceEntity?

    @Query("SELECT * FROM fee_invoices WHERE id = :invoiceId")
    suspend fun getInvoiceEntityById(invoiceId: Long): FeeInvoiceEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertInvoice(invoice: FeeInvoiceEntity): Long

    @Update
    suspend fun updateInvoice(invoice: FeeInvoiceEntity)

    @Query("""
        SELECT p.id,
               p.receipt_number,
               p.student_id,
               s.name AS student_name,
               s.class_grade AS student_class,
               s.phone AS student_phone,
               s.guardian_name AS guardian_name,
               p.amount_paise,
               p.payment_date,
               p.payment_method,
               p.note,
               p.is_reversed,
               p.reversed_at,
               p.reversal_reason,
               p.previous_outstanding_paise,
               p.remaining_outstanding_paise,
               p.created_at
        FROM payments p
        INNER JOIN students s ON s.id = p.student_id
        ORDER BY p.payment_date DESC, p.id DESC
    """)
    fun observeAllPaymentsWithDetails(): Flow<List<PaymentWithDetails>>

    @Query("""
        SELECT p.id,
               p.receipt_number,
               p.student_id,
               s.name AS student_name,
               s.class_grade AS student_class,
               s.phone AS student_phone,
               s.guardian_name AS guardian_name,
               p.amount_paise,
               p.payment_date,
               p.payment_method,
               p.note,
               p.is_reversed,
               p.reversed_at,
               p.reversal_reason,
               p.previous_outstanding_paise,
               p.remaining_outstanding_paise,
               p.created_at
        FROM payments p
        INNER JOIN students s ON s.id = p.student_id
        WHERE p.student_id = :studentId
        ORDER BY p.payment_date DESC, p.id DESC
    """)
    fun observePaymentsForStudent(studentId: Long): Flow<List<PaymentWithDetails>>

    @Query("""
        SELECT p.id,
               p.receipt_number,
               p.student_id,
               s.name AS student_name,
               s.class_grade AS student_class,
               s.phone AS student_phone,
               s.guardian_name AS guardian_name,
               p.amount_paise,
               p.payment_date,
               p.payment_method,
               p.note,
               p.is_reversed,
               p.reversed_at,
               p.reversal_reason,
               p.previous_outstanding_paise,
               p.remaining_outstanding_paise,
               p.created_at
        FROM payments p
        INNER JOIN students s ON s.id = p.student_id
        WHERE p.id = :paymentId
    """)
    suspend fun getPaymentWithDetails(paymentId: Long): PaymentWithDetails?

    @Query("""
        SELECT pa.id,
               pa.payment_id,
               pa.invoice_id,
               i.fee_month,
               i.fee_year,
               pa.allocated_amount_paise
        FROM payment_allocations pa
        INNER JOIN fee_invoices i ON i.id = pa.invoice_id
        WHERE pa.payment_id = :paymentId
        ORDER BY i.fee_year ASC, i.fee_month ASC
    """)
    suspend fun getAllocationsForPayment(paymentId: Long): List<AllocationDetail>

    @Query("SELECT COUNT(*) FROM payments WHERE receipt_number = :receiptNumber")
    suspend fun countReceiptNumber(receiptNumber: String): Int

    @Query("SELECT COALESCE(MAX(id), 0) FROM payments")
    suspend fun getMaxPaymentId(): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPayment(payment: PaymentEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAllocation(allocation: PaymentAllocationEntity): Long

    @Query("UPDATE payments SET is_reversed = 1, reversed_at = :reversedAt, reversal_reason = :reason WHERE id = :paymentId AND is_reversed = 0")
    suspend fun markPaymentReversed(paymentId: Long, reversedAt: String, reason: String): Int
}

@Dao
interface AttendanceDao {
    @Query("SELECT * FROM class_sessions WHERE batch_id = :batchId AND session_date = :date")
    suspend fun findSession(batchId: Long, date: String): ClassSessionEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSession(session: ClassSessionEntity): Long

    @Update
    suspend fun updateSession(session: ClassSessionEntity)

    @Query("SELECT * FROM attendance_records WHERE session_id = :sessionId")
    suspend fun getRecordsForSession(sessionId: Long): List<AttendanceRecordEntity>

    @Query("SELECT * FROM attendance_records WHERE batch_id = :batchId AND attendance_date = :date")
    suspend fun getRecordsForBatchDate(batchId: Long, date: String): List<AttendanceRecordEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertRecord(record: AttendanceRecordEntity): Long

    @Update
    suspend fun updateRecord(record: AttendanceRecordEntity)

    @Query("DELETE FROM attendance_records WHERE session_id = :sessionId")
    suspend fun deleteRecordsForSession(sessionId: Long)

    @Query("""
        SELECT ar.id,
               ar.session_id,
               ar.student_id,
               s.name AS student_name,
               ar.batch_id,
               b.name AS batch_name,
               ar.attendance_date,
               ar.status,
               ar.note
        FROM attendance_records ar
        INNER JOIN students s ON s.id = ar.student_id
        INNER JOIN batches b ON b.id = ar.batch_id
        ORDER BY ar.attendance_date DESC, b.name ASC, s.name ASC
    """)
    fun observeAllAttendance(): Flow<List<AttendanceWithStudent>>

    @Query("""
        SELECT ar.id,
               ar.session_id,
               ar.student_id,
               s.name AS student_name,
               ar.batch_id,
               b.name AS batch_name,
               ar.attendance_date,
               ar.status,
               ar.note
        FROM attendance_records ar
        INNER JOIN students s ON s.id = ar.student_id
        INNER JOIN batches b ON b.id = ar.batch_id
        WHERE ar.student_id = :studentId
        ORDER BY ar.attendance_date DESC
    """)
    fun observeAttendanceForStudent(studentId: Long): Flow<List<AttendanceWithStudent>>

    @Query("""
        SELECT ar.id,
               ar.session_id,
               ar.student_id,
               s.name AS student_name,
               ar.batch_id,
               b.name AS batch_name,
               ar.attendance_date,
               ar.status,
               ar.note
        FROM attendance_records ar
        INNER JOIN students s ON s.id = ar.student_id
        INNER JOIN batches b ON b.id = ar.batch_id
        WHERE ar.batch_id = :batchId
        ORDER BY ar.attendance_date DESC, s.name ASC
    """)
    fun observeAttendanceForBatch(batchId: Long): Flow<List<AttendanceWithStudent>>

    @Query("SELECT * FROM attendance_records WHERE attendance_date = :date")
    fun observeAttendanceForDate(date: String): Flow<List<AttendanceRecordEntity>>

    @Query("SELECT * FROM class_sessions ORDER BY session_date DESC")
    fun observeAllSessions(): Flow<List<ClassSessionEntity>>
}

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses ORDER BY expense_date DESC, id DESC")
    fun observeAllExpenses(): Flow<List<ExpenseEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(expense: ExpenseEntity): Long

    @Update
    suspend fun update(expense: ExpenseEntity)

    @Query("DELETE FROM expenses WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface SettingsDao {
    @Query("SELECT * FROM app_settings")
    fun observeAllSettings(): Flow<List<AppSettingEntity>>

    @Query("SELECT * FROM app_settings")
    suspend fun getAllSettingsOnce(): List<AppSettingEntity>

    @Query("SELECT value FROM app_settings WHERE `key` = :key")
    suspend fun getValue(key: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(setting: AppSettingEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(settings: List<AppSettingEntity>)
}

@Dao
interface AuditLogDao {
    @Query("SELECT * FROM audit_logs ORDER BY created_at DESC, id DESC LIMIT :limit")
    fun observeRecentLogs(limit: Int = 100): Flow<List<AuditLogEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(log: AuditLogEntity): Long
}
