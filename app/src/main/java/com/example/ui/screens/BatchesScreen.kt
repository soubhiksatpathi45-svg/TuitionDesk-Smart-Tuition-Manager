package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Class
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.entity.AttendanceStatus
import com.example.data.entity.BatchEntity
import com.example.data.entity.BatchWithStudentCount
import com.example.ui.MainTab
import com.example.ui.SubRoute
import com.example.ui.TuitionViewModel
import com.example.ui.components.AdaptivePairRow
import com.example.ui.components.AdaptiveScreenContainer
import com.example.ui.components.AttendanceStatusBadge
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LocalAdaptiveLayoutInfo
import com.example.ui.components.StatusPill
import com.example.ui.components.StudentAvatar
import com.example.ui.components.SubScreenTopBar
import com.example.ui.components.TuitionCard
import com.example.ui.theme.LocalSemanticColors
import com.example.utils.DateUtils

@Composable
fun BatchesScreen(
    viewModel: TuitionViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val batches by viewModel.allBatches.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val adaptive = LocalAdaptiveLayoutInfo.current
    var showArchived by rememberSaveable { mutableStateOf(false) }
    var editingBatch by remember { mutableStateOf<BatchWithStudentCount?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    val visibleBatches = remember(batches, showArchived) {
        if (showArchived) batches else batches.filter { it.isActive }
    }

    if (showCreateDialog || editingBatch != null) {
        BatchFormDialog(
            existing = editingBatch?.let {
                BatchEntity(
                    id = it.id,
                    name = it.name,
                    subject = it.subject,
                    classGrade = it.classGrade,
                    startTime = it.startTime,
                    endTime = it.endTime,
                    teachingDays = it.teachingDays,
                    description = it.description,
                    isActive = it.isActive,
                    createdAt = it.createdAt
                )
            },
            isBusy = isBusy,
            onDismiss = {
                showCreateDialog = false
                editingBatch = null
            },
            onSave = { name, subject, grade, start, end, days, desc ->
                viewModel.saveBatch(
                    existing = editingBatch?.let {
                        BatchEntity(
                            id = it.id,
                            name = it.name,
                            subject = it.subject,
                            classGrade = it.classGrade,
                            startTime = it.startTime,
                            endTime = it.endTime,
                            teachingDays = it.teachingDays,
                            description = it.description,
                            isActive = it.isActive,
                            createdAt = it.createdAt
                        )
                    },
                    name = name,
                    subject = subject,
                    classGrade = grade,
                    startTime = start,
                    endTime = end,
                    teachingDays = days,
                    description = desc
                ) {
                    showCreateDialog = false
                    editingBatch = null
                }
            }
        )
    }

    Scaffold(
        topBar = {
            SubScreenTopBar(
                title = "Batches",
                subtitle = "${batches.count { it.isActive }} active batches",
                onBack = onBack,
                actions = {
                    TextButton(onClick = { showArchived = !showArchived }) {
                        Text(if (showArchived) "Hide Archived" else "Show All")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("fab_add_batch")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Create batch")
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        AdaptiveScreenContainer(
            maxWidth = 1040.dp,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (visibleBatches.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = adaptive.horizontalPadding, vertical = 16.dp)
                ) {
                    EmptyStateCard(
                        icon = Icons.Default.Class,
                        title = "No Tuition Batches Yet",
                        subtitle = "Organize your classes by creating batches with subject, grade, timings, and teaching days.",
                        actionLabel = "Create First Batch",
                        onAction = { showCreateDialog = true }
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = adaptive.horizontalPadding,
                        end = adaptive.horizontalPadding,
                        top = 16.dp,
                        bottom = 84.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (adaptive.widthDp >= 700.dp) {
                        val pairs = visibleBatches.chunked(2)
                        items(
                            items = pairs,
                            key = { it.first().id },
                            contentType = { "batch_pair" }
                        ) { pair ->
                            AdaptivePairRow(items = pair, spacing = 12.dp) { batch ->
                                BatchItemCard(
                                    batch = batch,
                                    onOpen = { viewModel.navigateTo(SubRoute.BatchDetail(batch.id)) },
                                    onEdit = { editingBatch = batch },
                                    onToggleArchive = { viewModel.toggleBatchArchive(batch.id, batch.isActive) }
                                )
                            }
                        }
                    } else {
                        items(
                            items = visibleBatches,
                            key = { it.id },
                            contentType = { "batch" }
                        ) { batch ->
                            BatchItemCard(
                                batch = batch,
                                onOpen = { viewModel.navigateTo(SubRoute.BatchDetail(batch.id)) },
                                onEdit = { editingBatch = batch },
                                onToggleArchive = { viewModel.toggleBatchArchive(batch.id, batch.isActive) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BatchItemCard(
    batch: BatchWithStudentCount,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onToggleArchive: () -> Unit
) {
    TuitionCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("batch_card_${batch.id}"),
        onClick = onOpen
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(batch.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${batch.subject}${if (batch.classGrade.isNotBlank()) " • ${batch.classGrade}" else ""}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusPill(
                    text = "${batch.studentCount} students",
                    backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${batch.teachingDays}  •  ${batch.startTime} - ${batch.endTime}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Row {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit batch")
                    }
                    IconButton(onClick = onToggleArchive) {
                        Icon(
                            imageVector = if (batch.isActive) Icons.Default.Archive else Icons.Default.Restore,
                            contentDescription = if (batch.isActive) "Archive batch" else "Restore batch"
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun BatchDetailScreen(
    viewModel: TuitionViewModel,
    batchId: Long,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val batches by viewModel.allBatches.collectAsStateWithLifecycle()
    val students by viewModel.allStudents.collectAsStateWithLifecycle()
    val assignments by viewModel.allActiveAssignments.collectAsStateWithLifecycle()
    val allAttendance by viewModel.allAttendance.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    val batch = remember(batches, batchId) { batches.find { it.id == batchId } }
    val assignedStudentIds = remember(assignments, batchId) {
        assignments.filter { it.batchId == batchId && it.isActive }.map { it.studentId }.toSet()
    }
    val batchStudents = remember(students, assignedStudentIds) {
        students.filter { it.id in assignedStudentIds && it.isActive }
    }
    val unassignedActiveStudents = remember(students, assignedStudentIds) {
        students.filter { it.isActive && it.id !in assignedStudentIds }
    }
    val batchAttendance = remember(allAttendance, batchId) {
        allAttendance.filter { it.batchId == batchId }.take(25)
    }

    var showAddStudentDialog by remember { mutableStateOf(false) }
    var studentToRemove by remember { mutableStateOf<Pair<Long, String>?>(null) }

    if (batch == null) {
        Scaffold(topBar = { SubScreenTopBar("Batch Details", onBack) }) { p ->
            Column(Modifier.padding(p).padding(24.dp)) { Text("Batch not found.") }
        }
        return
    }

    if (showAddStudentDialog) {
        AlertDialog(
            onDismissRequest = { showAddStudentDialog = false },
            title = { Text("Add Student to ${batch.name}") },
            text = {
                if (unassignedActiveStudents.isEmpty()) {
                    Text("All active students are already assigned to this batch.")
                } else {
                    LazyColumn(
                        modifier = Modifier.height(280.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(
                            items = unassignedActiveStudents,
                            key = { it.id },
                            contentType = { "unassigned_student" }
                        ) { stu ->
                            TuitionCard(
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    viewModel.assignStudentToBatch(stu.id, batchId)
                                    showAddStudentDialog = false
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StudentAvatar(stu.name)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(stu.name, style = MaterialTheme.typography.titleSmall)
                                        if (stu.classGrade.isNotBlank()) {
                                            Text(
                                                stu.classGrade,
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
            },
            confirmButton = {
                TextButton(onClick = { showAddStudentDialog = false }) { Text("Close") }
            }
        )
    }

    studentToRemove?.let { (stuId, stuName) ->
        ConfirmActionDialog(
            title = "Remove from Batch?",
            message = "Remove $stuName from ${batch.name}? Their past attendance and fee records will remain safe.",
            confirmLabel = "Remove",
            isDestructive = true,
            onConfirm = {
                viewModel.removeStudentFromBatch(stuId, batchId)
                studentToRemove = null
            },
            onDismiss = { studentToRemove = null }
        )
    }

    val adaptive = LocalAdaptiveLayoutInfo.current
    Scaffold(
        topBar = {
            SubScreenTopBar(
                title = batch.name,
                subtitle = "${batch.subject} • ${batch.startTime} - ${batch.endTime}",
                onBack = onBack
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
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = adaptive.horizontalPadding, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
            item {
                TuitionCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Batch Schedule", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Days: ${batch.teachingDays}  •  Time: ${batch.startTime} - ${batch.endTime}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        if (batch.classGrade.isNotBlank()) {
                            Text("Class / Grade: ${batch.classGrade}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (batch.description.isNotBlank()) {
                            Text(
                                batch.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { showAddStudentDialog = true },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.PersonAdd, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Add Student")
                            }
                            Button(
                                onClick = { viewModel.openAttendanceForBatch(batchId) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.HowToReg, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Attendance")
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    "Assigned Students (${batchStudents.size})",
                    style = MaterialTheme.typography.titleMedium
                )
            }

            if (batchStudents.isEmpty()) {
                item {
                    TuitionCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "No students assigned to this batch yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(
                    items = batchStudents,
                    key = { it.id },
                    contentType = { "batch_student" }
                ) { stu ->
                    TuitionCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { viewModel.navigateTo(SubRoute.StudentDetail(stu.id)) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StudentAvatar(stu.name)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(stu.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    stu.classGrade.ifBlank { stu.phone.ifBlank { "Active student" } },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { studentToRemove = stu.id to stu.name }) {
                                Icon(
                                    Icons.Default.PersonRemove,
                                    contentDescription = "Remove from batch",
                                    tint = LocalSemanticColors.current.danger
                                )
                            }
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Recent Batch Attendance (${batchAttendance.size})",
                    style = MaterialTheme.typography.titleMedium
                )
            }

            if (batchAttendance.isEmpty()) {
                item {
                    TuitionCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "No attendance marked for this batch yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(
                    items = batchAttendance,
                    key = { it.id },
                    contentType = { "batch_attendance" }
                ) { rec ->
                    TuitionCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(rec.studentName, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    DateUtils.formatDisplayDate(rec.attendanceDate, settings.dateFormat),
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BatchFormDialog(
    existing: BatchEntity?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var subject by remember { mutableStateOf(existing?.subject ?: "") }
    var classGrade by remember { mutableStateOf(existing?.classGrade ?: "") }
    var startTime by remember { mutableStateOf(existing?.startTime ?: "16:00") }
    var endTime by remember { mutableStateOf(existing?.endTime ?: "17:00") }
    var selectedDays by remember {
        mutableStateOf(
            (existing?.teachingDays ?: "MON,WED,FRI")
                .split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        )
    }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Create Batch" else "Edit Batch") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (error != null) {
                    Text(error!!, color = LocalSemanticColors.current.danger, style = MaterialTheme.typography.bodySmall)
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text("Batch Name *") },
                    placeholder = { Text("e.g. Morning Maths A") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = subject,
                        onValueChange = { subject = it; error = null },
                        label = { Text("Subject *") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = classGrade,
                        onValueChange = { classGrade = it },
                        label = { Text("Class") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startTime,
                        onValueChange = { startTime = it },
                        label = { Text("Start Time") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endTime,
                        onValueChange = { endTime = it },
                        label = { Text("End Time") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text("Teaching Days", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    DateUtils.WEEK_DAYS.forEach { day ->
                        val active = selectedDays.contains(day)
                        FilterChip(
                            selected = active,
                            onClick = {
                                selectedDays = if (active) selectedDays - day else selectedDays + day
                            },
                            label = { Text(day, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (Optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy,
                onClick = {
                    when {
                        name.trim().isEmpty() -> error = "Batch name is required."
                        subject.trim().isEmpty() -> error = "Subject is required."
                        selectedDays.isEmpty() -> error = "Select at least one teaching day."
                        else -> onSave(
                            name.trim(),
                            subject.trim(),
                            classGrade.trim(),
                            startTime.trim(),
                            endTime.trim(),
                            DateUtils.WEEK_DAYS.filter { it in selectedDays }.joinToString(","),
                            description.trim()
                        )
                    }
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
