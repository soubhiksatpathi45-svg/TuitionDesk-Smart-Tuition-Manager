package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.entity.AttendanceStatus
import com.example.data.entity.PaymentMethod
import com.example.data.entity.StudentEntity
import com.example.services.ParentReminderService
import com.example.ui.SubRoute
import com.example.ui.TuitionViewModel
import com.example.ui.components.AdaptiveScreenContainer
import com.example.ui.components.AttendanceStatusBadge
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.InvoiceStatusBadge
import com.example.ui.components.LocalAdaptiveLayoutInfo
import com.example.ui.components.StatusPill
import com.example.ui.components.StudentAvatar
import com.example.ui.components.SubScreenTopBar
import com.example.ui.components.TuitionCard
import com.example.ui.theme.LocalSemanticColors
import com.example.utils.DateUtils
import com.example.utils.MoneyUtils
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudentFormScreen(
    viewModel: TuitionViewModel,
    studentId: Long?,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val allStudents by viewModel.allStudents.collectAsStateWithLifecycle()
    val allBatches by viewModel.allBatches.collectAsStateWithLifecycle()
    val allAssignments by viewModel.allActiveAssignments.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val adaptive = LocalAdaptiveLayoutInfo.current

    val existing: StudentEntity? = remember(allStudents, studentId) {
        studentId?.let { id -> allStudents.find { it.id == id } }
    }

    // Use rememberSaveable + one-time initialization so live DB emissions or window resizes never wipe unsaved edits
    var name by rememberSaveable(studentId) { mutableStateOf("") }
    var admissionDate by rememberSaveable(studentId) { mutableStateOf(DateUtils.todayIso()) }
    var monthlyFeeInput by rememberSaveable(studentId) { mutableStateOf("") }
    var phone by rememberSaveable(studentId) { mutableStateOf("") }
    var guardianName by rememberSaveable(studentId) { mutableStateOf("") }
    var guardianPhone by rememberSaveable(studentId) { mutableStateOf("") }
    var schoolName by rememberSaveable(studentId) { mutableStateOf("") }
    var classGrade by rememberSaveable(studentId) { mutableStateOf("") }
    var subjects by rememberSaveable(studentId) { mutableStateOf("") }
    var address by rememberSaveable(studentId) { mutableStateOf("") }
    var notes by rememberSaveable(studentId) { mutableStateOf("") }
    var formInitialized by rememberSaveable(studentId) { mutableStateOf(false) }

    LaunchedEffect(existing?.id) {
        if (!formInitialized && existing != null) {
            name = existing.name
            admissionDate = existing.admissionDate
            monthlyFeeInput = if (existing.monthlyFeePaise == 0L) {
                "0"
            } else {
                MoneyUtils.paiseToInputString(existing.monthlyFeePaise)
            }
            phone = existing.phone
            guardianName = existing.guardianName
            guardianPhone = existing.guardianPhone
            schoolName = existing.schoolName
            classGrade = existing.classGrade
            subjects = existing.subjects
            address = existing.address
            notes = existing.notes
            formInitialized = true
        }
    }

    var selectedBatchIds by remember(studentId) { mutableStateOf<Set<Long>>(emptySet()) }
    var batchesInitialized by remember(studentId) { mutableStateOf(false) }

    LaunchedEffect(existing?.id, allAssignments) {
        if (!batchesInitialized && existing != null) {
            selectedBatchIds = allAssignments
                .filter { it.studentId == existing.id && it.isActive }
                .map { it.batchId }
                .toSet()
            batchesInitialized = true
        }
    }
    var formError by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            SubScreenTopBar(
                title = if (existing == null) "Add Student" else "Edit Student",
                subtitle = if (existing != null) "Historical invoices stay unchanged if monthly fee changes" else null,
                onBack = onBack
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        AdaptiveScreenContainer(
            maxWidth = adaptive.formMaxWidth,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = adaptive.horizontalPadding, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (formError != null) {
                    StatusPill(
                        text = formError!!,
                        backgroundColor = LocalSemanticColors.current.dangerContainer,
                        contentColor = LocalSemanticColors.current.danger
                    )
                }

                TuitionCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Required Details", style = MaterialTheme.typography.titleMedium)

                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it; formError = null },
                            label = { Text("Student Name *") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("student_name_input")
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = admissionDate,
                                onValueChange = { admissionDate = it; formError = null },
                                label = { Text("Admission Date *") },
                                placeholder = { Text("YYYY-MM-DD") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("student_admission_input")
                            )
                            OutlinedTextField(
                                value = monthlyFeeInput,
                                onValueChange = { monthlyFeeInput = it; formError = null },
                                label = { Text("Monthly Fee *") },
                                placeholder = { Text("e.g. 500") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("student_fee_input")
                            )
                        }
                    }
                }

                TuitionCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Academic & Contact Info", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = classGrade,
                                onValueChange = { classGrade = it },
                                label = { Text("Class / Grade") },
                                placeholder = { Text("e.g. Class 10") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = subjects,
                                onValueChange = { subjects = it },
                                label = { Text("Subjects") },
                                placeholder = { Text("Maths, Science") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = schoolName,
                            onValueChange = { schoolName = it },
                            label = { Text("School Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it },
                            label = { Text("Student Phone") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = guardianName,
                                onValueChange = { guardianName = it },
                                label = { Text("Guardian Name") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = guardianPhone,
                                onValueChange = { guardianPhone = it },
                                label = { Text("Guardian Phone") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = address,
                            onValueChange = { address = it },
                            label = { Text("Address") },
                            maxLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it },
                            label = { Text("Additional Notes") },
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                val activeBatches = remember(allBatches) { allBatches.filter { it.isActive } }
                if (activeBatches.isNotEmpty()) {
                    TuitionCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Assigned Batches", style = MaterialTheme.typography.titleMedium)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                activeBatches.forEach { batch ->
                                    val selected = selectedBatchIds.contains(batch.id)
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            selectedBatchIds = if (selected) {
                                                selectedBatchIds - batch.id
                                            } else {
                                                selectedBatchIds + batch.id
                                            }
                                        },
                                        label = { Text("${batch.name} (${batch.subject})") }
                                    )
                                }
                            }
                        }
                    }
                }

                Button(
                    enabled = !isBusy,
                    onClick = {
                        val trimmed = name.trim()
                        val feePaise = MoneyUtils.parseRupeesToPaise(monthlyFeeInput)
                        when {
                            trimmed.isEmpty() -> formError = "Student name is required."
                            !DateUtils.isValidIsoDate(admissionDate.trim()) ->
                                formError = "Enter a valid admission date in YYYY-MM-DD format."
                            feePaise == null || feePaise < 0L ->
                                formError = "Enter a valid monthly tuition fee amount."
                            else -> {
                                viewModel.saveStudent(
                                    existingStudent = existing,
                                    name = trimmed,
                                    admissionDate = admissionDate.trim(),
                                    monthlyFeePaise = feePaise,
                                    phone = phone,
                                    guardianName = guardianName,
                                    guardianPhone = guardianPhone,
                                    schoolName = schoolName,
                                    classGrade = classGrade,
                                    subjects = subjects,
                                    address = address,
                                    notes = notes,
                                    assignedBatchIds = selectedBatchIds.toList(),
                                    onSuccess = { onBack() }
                                )
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("save_student_button")
                ) {
                    Text(if (existing == null) "Save Student" else "Update Student")
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
fun StudentDetailScreen(
    viewModel: TuitionViewModel,
    studentId: Long,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val allStudents by viewModel.allStudents.collectAsStateWithLifecycle()
    val student = remember(allStudents, studentId) { allStudents.find { it.id == studentId } }
    var showArchiveConfirm by remember { mutableStateOf(false) }

    if (student != null && showArchiveConfirm) {
        ConfirmActionDialog(
            title = if (student.isActive) "Archive Student?" else "Restore Student?",
            message = if (student.isActive) {
                "Archiving ${student.name} hides them from active lists and future monthly invoice runs while preserving all past fee ledgers, receipts, and attendance records."
            } else {
                "Restore ${student.name} back to your active student list?"
            },
            confirmLabel = if (student.isActive) "Archive" else "Restore",
            isDestructive = student.isActive,
            onConfirm = {
                showArchiveConfirm = false
                if (student.isActive) viewModel.archiveStudent(student.id)
                else viewModel.restoreStudent(student.id)
            },
            onDismiss = { showArchiveConfirm = false }
        )
    }

    Scaffold(
        topBar = {
            SubScreenTopBar(
                title = student?.name ?: "Student Profile",
                subtitle = student?.let { if (it.isActive) "Active Student" else "Archived Student" },
                onBack = onBack,
                actions = {
                    if (student != null) {
                        IconButton(
                            onClick = { viewModel.navigateTo(SubRoute.StudentForm(student.id)) },
                            modifier = Modifier.testTag("edit_student_button")
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit student")
                        }
                        IconButton(
                            onClick = { showArchiveConfirm = true },
                            modifier = Modifier.testTag("archive_student_button")
                        ) {
                            Icon(
                                imageVector = if (student.isActive) Icons.Default.Archive else Icons.Default.Restore,
                                contentDescription = if (student.isActive) "Archive student" else "Restore student"
                            )
                        }
                    }
                }
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        AdaptiveScreenContainer(
            maxWidth = 960.dp,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            StudentDetailPane(
                viewModel = viewModel,
                studentId = studentId,
                isEmbeddedSplitPane = false
            )
        }
    }
}

/**
 * Reusable student detail content used by both full-screen StudentDetailScreen
 * and the Tablet / Android Laptop List-Detail split pane inside StudentsScreen.
 */
@Composable
fun StudentDetailPane(
    viewModel: TuitionViewModel,
    studentId: Long,
    isEmbeddedSplitPane: Boolean,
    modifier: Modifier = Modifier
) {
    val allStudents by viewModel.allStudents.collectAsStateWithLifecycle()
    val allBatches by viewModel.allBatches.collectAsStateWithLifecycle()
    val allAssignments by viewModel.allActiveAssignments.collectAsStateWithLifecycle()
    val allInvoices by viewModel.allInvoices.collectAsStateWithLifecycle()
    val allPayments by viewModel.allPayments.collectAsStateWithLifecycle()
    val allAttendance by viewModel.allAttendance.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val adaptive = LocalAdaptiveLayoutInfo.current

    val student = remember(allStudents, studentId) { allStudents.find { it.id == studentId } }
    val studentBatches = remember(allBatches, allAssignments, studentId) {
        val ids = allAssignments.filter { it.studentId == studentId && it.isActive }.map { it.batchId }.toSet()
        allBatches.filter { it.id in ids }
    }
    val studentInvoices = remember(allInvoices, studentId) {
        allInvoices.filter { it.studentId == studentId }
    }
    val studentPayments = remember(allPayments, studentId) {
        allPayments.filter { it.studentId == studentId }
    }
    val studentAttendance = remember(allAttendance, studentId) {
        allAttendance.filter { it.studentId == studentId }
    }

    val outstandingPaise = remember(studentInvoices) {
        studentInvoices.sumOf { it.remainingBalancePaise }
    }
    val attendanceStats = remember(studentAttendance) {
        viewModel.repository.calculateAttendanceStats(studentAttendance)
    }

    var selectedSubTab by rememberSaveable(studentId) { mutableIntStateOf(0) }
    var showArchiveConfirm by remember(studentId) { mutableStateOf(false) }
    var showReminderComposer by remember(studentId) { mutableStateOf(false) }

    val semantic = LocalSemanticColors.current
    val currency = settings.currencySymbol
    val dateFormat = settings.dateFormat

    if (student == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "Select a student to view their profile, ledger, payments, and attendance.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    if (showReminderComposer && outstandingPaise > 0L) {
        val pendingOnly = studentInvoices.filter { it.remainingBalancePaise > 0L }
        val studentSummary = remember(student, pendingOnly) {
            ParentReminderService.buildDueSummaries(listOf(student), pendingOnly).firstOrNull()
        }
        if (studentSummary != null) {
            ReminderComposerDialog(
                summary = studentSummary,
                settings = settings,
                onDismiss = { showReminderComposer = false },
                onSaveCustomTemplate = { newTpl ->
                    viewModel.saveSettings(
                        settings.copy(customReminderTemplate = newTpl),
                        "Custom reminder template saved"
                    )
                },
                onReminderSent = { channel, msg ->
                    viewModel.logFeeReminderSent(student.id, student.name, channel)
                    viewModel.showMessage(msg)
                },
                onShowMessage = { viewModel.showMessage(it) }
            )
        }
    }

    if (showArchiveConfirm) {
        ConfirmActionDialog(
            title = if (student.isActive) "Archive Student?" else "Restore Student?",
            message = if (student.isActive) {
                "Archiving ${student.name} hides them from active lists and future monthly invoice runs while preserving all past fee ledgers, receipts, and attendance records."
            } else {
                "Restore ${student.name} back to your active student list?"
            },
            confirmLabel = if (student.isActive) "Archive" else "Restore",
            isDestructive = student.isActive,
            onConfirm = {
                showArchiveConfirm = false
                if (student.isActive) viewModel.archiveStudent(student.id)
                else viewModel.restoreStudent(student.id)
            },
            onDismiss = { showArchiveConfirm = false }
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = adaptive.horizontalPadding,
            vertical = 16.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Profile Summary Card
        item {
            TuitionCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StudentAvatar(name = student.name, isActive = student.isActive)
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(student.name, style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = "Admitted ${DateUtils.formatDisplayDate(student.admissionDate, dateFormat)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!student.isActive) {
                            StatusPill(
                                "Archived",
                                MaterialTheme.colorScheme.surfaceVariant,
                                MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isEmbeddedSplitPane) {
                            IconButton(
                                onClick = { viewModel.navigateTo(SubRoute.StudentForm(student.id)) },
                                modifier = Modifier.testTag("split_edit_student_button")
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit student")
                            }
                            IconButton(
                                onClick = { showArchiveConfirm = true },
                                modifier = Modifier.testTag("split_archive_student_button")
                            ) {
                                Icon(
                                    imageVector = if (student.isActive) Icons.Default.Archive else Icons.Default.Restore,
                                    contentDescription = if (student.isActive) "Archive student" else "Restore student"
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricMiniBox(
                            label = "Monthly Fee",
                            value = MoneyUtils.formatPaise(student.monthlyFeePaise, currency),
                            modifier = Modifier.weight(1f)
                        )
                        MetricMiniBox(
                            label = "Outstanding",
                            value = MoneyUtils.formatPaise(outstandingPaise, currency),
                            highlightColor = if (outstandingPaise > 0L) semantic.danger else semantic.success,
                            modifier = Modifier.weight(1f)
                        )
                        MetricMiniBox(
                            label = "Attendance",
                            value = if (attendanceStats.workingSessions > 0) {
                                "${attendanceStats.percentage.roundToInt()}%"
                            } else "—",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                viewModel.navigateTo(SubRoute.CollectPayment(preselectedStudentId = student.id))
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("student_collect_fee_btn")
                        ) {
                            Icon(Icons.Default.Payments, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Collect Fee")
                        }
                        OutlinedButton(
                            onClick = {
                                viewModel.generateMonthlyInvoices(
                                    DateUtils.currentMonth(),
                                    DateUtils.currentYear(),
                                    student.id
                                )
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Bill This Month")
                        }
                    }

                    if (outstandingPaise > 0L) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { showReminderComposer = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("student_remind_parent_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Send WhatsApp / SMS Fee Reminder")
                        }
                    }
                }
            }
        }

        // Sub-tabs: Profile | Fee Ledger | Payments | Attendance
        item {
            ScrollableTabRow(
                selectedTabIndex = selectedSubTab,
                edgePadding = 0.dp
            ) {
                listOf("Profile", "Fee Ledger", "Payments", "Attendance").forEachIndexed { idx, title ->
                    Tab(
                        selected = selectedSubTab == idx,
                        onClick = { selectedSubTab = idx },
                        text = {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }
            }
        }

        when (selectedSubTab) {
            0 -> {
                item {
                    TuitionCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Personal & Guardian Information", style = MaterialTheme.typography.titleMedium)
                            ProfileInfoRow("Class / Grade", student.classGrade.ifBlank { "—" })
                            ProfileInfoRow("Subjects", student.subjects.ifBlank { "—" })
                            ProfileInfoRow("School", student.schoolName.ifBlank { "—" })
                            ProfileInfoRow("Student Phone", student.phone.ifBlank { "—" })
                            HorizontalDivider()
                            ProfileInfoRow("Guardian Name", student.guardianName.ifBlank { "—" })
                            ProfileInfoRow("Guardian Phone", student.guardianPhone.ifBlank { "—" })
                            ProfileInfoRow("Address", student.address.ifBlank { "—" })
                            if (student.notes.isNotBlank()) {
                                HorizontalDivider()
                                ProfileInfoRow("Notes", student.notes)
                            }
                        }
                    }
                }
                item {
                    TuitionCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Assigned Batches (${studentBatches.size})", style = MaterialTheme.typography.titleMedium)
                            if (studentBatches.isEmpty()) {
                                Text(
                                    "Not assigned to any batch yet. Edit student or open Batches to assign.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                studentBatches.forEach { b ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(b.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                        Text(
                                            "${b.teachingDays} • ${b.startTime}-${b.endTime}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                if (studentInvoices.isEmpty()) {
                    item {
                        TuitionCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                "No invoices generated for this student yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(studentInvoices, key = { it.id }) { inv ->
                        TuitionCard(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                if (inv.remainingBalancePaise > 0L) {
                                    viewModel.navigateTo(SubRoute.CollectPayment(student.id, inv.id))
                                }
                            }
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        DateUtils.monthYearLabel(inv.feeMonth, inv.feeYear),
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    InvoiceStatusBadge(inv.status)
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        "Payable: ${MoneyUtils.formatPaise(inv.finalPayablePaise, currency)}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Text(
                                        "Paid: ${MoneyUtils.formatPaise(inv.allocatedPaidPaise, currency)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = semantic.success
                                    )
                                    Text(
                                        "Due: ${MoneyUtils.formatPaise(inv.remainingBalancePaise, currency)}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (inv.remainingBalancePaise > 0L) semantic.danger else semantic.success
                                    )
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                if (studentPayments.isEmpty()) {
                    item {
                        TuitionCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                "No payments recorded for this student yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(studentPayments, key = { it.id }) { pay ->
                        TuitionCard(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { viewModel.navigateTo(SubRoute.ReceiptPreview(pay.id)) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(pay.receiptNumber, style = MaterialTheme.typography.titleMedium)
                                        if (pay.isReversed) {
                                            StatusPill("REVERSED", semantic.dangerContainer, semantic.danger)
                                        }
                                    }
                                    Text(
                                        "${DateUtils.formatDisplayDate(pay.paymentDate, dateFormat)} • ${PaymentMethod.fromCode(pay.paymentMethod).label}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        MoneyUtils.formatPaise(pay.amountPaise, currency),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (pay.isReversed) semantic.danger else semantic.success
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        Icons.Default.ReceiptLong,
                                        contentDescription = "View receipt",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            3 -> {
                item {
                    TuitionCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceAround
                        ) {
                            MetricMiniBox("Present", attendanceStats.presentCount.toString(), semantic.success)
                            MetricMiniBox("Absent", attendanceStats.absentCount.toString(), semantic.danger)
                            MetricMiniBox("Excused", attendanceStats.excusedCount.toString(), semantic.warning)
                            MetricMiniBox("Holidays", attendanceStats.holidayCount.toString())
                        }
                    }
                }
                if (studentAttendance.isEmpty()) {
                    item {
                        TuitionCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                "No attendance records found for this student yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(studentAttendance, key = { it.id }) { rec ->
                        TuitionCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        DateUtils.formatDisplayDate(rec.attendanceDate, dateFormat),
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        rec.batchName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                AttendanceStatusBadge(AttendanceStatus.fromCode(rec.status))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricMiniBox(
    label: String,
    value: String,
    highlightColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                MaterialTheme.shapes.small
            )
            .padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = highlightColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ProfileInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.42f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(0.58f)
        )
    }
}
