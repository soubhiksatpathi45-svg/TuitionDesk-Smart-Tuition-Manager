package com.example.data.entity

import androidx.compose.runtime.Immutable
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Immutable
@Entity(
    tableName = "students",
    indices = [
        Index(value = ["name"]),
        Index(value = ["is_active"]),
        Index(value = ["class_grade"])
    ]
)
data class StudentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(name = "admission_date") val admissionDate: String,
    @ColumnInfo(name = "monthly_fee_paise") val monthlyFeePaise: Long,
    val phone: String = "",
    @ColumnInfo(name = "guardian_name") val guardianName: String = "",
    @ColumnInfo(name = "guardian_phone") val guardianPhone: String = "",
    @ColumnInfo(name = "school_name") val schoolName: String = "",
    @ColumnInfo(name = "class_grade") val classGrade: String = "",
    val subjects: String = "",
    val address: String = "",
    val notes: String = "",
    @ColumnInfo(name = "is_active") val isActive: Boolean = true,
    @ColumnInfo(name = "archived_at") val archivedAt: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: String,
    @ColumnInfo(name = "updated_at") val updatedAt: String
)

@Immutable
@Entity(
    tableName = "batches",
    indices = [
        Index(value = ["is_active"]),
        Index(value = ["name"])
    ]
)
data class BatchEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val subject: String,
    @ColumnInfo(name = "class_grade") val classGrade: String = "",
    @ColumnInfo(name = "start_time") val startTime: String = "16:00",
    @ColumnInfo(name = "end_time") val endTime: String = "17:00",
    @ColumnInfo(name = "teaching_days") val teachingDays: String = "MON,WED,FRI",
    val description: String = "",
    @ColumnInfo(name = "is_active") val isActive: Boolean = true,
    @ColumnInfo(name = "created_at") val createdAt: String
)

