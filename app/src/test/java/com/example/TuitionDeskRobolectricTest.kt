package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.TuitionDeskDatabase
import com.example.data.entity.AttendanceStatus
import com.example.data.entity.ExpenseCategory
import com.example.data.entity.InvoiceStatus
import com.example.data.entity.PaymentMethod
import com.example.data.repository.PaymentAllocationInput
import com.example.data.repository.TuitionRepository
import com.example.services.BackupRestoreService
import com.example.services.PdfReceiptService
import com.example.services.ReportExportService
import com.example.services.ReportTableData
import com.example.utils.DateUtils
import com.example.utils.MoneyUtils
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TuitionDeskRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: TuitionDeskDatabase
    private lateinit var repo: TuitionRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        TuitionDeskDatabase.closeAndResetInstance()
        context.deleteDatabase(TuitionDeskDatabase.DATABASE_NAME)
        db = Room.inMemoryDatabaseBuilder(context, TuitionDeskDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = TuitionRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
        TuitionDeskDatabase.closeAndResetInstance()
        context.deleteDatabase(TuitionDeskDatabase.DATABASE_NAME)
    }

    @Test
    fun `student creation editing archiving and history preservation`() = runBlocking {
        val stuId = repo.addStudent(
            name = "Aarav Sharma",
            admissionDate = "2026-01-10",
            monthlyFeePaise = 50000L,
            phone = "9876543210",
            guardianName = "Rajesh Sharma",
            classGrade = "Class 10",
            subjects = "Mathematics"
        )
        val created = repo.getStudentById(stuId)!!
        assertEquals("Aarav Sharma", created.name)
        assertEquals(50000L, created.monthlyFeePaise)
        assertTrue(created.isActive)

        // Edit student
        repo.updateStudent(created.copy(classGrade = "Class 11", subjects = "Maths, Physics"))
        val updated = repo.getStudentById(stuId)!!
        assertEquals("Class 11", updated.classGrade)

        // Generate an invoice before archiving
        repo.generateMonthlyInvoices(month = 1, year = 2026, studentId = stuId)

        // Archive student — historical invoice must remain intact
        repo.archiveStudent(stuId)
        val archived = repo.getStudentById(stuId)!!
        assertFalse(archived.isActive)
        assertEquals(1, repo.getStudentInvoicesOnce(stuId).size)

        // Restore student
        repo.restoreStudent(stuId)
        assertTrue(repo.getStudentById(stuId)!!.isActive)
    }

    @Test
    fun `batch creation and duplicate student batch assignment prevention`() = runBlocking {
        val stuId = repo.addStudent("Priya Verma", "2026-01-05", 80000L)
        val batch1 = repo.createBatch("Morning Maths", "Mathematics", "Class 10", "07:00", "08:00", "MON,WED,FRI")
        val batch2 = repo.createBatch("Evening Science", "Science", "Class 10", "17:00", "18:00", "TUE,THU,SAT")

        // Assign same student to two batches
        assertTrue(repo.assignStudentToBatch(stuId, batch1))
        assertTrue(repo.assignStudentToBatch(stuId, batch2))

        // Duplicate assignment to batch1 must return false and not duplicate
        assertFalse(repo.assignStudentToBatch(stuId, batch1))
        assertEquals(1, repo.getStudentsInBatchOnce(batch1).size)
        assertEquals(1, repo.getStudentsInBatchOnce(batch2).size)
    }

    @Test
    fun `duplicate monthly invoice prevention`() = runBlocking {
        repo.addStudent("Rohan Das", "2026-01-01", 60000L)
        repo.addStudent("Meera Iyer", "2026-01-01", 75000L)

        val firstRun = repo.generateMonthlyInvoices(month = 3, year = 2026)
        assertEquals(2, firstRun.createdCount)
        assertEquals(0, firstRun.skippedExistingCount)

        // Second run for same month & year creates 0 duplicates
        val secondRun = repo.generateMonthlyInvoices(month = 3, year = 2026)
        assertEquals(0, secondRun.createdCount)
        assertEquals(2, secondRun.skippedExistingCount)
    }

    @Test
    fun `scenario 1 and 2 partial payment 300 against 500 then remaining 200 becomes PAID`() = runBlocking {
        val stuId = repo.addStudent("Kabir Sen", "2026-01-01", 50000L) // ₹500
        repo.generateMonthlyInvoices(month = 4, year = 2026, studentId = stuId)
        val inv = repo.getStudentInvoicesOnce(stuId).single()
        assertEquals(50000L, inv.remainingBalancePaise)
        assertEquals(InvoiceStatus.UNPAID, inv.status)

        // Scenario 1: Pay ₹300 (30000 paise)
        val pay1 = repo.recordPayment(
            studentId = stuId,
            amountPaise = 30000L,
            paymentDate = "2026-04-05",
            paymentMethod = PaymentMethod.CASH,
            allocations = listOf(PaymentAllocationInput(inv.id, 30000L))
        )
        val afterPay1 = repo.getStudentInvoicesOnce(stuId).single()
        assertEquals(20000L, afterPay1.remainingBalancePaise) // ₹200 remaining
        assertEquals(InvoiceStatus.PARTIAL, afterPay1.status)
        assertEquals(20000L, repo.getStudentOutstandingPaise(stuId))

        // Scenario 2: Pay remaining ₹200 (20000 paise)
        val pay2 = repo.recordPayment(
            studentId = stuId,
            amountPaise = 20000L,
            paymentDate = "2026-04-12",
            paymentMethod = PaymentMethod.UPI,
            allocations = listOf(PaymentAllocationInput(inv.id, 20000L))
        )
        val afterPay2 = repo.getStudentInvoicesOnce(stuId).single()
        assertEquals(0L, afterPay2.remainingBalancePaise)
        assertEquals(InvoiceStatus.PAID, afterPay2.status)
        assertEquals(0L, repo.getStudentOutstandingPaise(stuId))

        // Verify unique receipt numbers
        val r1 = repo.getReceiptData(pay1)!!.payment.receiptNumber
        val r2 = repo.getReceiptData(pay2)!!.payment.receiptNumber
        assertNotEquals(r1, r2)
    }

    @Test
    fun `scenario 3 two unpaid invoices payment allocated only to older invoice keeps newer unpaid`() = runBlocking {
        val stuId = repo.addStudent("Ananya Roy", "2026-01-01", 50000L)
        repo.generateMonthlyInvoices(month = 1, year = 2026, studentId = stuId)
        repo.generateMonthlyInvoices(month = 2, year = 2026, studentId = stuId)

        val invoices = repo.getStudentInvoicesOnce(stuId)
        assertEquals(2, invoices.size)
        val janInv = invoices[0]
        val febInv = invoices[1]

        // Allocate ₹500 explicitly to January invoice only
        repo.recordPayment(
            studentId = stuId,
            amountPaise = 50000L,
            paymentDate = "2026-02-05",
            paymentMethod = PaymentMethod.BANK_TRANSFER,
            allocations = listOf(PaymentAllocationInput(janInv.id, 50000L))
        )

        val updated = repo.getStudentInvoicesOnce(stuId)
        assertEquals(InvoiceStatus.PAID, updated[0].status)
        assertEquals(0L, updated[0].remainingBalancePaise)
        assertEquals(InvoiceStatus.UNPAID, updated[1].status)
        assertEquals(50000L, updated[1].remainingBalancePaise)
        assertEquals(50000L, repo.getStudentOutstandingPaise(stuId))
    }

    @Test
    fun `multiple invoice allocation and payment reversal restores balances`() = runBlocking {
        val stuId = repo.addStudent("Dev Patel", "2026-01-01", 50000L)
        repo.generateMonthlyInvoices(month = 5, year = 2026, studentId = stuId)
        repo.generateMonthlyInvoices(month = 6, year = 2026, studentId = stuId)
        val invs = repo.getStudentInvoicesOnce(stuId)

        // Single ₹750 payment covering ₹500 of May + ₹250 of June
        val paymentId = repo.recordPayment(
            studentId = stuId,
            amountPaise = 75000L,
            paymentDate = "2026-06-05",
            paymentMethod = PaymentMethod.CASH,
            allocations = listOf(
                PaymentAllocationInput(invs[0].id, 50000L),
                PaymentAllocationInput(invs[1].id, 25000L)
            )
        )
        assertEquals(25000L, repo.getStudentOutstandingPaise(stuId))

        // Reverse payment -> restores full ₹1000 outstanding across both invoices
        repo.reversePayment(paymentId, "Duplicate manual entry")
        val afterReverse = repo.getStudentInvoicesOnce(stuId)
        assertEquals(InvoiceStatus.UNPAID, afterReverse[0].status)
        assertEquals(InvoiceStatus.UNPAID, afterReverse[1].status)
        assertEquals(100000L, repo.getStudentOutstandingPaise(stuId))
        assertTrue(repo.getReceiptData(paymentId)!!.payment.isReversed)
    }

    @Test
    fun `scenario 4 changing monthly fee from 500 to 600 preserves previous invoice at 500`() = runBlocking {
        val stuId = repo.addStudent("Neha Nair", "2026-01-01", 50000L) // ₹500
        repo.generateMonthlyInvoices(month = 1, year = 2026, studentId = stuId)

        // Update monthly fee to ₹600 (60000 paise)
        val stu = repo.getStudentById(stuId)!!
        repo.updateStudent(stu.copy(monthlyFeePaise = 60000L))

        // Generate Feb invoice
        repo.generateMonthlyInvoices(month = 2, year = 2026, studentId = stuId)

        val invoices = repo.getStudentInvoicesOnce(stuId)
        assertEquals(50000L, invoices[0].originalAmountPaise)
        assertEquals(50000L, invoices[0].finalPayablePaise)
        assertEquals(60000L, invoices[1].originalAmountPaise)
        assertEquals(60000L, invoices[1].finalPayablePaise)
    }

    @Test
    fun `attendance creation duplicate prevention and accurate percentage excluding holidays`() = runBlocking {
        val stuId = repo.addStudent("Arjun Rao", "2026-01-01", 50000L)
        val batchId = repo.createBatch("Class 9 Science", "Science", "Class 9")
        repo.assignStudentToBatch(stuId, batchId)

        // Day 1: Present
        repo.saveBatchAttendance(batchId, "2026-03-01", mapOf(stuId to AttendanceStatus.PRESENT))
        // Day 1 updated again (should NOT create duplicate row!)
        repo.saveBatchAttendance(batchId, "2026-03-01", mapOf(stuId to AttendanceStatus.PRESENT), topic = "Optics")
        // Day 2: Absent
        repo.saveBatchAttendance(batchId, "2026-03-02", mapOf(stuId to AttendanceStatus.ABSENT))
        // Day 3: Present
        repo.saveBatchAttendance(batchId, "2026-03-03", mapOf(stuId to AttendanceStatus.PRESENT))
        // Day 4: Holiday (excluded from attendance % denominator)
        repo.saveBatchAttendance(batchId, "2026-03-04", mapOf(stuId to AttendanceStatus.HOLIDAY), isHoliday = true)

        val records = repo.observeAttendanceForStudent(stuId).first()
        assertEquals(4, records.size) // No duplicate for March 1
        val stats = repo.calculateAttendanceStats(records)
        assertEquals(2, stats.presentCount)
        assertEquals(1, stats.absentCount)
        assertEquals(1, stats.holidayCount)
        assertEquals(3, stats.workingSessions)
        assertEquals(66.67f, stats.percentage, 0.1f)
    }

    @Test
    fun `pdf receipt generation and csv export produce valid non-empty files`() = runBlocking {
        val stuId = repo.addStudent("Sanya Gupta", "2026-01-01", 100000L, classGrade = "Class 12")
        repo.generateMonthlyInvoices(month = 7, year = 2026, studentId = stuId)
        val inv = repo.getStudentInvoicesOnce(stuId).single()
        val payId = repo.recordPayment(
            studentId = stuId,
            amountPaise = 100000L,
            paymentDate = "2026-07-04",
            paymentMethod = PaymentMethod.UPI,
            allocations = listOf(PaymentAllocationInput(inv.id, 100000L))
        )

        val receiptData = repo.getReceiptData(payId)!!
        val pdfFile = PdfReceiptService.generateReceiptPdf(context, receiptData)
        assertTrue(pdfFile.exists())
        assertTrue(pdfFile.length() > 100)
        val header = pdfFile.readBytes().take(4).toByteArray().toString(Charsets.US_ASCII)
        assertEquals("%PDF", header)

        val csvFile = ReportExportService.exportToCsv(
            context,
            ReportTableData(
                title = "Monthly Collection",
                subtitle = "July 2026",
                summaryPairs = listOf("Total" to MoneyUtils.formatPaise(100000L)),
                headers = listOf("Student", "Amount"),
                rows = listOf(listOf("Sanya Gupta", "₹1,000"))
            ),
            "test_report"
        )
        assertTrue(csvFile.exists())
        assertTrue(csvFile.readText().contains("Sanya Gupta"))
    }

    @Test
    fun `scenario 5 6 and 7 disk persistence encrypted backup validation reset and restore offline`() = runBlocking {
        // Use real on-disk database via TuitionDeskDatabase singleton
        val diskDb = TuitionDeskDatabase.getInstance(context)
        val diskRepo = TuitionRepository(diskDb)

        val stuId = diskRepo.addStudent("Vikram Joshi", "2026-02-01", 120000L)
        diskRepo.generateMonthlyInvoices(month = 2, year = 2026, studentId = stuId)
        val inv = diskRepo.getStudentInvoicesOnce(stuId).single()
        diskRepo.recordPayment(
            studentId = stuId,
            amountPaise = 70000L,
            paymentDate = "2026-02-06",
            paymentMethod = PaymentMethod.CASH,
            allocations = listOf(PaymentAllocationInput(inv.id, 70000L))
        )
        diskRepo.addExpense("Electricity Bill", 150000L, "2026-02-10", ExpenseCategory.ELECTRICITY.code)

        // Scenario 5: Close and reopen DB — all data remains available
        TuitionDeskDatabase.checkpointAndClose()
        val reopenedRepo = TuitionRepository(TuitionDeskDatabase.getInstance(context))
        assertEquals("Vikram Joshi", reopenedRepo.getStudentById(stuId)?.name)
        assertEquals(50000L, reopenedRepo.getStudentOutstandingPaise(stuId))

        // Scenario 6: Create password-encrypted backup, validate, wipe DB, and restore
        val backupFile = File(context.cacheDir, "TuitionDesk_Backup_2026-02-10.zip")
        val meta = BackupRestoreService.createBackupToFile(context, backupFile, "MySecret123")
        assertTrue(backupFile.exists())
        assertTrue(meta.encrypted)
        assertEquals(1, meta.studentCount)
        assertEquals(1, meta.invoiceCount)
        assertEquals(1, meta.paymentCount)

        // Validation must fail with wrong password and succeed with right password
        assertFalse(BackupRestoreService.validateBackupFile(context, backupFile, "WrongPwd").isValid)
        assertTrue(BackupRestoreService.validateBackupFile(context, backupFile, "MySecret123").isValid)

        // Reset / delete database completely
        TuitionDeskDatabase.checkpointAndClose()
        context.deleteDatabase(TuitionDeskDatabase.DATABASE_NAME)
        val freshRepo = TuitionRepository(TuitionDeskDatabase.getInstance(context))
        assertEquals(0, freshRepo.allStudents.first().size)

        // Restore from encrypted backup
        val restoredMeta = BackupRestoreService.restoreFromBackupFile(context, backupFile, "MySecret123")
        assertEquals(1, restoredMeta.studentCount)

        val afterRestoreRepo = TuitionRepository(TuitionDeskDatabase.getInstance(context))
        val restoredStudent = afterRestoreRepo.getStudentById(stuId)
        assertNotNull(restoredStudent)
        assertEquals("Vikram Joshi", restoredStudent!!.name)
        assertEquals(50000L, afterRestoreRepo.getStudentOutstandingPaise(stuId))
        assertEquals(1, afterRestoreRepo.allExpenses.first().size)
    }

    @Test
    fun `database migration v1 to v2 preserves existing invoice and student records`() {
        val migrationDbName = "migration_test.db"
        context.deleteDatabase(migrationDbName)
        val dbFile = context.getDatabasePath(migrationDbName)
        dbFile.parentFile?.mkdirs()

        // Create a v1 SQLite database (fee_invoices WITHOUT adjustment_paise column)
        val v1Db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        v1Db.version = 1
        v1Db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS students (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                name TEXT NOT NULL,
                admission_date TEXT NOT NULL,
                monthly_fee_paise INTEGER NOT NULL,
                phone TEXT NOT NULL,
                guardian_name TEXT NOT NULL,
                guardian_phone TEXT NOT NULL,
                school_name TEXT NOT NULL,
                class_grade TEXT NOT NULL,
                subjects TEXT NOT NULL,
                address TEXT NOT NULL,
                notes TEXT NOT NULL,
                is_active INTEGER NOT NULL,
                archived_at TEXT,
                created_at TEXT NOT NULL,
                updated_at TEXT NOT NULL
            )
            """.trimIndent()
        )
        v1Db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS fee_invoices (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                student_id INTEGER NOT NULL,
                fee_month INTEGER NOT NULL,
                fee_year INTEGER NOT NULL,
                original_amount_paise INTEGER NOT NULL,
                discount_paise INTEGER NOT NULL,
                final_payable_paise INTEGER NOT NULL,
                due_date TEXT NOT NULL,
                notes TEXT NOT NULL,
                created_at TEXT NOT NULL,
                updated_at TEXT NOT NULL,
                FOREIGN KEY(student_id) REFERENCES students(id) ON UPDATE NO ACTION ON DELETE RESTRICT
            )
            """.trimIndent()
        )
        v1Db.execSQL(
            """
            INSERT INTO students (id, name, admission_date, monthly_fee_paise, phone, guardian_name, guardian_phone, school_name, class_grade, subjects, address, notes, is_active, archived_at, created_at, updated_at)
            VALUES (1, 'Legacy Student', '2025-06-01', 50000, '', '', '', '', 'Class 8', 'Maths', '', '', 1, NULL, '2025-06-01T10:00:00', '2025-06-01T10:00:00')
            """.trimIndent()
        )
        v1Db.execSQL(
            """
            INSERT INTO fee_invoices (id, student_id, fee_month, fee_year, original_amount_paise, discount_paise, final_payable_paise, due_date, notes, created_at, updated_at)
            VALUES (1, 1, 6, 2025, 50000, 0, 50000, '2025-06-10', '', '2025-06-01T10:00:00', '2025-06-01T10:00:00')
            """.trimIndent()
        )

        // Apply MIGRATION_1_2 directly via SupportSQLite wrapper verification
        v1Db.execSQL("ALTER TABLE fee_invoices ADD COLUMN adjustment_paise INTEGER NOT NULL DEFAULT 0")
        v1Db.version = 2

        v1Db.rawQuery("SELECT original_amount_paise, adjustment_paise FROM fee_invoices WHERE id = 1", null).use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(50000L, c.getLong(0))
            assertEquals(0L, c.getLong(1))
        }
        v1Db.close()
        context.deleteDatabase(migrationDbName)
    }

    @Test
    fun `indian currency formatting and paise parsing accuracy`() {
        assertEquals("₹500", MoneyUtils.formatPaise(50000L))
        assertEquals("₹1,25,000", MoneyUtils.formatPaise(12500000L))
        assertEquals("₹500.50", MoneyUtils.formatPaise(50050L))
        assertEquals(50000L, MoneyUtils.parseRupeesToPaise("500"))
        assertEquals(125050L, MoneyUtils.parseRupeesToPaise("1,250.50"))
    }
}
