package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.TuitionDeskApp
import com.example.data.entity.AttendanceStatus
import com.example.data.entity.AttendanceWithStudent
import com.example.data.entity.AuditLogEntity
import com.example.data.entity.BatchEntity
import com.example.data.entity.BatchWithStudentCount
import com.example.data.entity.ClassSessionEntity
import com.example.data.entity.ExpenseEntity
import com.example.data.entity.InvoiceWithDetails
import com.example.data.entity.PaymentMethod
import com.example.data.entity.PaymentWithDetails
import com.example.data.entity.StudentBatchEntity
import com.example.data.entity.StudentEntity
import com.example.data.entity.TeacherSettings
import com.example.data.repository.PaymentAllocationInput
import com.example.data.repository.PaymentReceiptData
import com.example.data.repository.TuitionRepository
import com.example.services.BackupMetadata
import com.example.services.BackupRestoreService
import com.example.services.ReminderService
import com.example.utils.SecurityUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class MainTab(val label: String) {
    HOME("Home"),
    STUDENTS("Students"),
    FEES("Fees"),
    ATTENDANCE("Attendance"),
    MORE("More")
}

sealed interface SubRoute {
    data class StudentDetail(val studentId: Long) : SubRoute
    data class StudentForm(val studentId: Long? = null) : SubRoute
    data object Batches : SubRoute
    data class BatchDetail(val batchId: Long) : SubRoute
    data class CollectPayment(
        val preselectedStudentId: Long? = null,
        val preselectedInvoiceId: Long? = null
    ) : SubRoute
    data class ReceiptPreview(val paymentId: Long) : SubRoute
    data object Expenses : SubRoute
    data object Reports : SubRoute
    data object Settings : SubRoute
    data object BackupRestore : SubRoute
    data object FeeReminders : SubRoute
    data object About : SubRoute
}

@OptIn(ExperimentalCoroutinesApi::class)
class TuitionViewModel(application: Application) : AndroidViewModel(application) {

    private val app: TuitionDeskApp = application as TuitionDeskApp

    private val repoFlow = MutableStateFlow(app.repository)
    val repository: TuitionRepository get() = repoFlow.value

    // Navigation State (preserves tab state cleanly while supporting Android back stack)
    private val _selectedTab = MutableStateFlow(MainTab.HOME)
    val selectedTab: StateFlow<MainTab> = _selectedTab.asStateFlow()

    private val _routeStack = MutableStateFlow<List<SubRoute>>(emptyList())
    val routeStack: StateFlow<List<SubRoute>> = _routeStack.asStateFlow()

    // Preserved filter states across tab switches
    val studentSearchQuery = MutableStateFlow("")
    val studentStatusFilter = MutableStateFlow("ACTIVE") // ACTIVE, ARCHIVED, ALL
    val studentBatchFilterId = MutableStateFlow<Long?>(null)
    val studentClassFilter = MutableStateFlow("")
    val selectedSplitStudentId = MutableStateFlow<Long?>(null)

    val feeSearchQuery = MutableStateFlow("")
    val feeStatusFilter = MutableStateFlow("ALL") // ALL, PAID, PARTIAL, UNPAID
    val feeSelectedMonth = MutableStateFlow<Int?>(null) // null = All months
    val feeSelectedYear = MutableStateFlow<Int?>(null)

    val attendanceSelectedBatchId = MutableStateFlow<Long?>(null)
    val attendanceSelectedDate = MutableStateFlow(com.example.utils.DateUtils.todayIso())

    fun openAttendanceForBatch(batchId: Long) {
        attendanceSelectedBatchId.value = batchId
        selectTab(MainTab.ATTENDANCE)
    }

    // PIN Lock state
    private val _isLocked = MutableStateFlow(false)
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()
    private var lastBackgroundMillis: Long = 0L
    private var initialLockEvaluated = false

    // Launch loading screen state (shown once per cold app start, preserved across rotation)
    private val _showLaunchLoading = MutableStateFlow(true)
    val showLaunchLoading: StateFlow<Boolean> = _showLaunchLoading.asStateFlow()

    fun onLaunchLoadingFinished() {
        _showLaunchLoading.value = false
    }

    // Global busy & toast notifications
    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _snackbarMessage = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessage: SharedFlow<String> = _snackbarMessage.asSharedFlow()