@Immutable
@Entity(
    tableName = "student_batches",
    foreignKeys = [
        ForeignKey(
            entity = StudentEntity::class,
            parentColumns = ["id"],
            childColumns = ["student_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = BatchEntity::class,
            parentColumns = ["id"],
            childColumns = ["batch_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["student_id", "batch_id"], unique = true),
        Index(value = ["student_id"]),
        Index(value = ["batch_id"])
    ]
)
data class StudentBatchEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "student_id") val studentId: Long,
    @ColumnInfo(name = "batch_id") val batchId: Long,
    @ColumnInfo(name = "assigned_date") val assignedDate: String,
    @ColumnInfo(name = "is_active") val isActive: Boolean = true
)

@Immutable
@Entity(
    tableName = "fee_invoices",
    foreignKeys = [
        ForeignKey(
            entity = StudentEntity::class,
            parentColumns = ["id"],
            childColumns = ["student_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["student_id", "fee_month", "fee_year"], unique = true),
        Index(value = ["student_id"]),
        Index(value = ["fee_year", "fee_month"])
    ]
)
data class FeeInvoiceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "student_id") val studentId: Long,
    @ColumnInfo(name = "fee_month") val feeMonth: Int,
    @ColumnInfo(name = "fee_year") val feeYear: Int,
    @ColumnInfo(name = "original_amount_paise") val originalAmountPaise: Long,
    @ColumnInfo(name = "discount_paise") val discountPaise: Long = 0,
    @ColumnInfo(name = "adjustment_paise", defaultValue = "0") val adjustmentPaise: Long = 0,
    @ColumnInfo(name = "final_payable_paise") val finalPayablePaise: Long,
    @ColumnInfo(name = "due_date") val dueDate: String,
    val notes: String = "",
    @ColumnInfo(name = "created_at") val createdAt: String,
    @ColumnInfo(name = "updated_at") val updatedAt: String
)

@Immutable
@Entity(
    tableName = "payments",
    foreignKeys = [
        ForeignKey(
            entity = StudentEntity::class,
            parentColumns = ["id"],
            childColumns = ["student_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["receipt_number"], unique = true),
        Index(value = ["student_id"]),
        Index(value = ["payment_date"]),
        Index(value = ["is_reversed"])
    ]
)
data class PaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "receipt_number") val receiptNumber: String,
    @ColumnInfo(name = "student_id") val studentId: Long,
    @ColumnInfo(name = "amount_paise") val amountPaise: Long,
    @ColumnInfo(name = "payment_date") val paymentDate: String,
    @ColumnInfo(name = "payment_method") val paymentMethod: String,
    val note: String = "",
    @ColumnInfo(name = "is_reversed") val isReversed: Boolean = false,
    @ColumnInfo(name = "reversed_at") val reversedAt: String? = null,
    @ColumnInfo(name = "reversal_reason") val reversalReason: String? = null,
    @ColumnInfo(name = "previous_outstanding_paise") val previousOutstandingPaise: Long = 0,
    @ColumnInfo(name = "remaining_outstanding_paise") val remainingOutstandingPaise: Long = 0,
    @ColumnInfo(name = "created_at") val createdAt: String
)

@Immutable
@Entity(
    tableName = "payment_allocations",
    foreignKeys = [
        ForeignKey(
            entity = PaymentEntity::class,
            parentColumns = ["id"],
            childColumns = ["payment_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = FeeInvoiceEntity::class,
            parentColumns = ["id"],
            childColumns = ["invoice_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["payment_id", "invoice_id"], unique = true),
        Index(value = ["payment_id"]),
        Index(value = ["invoice_id"])
    ]
)
data class PaymentAllocationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "payment_id") val paymentId: Long,
    @ColumnInfo(name = "invoice_id") val invoiceId: Long,
    @ColumnInfo(name = "allocated_amount_paise") val allocatedAmountPaise: Long,
    @ColumnInfo(name = "created_at") val createdAt: String
)

@Immutable
@Entity(
    tableName = "class_sessions",
    foreignKeys = [
        ForeignKey(
            entity = BatchEntity::class,
            parentColumns = ["id"],
            childColumns = ["batch_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["batch_id", "session_date"], unique = true),
        Index(value = ["session_date"])
    ]
)
data class ClassSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "batch_id") val batchId: Long,
    @ColumnInfo(name = "session_date") val sessionDate: String,
    val topic: String = "",
    @ColumnInfo(name = "is_holiday") val isHoliday: Boolean = false,
    @ColumnInfo(name = "created_at") val createdAt: String
)

@Immutable
@Entity(
    tableName = "attendance_records",
    foreignKeys = [
        ForeignKey(
            entity = ClassSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["session_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = StudentEntity::class,
            parentColumns = ["id"],
            childColumns = ["student_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = BatchEntity::class,
            parentColumns = ["id"],
            childColumns = ["batch_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["session_id", "student_id"], unique = true),
        Index(value = ["batch_id", "student_id", "attendance_date"], unique = true),
        Index(value = ["student_id"]),
        Index(value = ["attendance_date"])
    ]
)
data class AttendanceRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "session_id") val sessionId: Long,
    @ColumnInfo(name = "student_id") val studentId: Long,
    @ColumnInfo(name = "batch_id") val batchId: Long,
    @ColumnInfo(name = "attendance_date") val attendanceDate: String,
    val status: String, // PRESENT, ABSENT, HOLIDAY, EXCUSED
    val note: String = "",
    @ColumnInfo(name = "updated_at") val updatedAt: String
)

@Immutable
@Entity(
    tableName = "expenses",
    indices = [
        Index(value = ["expense_date"]),
        Index(value = ["category"])
    ]
)
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(name = "amount_paise") val amountPaise: Long,
    @ColumnInfo(name = "expense_date") val expenseDate: String,
    val category: String,
    val description: String = "",
    @ColumnInfo(name = "created_at") val createdAt: String,
    @ColumnInfo(name = "updated_at") val updatedAt: String
)

@Immutable
@Entity(tableName = "app_settings")
data class AppSettingEntity(
    @PrimaryKey val key: String,
    val value: String,
    @ColumnInfo(name = "updated_at") val updatedAt: String
)

@Immutable
@Entity(
    tableName = "audit_logs",
    indices = [
        Index(value = ["entity_type"]),
        Index(value = ["created_at"])
    ]
)
data class AuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "entity_type") val entityType: String,
    @ColumnInfo(name = "entity_id") val entityId: Long,
    val action: String,
    val summary: String,
    @ColumnInfo(name = "created_at") val createdAt: String
)

// Domain / Projection Models

enum class InvoiceStatus { PAID, PARTIAL, UNPAID }

enum class PaymentMethod(val code: String, val label: String) {
    CASH("CASH", "Cash"),
    UPI("UPI", "UPI"),
    BANK_TRANSFER("BANK_TRANSFER", "Bank Transfer"),
    OTHER("OTHER", "Other");

    companion object {
        fun fromCode(code: String): PaymentMethod = entries.find { it.code == code } ?: CASH
    }
}

enum class AttendanceStatus(val code: String, val label: String) {
    PRESENT("PRESENT", "Present"),
    ABSENT("ABSENT", "Absent"),
    EXCUSED("EXCUSED", "Excused"),
    HOLIDAY("HOLIDAY", "Holiday");

    companion object {
        fun fromCode(code: String): AttendanceStatus = entries.find { it.code == code } ?: PRESENT
    }
}

enum class ExpenseCategory(val code: String, val label: String) {
    RENT("RENT", "Rent"),
    ELECTRICITY("ELECTRICITY", "Electricity"),
    INTERNET("INTERNET", "Internet"),
    STATIONERY("STATIONERY", "Stationery"),
    TEACHING_MATERIALS("TEACHING_MATERIALS", "Teaching Materials"),
    OTHER("OTHER", "Other");

    companion object {
        fun fromCode(code: String): ExpenseCategory = entries.find { it.code == code } ?: OTHER
    }
}

@Immutable
data class InvoiceWithDetails(
    val id: Long,
    @ColumnInfo(name = "student_id") val studentId: Long,
    @ColumnInfo(name = "student_name") val studentName: String,
    @ColumnInfo(name = "student_class") val studentClass: String,
    @ColumnInfo(name = "student_active") val studentActive: Boolean,
    @ColumnInfo(name = "fee_month") val feeMonth: Int,
    @ColumnInfo(name = "fee_year") val feeYear: Int,
    @ColumnInfo(name = "original_amount_paise") val originalAmountPaise: Long,
    @ColumnInfo(name = "discount_paise") val discountPaise: Long,
    @ColumnInfo(name = "adjustment_paise") val adjustmentPaise: Long,
    @ColumnInfo(name = "final_payable_paise") val finalPayablePaise: Long,
    @ColumnInfo(name = "allocated_paid_paise") val allocatedPaidPaise: Long,
    @ColumnInfo(name = "due_date") val dueDate: String,
    val notes: String
) {
    val remainingBalancePaise: Long
        get() = (finalPayablePaise - allocatedPaidPaise).coerceAtLeast(0L)

    val status: InvoiceStatus
        get() = when {
            remainingBalancePaise == 0L -> InvoiceStatus.PAID
            allocatedPaidPaise > 0L -> InvoiceStatus.PARTIAL
            else -> InvoiceStatus.UNPAID
        }
}

@Immutable
data class PaymentWithDetails(
    val id: Long,
    @ColumnInfo(name = "receipt_number") val receiptNumber: String,
    @ColumnInfo(name = "student_id") val studentId: Long,
    @ColumnInfo(name = "student_name") val studentName: String,
    @ColumnInfo(name = "student_class") val studentClass: String,
    @ColumnInfo(name = "student_phone") val studentPhone: String,
    @ColumnInfo(name = "guardian_name") val guardianName: String,
    @ColumnInfo(name = "amount_paise") val amountPaise: Long,
    @ColumnInfo(name = "payment_date") val paymentDate: String,
    @ColumnInfo(name = "payment_method") val paymentMethod: String,
    val note: String,
    @ColumnInfo(name = "is_reversed") val isReversed: Boolean,
    @ColumnInfo(name = "reversed_at") val reversedAt: String?,
    @ColumnInfo(name = "reversal_reason") val reversalReason: String?,
    @ColumnInfo(name = "previous_outstanding_paise") val previousOutstandingPaise: Long,
    @ColumnInfo(name = "remaining_outstanding_paise") val remainingOutstandingPaise: Long,
    @ColumnInfo(name = "created_at") val createdAt: String
)

@Immutable
data class AllocationDetail(
    val id: Long,
    @ColumnInfo(name = "payment_id") val paymentId: Long,
    @ColumnInfo(name = "invoice_id") val invoiceId: Long,
    @ColumnInfo(name = "fee_month") val feeMonth: Int,
    @ColumnInfo(name = "fee_year") val feeYear: Int,
    @ColumnInfo(name = "allocated_amount_paise") val allocatedAmountPaise: Long
)

@Immutable
data class BatchWithStudentCount(
    val id: Long,
    val name: String,
    val subject: String,
    @ColumnInfo(name = "class_grade") val classGrade: String,
    @ColumnInfo(name = "start_time") val startTime: String,
    @ColumnInfo(name = "end_time") val endTime: String,
    @ColumnInfo(name = "teaching_days") val teachingDays: String,
    val description: String,
    @ColumnInfo(name = "is_active") val isActive: Boolean,
    @ColumnInfo(name = "created_at") val createdAt: String,
    @ColumnInfo(name = "student_count") val studentCount: Int
)

@Immutable
data class AttendanceWithStudent(
    val id: Long,
    @ColumnInfo(name = "session_id") val sessionId: Long,
    @ColumnInfo(name = "student_id") val studentId: Long,
    @ColumnInfo(name = "student_name") val studentName: String,
    @ColumnInfo(name = "batch_id") val batchId: Long,
    @ColumnInfo(name = "batch_name") val batchName: String,
    @ColumnInfo(name = "attendance_date") val attendanceDate: String,
    val status: String,
    val note: String
)

@Immutable
data class AttendanceStats(
    val presentCount: Int = 0,
    val absentCount: Int = 0,
    val excusedCount: Int = 0,
    val holidayCount: Int = 0
) {
    val workingSessions: Int get() = presentCount + absentCount + excusedCount
    val percentage: Float
        get() = if (workingSessions == 0) 0f else (presentCount.toFloat() / workingSessions.toFloat()) * 100f
}

@Immutable
data class TeacherSettings(
    val teacherName: String = "",
    val centreName: String = "",
    val phone: String = "",
    val address: String = "",
    val profileImageUri: String = "",
    val language: String = "English",
    val currencySymbol: String = "₹",
    val darkMode: Boolean = true,
    val dateFormat: String = "DD MMM YYYY",
    val feeDueDay: Int = 10,
    val upcomingFeeReminders: Boolean = true,
    val overdueFeeReminders: Boolean = true,
    val classScheduleReminders: Boolean = false,
    val attendanceReminders: Boolean = false,
    val pinEnabled: Boolean = false,
    val pinHash: String = "",
    val pinSalt: String = "",
    val autoLockMinutes: Int = 5,
    val customReminderTemplate: String = ""
)
