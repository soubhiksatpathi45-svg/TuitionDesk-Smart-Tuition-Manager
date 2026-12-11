package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.dao.AttendanceDao
import com.example.data.dao.AuditLogDao
import com.example.data.dao.BatchDao
import com.example.data.dao.ExpenseDao
import com.example.data.dao.FeeDao
import com.example.data.dao.SettingsDao
import com.example.data.dao.StudentDao
import com.example.data.entity.AppSettingEntity
import com.example.data.entity.AttendanceRecordEntity
import com.example.data.entity.AuditLogEntity
import com.example.data.entity.BatchEntity
import com.example.data.entity.ClassSessionEntity
import com.example.data.entity.ExpenseEntity
import com.example.data.entity.FeeInvoiceEntity
import com.example.data.entity.PaymentAllocationEntity
import com.example.data.entity.PaymentEntity
import com.example.data.entity.StudentBatchEntity
import com.example.data.entity.StudentEntity

@Database(
    entities = [
        StudentEntity::class,
        BatchEntity::class,
        StudentBatchEntity::class,
        FeeInvoiceEntity::class,
        PaymentEntity::class,
        PaymentAllocationEntity::class,
        ClassSessionEntity::class,
        AttendanceRecordEntity::class,
        ExpenseEntity::class,
        AppSettingEntity::class,
        AuditLogEntity::class
    ],
    version = TuitionDeskDatabase.DATABASE_VERSION,
    exportSchema = false
)
abstract class TuitionDeskDatabase : RoomDatabase() {
    abstract fun studentDao(): StudentDao
    abstract fun batchDao(): BatchDao
    abstract fun feeDao(): FeeDao
    abstract fun attendanceDao(): AttendanceDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun settingsDao(): SettingsDao
    abstract fun auditLogDao(): AuditLogDao

    companion object {
        const val DATABASE_NAME = "tuitiondesk.db"
        const val DATABASE_VERSION = 2

        /**
         * Schema migration v1 -> v2:
         * Adds `adjustment_paise` column to `fee_invoices` for fee adjustments/waivers
         * without losing any existing student, invoice, or payment records.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE fee_invoices ADD COLUMN adjustment_paise INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        val ALL_MIGRATIONS = arrayOf(MIGRATION_1_2)

        val REQUIRED_TABLES = setOf(
            "students",
            "batches",
            "student_batches",
            "fee_invoices",
            "payments",
            "payment_allocations",
            "class_sessions",
            "attendance_records",
            "expenses",
            "app_settings",
            "audit_logs"
        )

        @Volatile
        private var INSTANCE: TuitionDeskDatabase? = null

        fun getInstance(context: Context): TuitionDeskDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        fun buildDatabase(context: Context, name: String = DATABASE_NAME): TuitionDeskDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                TuitionDeskDatabase::class.java,
                name
            )
                .addMigrations(*ALL_MIGRATIONS)
                .setJournalMode(JournalMode.TRUNCATE) // Ensures single clean .db file for safe manual ZIP backup/restore
                .build()
        }

        fun closeAndResetInstance() {
            synchronized(this) {
                INSTANCE?.close()
                INSTANCE = null
            }
        }

        fun checkpointAndClose() {
            synchronized(this) {
                INSTANCE?.let { db ->
                    try {
                        db.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)").close()
                    } catch (_: Exception) {
                        // Ignore if journal mode is TRUNCATE
                    }
                    db.close()
                }
                INSTANCE = null
            }
        }
    }
}