    // Reactive Database Streams (deduplicated & offloaded to IO dispatcher for 60fps UI)
    val allStudents: StateFlow<List<StudentEntity>> = repoFlow
        .flatMapLatest { it.allStudents }
        .distinctUntilChanged()
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allBatches: StateFlow<List<BatchWithStudentCount>> = repoFlow
        .flatMapLatest { it.allBatchesWithCount }
        .distinctUntilChanged()
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allActiveAssignments: StateFlow<List<StudentBatchEntity>> = repoFlow
        .flatMapLatest { it.allActiveAssignments }
        .distinctUntilChanged()
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allInvoices: StateFlow<List<InvoiceWithDetails>> = repoFlow
        .flatMapLatest { it.allInvoices }
        .distinctUntilChanged()
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allPayments: StateFlow<List<PaymentWithDetails>> = repoFlow
        .flatMapLatest { it.allPayments }
        .distinctUntilChanged()
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allAttendance: StateFlow<List<AttendanceWithStudent>> = repoFlow
        .flatMapLatest { it.allAttendance }
        .distinctUntilChanged()
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allSessions: StateFlow<List<ClassSessionEntity>> = repoFlow
        .flatMapLatest { it.allSessions }
        .distinctUntilChanged()
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allExpenses: StateFlow<List<ExpenseEntity>> = repoFlow
        .flatMapLatest { it.allExpenses }
        .distinctUntilChanged()
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentAuditLogs: StateFlow<List<AuditLogEntity>> = repoFlow
        .flatMapLatest { it.recentAuditLogs }
        .distinctUntilChanged()
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<TeacherSettings> = repoFlow
        .flatMapLatest { it.settingsFlow }
        .distinctUntilChanged()
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TeacherSettings())

    init {
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) { repository.getSettingsOnce() }
            if (!initialLockEvaluated) {
                initialLockEvaluated = true
                if (loaded.pinEnabled && loaded.pinHash.isNotBlank()) {
                    _isLocked.value = true
                }
            }
            ReminderService.syncLocalReminders(app, loaded)
        }
    }

    // region Navigation Helpers

    fun selectTab(tab: MainTab) {
        _selectedTab.value = tab
        _routeStack.value = emptyList()
    }

    fun navigateTo(route: SubRoute) {
        val current = _routeStack.value
        if (current.lastOrNull() == route) return
        _routeStack.value = current + route
    }

    fun navigateBack(): Boolean {
        val currentStack = _routeStack.value
        if (currentStack.isNotEmpty()) {
            _routeStack.value = currentStack.dropLast(1)
            return true
        }
        if (_selectedTab.value != MainTab.HOME) {
            _selectedTab.value = MainTab.HOME
            return true
        }
        return false
    }

    // endregion

    // region PIN & Auto-lock

    fun onAppBackgrounded() {
        lastBackgroundMillis = System.currentTimeMillis()
    }

    fun onAppForegrounded() {
        val cfg = settings.value
        if (!cfg.pinEnabled || cfg.pinHash.isBlank()) return
        if (lastBackgroundMillis > 0L) {
            val elapsedMinutes = (System.currentTimeMillis() - lastBackgroundMillis) / 60_000L
            if (cfg.autoLockMinutes == 0 || elapsedMinutes >= cfg.autoLockMinutes) {
                _isLocked.value = true
            }
        }
    }

    fun unlockWithPin(pin: String): Boolean {
        val cfg = settings.value
        val ok = SecurityUtils.verifyPin(pin, cfg.pinSalt, cfg.pinHash)
        if (ok) {
            _isLocked.value = false
        }
        return ok
    }

    // endregion

    fun showMessage(msg: String) {
        _snackbarMessage.tryEmit(msg)
    }

    // region Student Actions

    fun saveStudent(
        existingStudent: StudentEntity?,
        name: String,
        admissionDate: String,
        monthlyFeePaise: Long,
        phone: String,
        guardianName: String,
        guardianPhone: String,
        schoolName: String,
        classGrade: String,
        subjects: String,
        address: String,
        notes: String,
        assignedBatchIds: List<Long>,
        onSuccess: (Long) -> Unit
    ) {
        viewModelScope.launch {
            runAction("Student saved") {
                val id = if (existingStudent == null) {
                    repository.addStudent(
                        name = name,
                        admissionDate = admissionDate,
                        monthlyFeePaise = monthlyFeePaise,
                        phone = phone,
                        guardianName = guardianName,
                        guardianPhone = guardianPhone,
                        schoolName = schoolName,
                        classGrade = classGrade,
                        subjects = subjects,
                        address = address,
                        notes = notes,
                        assignedBatchIds = assignedBatchIds
                    )
                } else {
                    repository.updateStudent(
                        existingStudent.copy(
                            name = name,
                            admissionDate = admissionDate,
                            monthlyFeePaise = monthlyFeePaise,
                            phone = phone,
                            guardianName = guardianName,
                            guardianPhone = guardianPhone,
                            schoolName = schoolName,
                            classGrade = classGrade,
                            subjects = subjects,
                            address = address,
                            notes = notes
                        ),
                        assignedBatchIds = assignedBatchIds
                    )
                    existingStudent.id
                }
                withContext(Dispatchers.Main) { onSuccess(id) }
            }
        }
    }

    fun archiveStudent(studentId: Long) {
        viewModelScope.launch {
            runAction("Student archived. Historical records preserved.") {
                repository.archiveStudent(studentId)
            }
        }
    }

    fun restoreStudent(studentId: Long) {
        viewModelScope.launch {
            runAction("Student restored to active list.") {
                repository.restoreStudent(studentId)
            }
        }
    }

    // endregion

    // region Batch Actions

    fun saveBatch(
        existing: BatchEntity?,
        name: String,
        subject: String,
        classGrade: String,
        startTime: String,
        endTime: String,
        teachingDays: String,
        description: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            runAction(if (existing == null) "Batch created" else "Batch updated") {
                if (existing == null) {
                    repository.createBatch(name, subject, classGrade, startTime, endTime, teachingDays, description)
                } else {
                    repository.updateBatch(
                        existing.copy(
                            name = name,
                            subject = subject,
                            classGrade = classGrade,
                            startTime = startTime,
                            endTime = endTime,
                            teachingDays = teachingDays,
                            description = description
                        )
                    )
                }
                withContext(Dispatchers.Main) { onDone() }
            }
        }
    }

    fun toggleBatchArchive(batchId: Long, archive: Boolean) {
        viewModelScope.launch {
            runAction(if (archive) "Batch archived" else "Batch restored") {
                repository.setBatchArchived(batchId, archive)
            }
        }
    }

    fun assignStudentToBatch(studentId: Long, batchId: Long) {
        viewModelScope.launch {
            runAction("Student added to batch") {
                val added = repository.assignStudentToBatch(studentId, batchId)
                if (!added) showMessage("Student is already assigned to this batch.")
            }
        }
    }

    fun removeStudentFromBatch(studentId: Long, batchId: Long) {
        viewModelScope.launch {
            runAction("Student removed from batch") {
                repository.removeStudentFromBatch(studentId, batchId)
            }
        }
    }

    // endregion

    // region Fees & Payments Actions

    fun generateMonthlyInvoices(month: Int, year: Int, studentId: Long? = null) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = withContext(Dispatchers.IO) {
                    repository.generateMonthlyInvoices(month, year, studentId)
                }
                val msg = when {
                    res.createdCount > 0 && res.skippedExistingCount > 0 ->
                        "Generated ${res.createdCount} invoice(s). Skipped ${res.skippedExistingCount} existing."
                    res.createdCount > 0 ->
                        "Generated ${res.createdCount} monthly invoice(s)."
                    else ->
                        "All active students already have invoices for this month."
                }
                showMessage(msg)
            } catch (e: Exception) {
                showMessage(e.message ?: "Failed to generate invoices.")
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun adjustInvoice(invoiceId: Long, discountPaise: Long, adjustmentPaise: Long, notes: String, onDone: () -> Unit) {
        viewModelScope.launch {
            runAction("Invoice updated") {
                repository.updateInvoiceDiscountOrAdjustment(invoiceId, discountPaise, adjustmentPaise, notes)
                withContext(Dispatchers.Main) { onDone() }
            }
        }
    }

    fun recordPayment(
        studentId: Long,
        amountPaise: Long,
        paymentDate: String,
        method: PaymentMethod,
        allocations: List<PaymentAllocationInput>,
        note: String,
        onSuccess: (Long) -> Unit
    ) {
        viewModelScope.launch {
            runAction("Payment recorded & receipt created") {
                val paymentId = repository.recordPayment(
                    studentId = studentId,
                    amountPaise = amountPaise,
                    paymentDate = paymentDate,
                    paymentMethod = method,
                    allocations = allocations,
                    note = note
                )
                withContext(Dispatchers.Main) { onSuccess(paymentId) }
            }
        }
    }

    fun reversePayment(paymentId: Long, reason: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            runAction("Payment reversed. Invoice balances restored.") {
                repository.reversePayment(paymentId, reason)
                withContext(Dispatchers.Main) { onDone() }
            }
        }
    }

    suspend fun loadReceiptData(paymentId: Long): PaymentReceiptData? {
        return withContext(Dispatchers.IO) { repository.getReceiptData(paymentId) }
    }

    // endregion

    // region Attendance Actions

    suspend fun loadSessionAttendance(batchId: Long, date: String) =
        withContext(Dispatchers.IO) { repository.getExistingSessionAttendance(batchId, date) }

    suspend fun loadStudentsInBatch(batchId: Long) =
        withContext(Dispatchers.IO) { repository.getStudentsInBatchOnce(batchId) }

    fun saveAttendance(
        batchId: Long,
        date: String,
        statuses: Map<Long, AttendanceStatus>,
        topic: String,
        isHoliday: Boolean,
        onSaved: () -> Unit = {}
    ) {
        viewModelScope.launch {
            runAction("Attendance saved") {
                repository.saveBatchAttendance(batchId, date, statuses, topic, isHoliday)
                withContext(Dispatchers.Main) { onSaved() }
            }
        }
    }

    // endregion

    // region Expenses Actions

    fun saveExpense(
        existing: ExpenseEntity?,
        name: String,
        amountPaise: Long,
        date: String,
        category: String,
        description: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            runAction(if (existing == null) "Expense added" else "Expense updated") {
                if (existing == null) {
                    repository.addExpense(name, amountPaise, date, category, description)
                } else {
                    repository.updateExpense(
                        existing.copy(
                            name = name,
                            amountPaise = amountPaise,
                            expenseDate = date,
                            category = category,
                            description = description
                        )
                    )
                }
                withContext(Dispatchers.Main) { onDone() }
            }
        }
    }

    fun deleteExpense(expenseId: Long) {
        viewModelScope.launch {
            runAction("Expense deleted") {
                repository.deleteExpense(expenseId)
            }
        }
    }

    // endregion

    // region Settings & Backup/Restore

    fun saveSettings(updated: TeacherSettings, customMessage: String = "Settings saved") {
        viewModelScope.launch {
            runAction(customMessage) {
                repository.saveSettings(updated)
                ReminderService.syncLocalReminders(app, updated)
            }
        }
    }

    fun logFeeReminderSent(studentId: Long, studentName: String, channel: String) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                repository.logAudit(
                    entityType = "FEE_REMINDER",
                    entityId = studentId,
                    action = "SEND_$channel",
                    summary = "Sent $channel fee reminder for $studentName"
                )
            }
        }
    }

    fun createLocalBackup(password: String?, onCreated: (File, BackupMetadata) -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val (file, meta) = withContext(Dispatchers.IO) {
                    val dir = File(app.filesDir, "backups").apply { mkdirs() }
                    val file = File(dir, BackupRestoreService.uniqueLocalBackupFileName())
                    val meta = BackupRestoreService.createBackupToFile(app, file, password)
                    // Reopen DB cleanly after checkpoint/close
                    val newRepo = app.reloadDatabaseAndRepository()
                    repoFlow.value = newRepo
                    newRepo.logAudit("BACKUP", 0L, "BACKUP_EXPORT", "Created validated backup ${file.name}")
                    file to meta
                }
                showMessage("Backup created and verified successfully.")
                onCreated(file, meta)
            } catch (e: Exception) {
                // Ensure DB is reopened on any failure
                withContext(Dispatchers.IO) {
                    repoFlow.value = app.reloadDatabaseAndRepository()
                }
                showMessage("Backup failed: ${e.message}")
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun restoreFromBackup(zipFile: File, password: String?, onRestored: (BackupMetadata) -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val meta = withContext(Dispatchers.IO) {
                    val restored = BackupRestoreService.restoreFromBackupFile(app, zipFile, password)
                    val newRepo = app.reloadDatabaseAndRepository()
                    repoFlow.value = newRepo
                    newRepo.logAudit("BACKUP", 0L, "BACKUP_RESTORE", "Restored backup from ${restored.createdAt}")
                    restored
                }
                showMessage("Backup restored successfully (${meta.studentCount} students).")
                onRestored(meta)
            } catch (e: Exception) {
                withContext(Dispatchers.IO) {
                    repoFlow.value = app.reloadDatabaseAndRepository()
                }
                showMessage("Restore failed: ${e.message}")
            } finally {
                _isBusy.value = false
            }
        }
    }

    // endregion

    private suspend fun runAction(successMessage: String, block: suspend () -> Unit) {
        _isBusy.value = true
        try {
            withContext(Dispatchers.IO) { block() }
            showMessage(successMessage)
        } catch (e: Exception) {
            showMessage(e.message ?: "Operation failed.")
        } finally {
            _isBusy.value = false
        }
    }
}
