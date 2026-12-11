package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BeachAccess
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Class
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.entity.AttendanceStatus
import com.example.data.entity.StudentEntity
import com.example.ui.SubRoute
import com.example.ui.TuitionViewModel
import com.example.ui.components.AdaptivePairRow
import com.example.ui.components.AttendanceStatusBadge
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LocalAdaptiveLayoutInfo
import com.example.ui.components.StatusPill
import com.example.ui.components.StudentAvatar
import com.example.ui.components.TuitionCard
import com.example.ui.theme.LocalSemanticColors
import com.example.utils.DateUtils
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun AttendanceScreen(
    viewModel: TuitionViewModel,
    contentPadding: PaddingValues = PaddingValues(0.dp)
) {
    val batches by viewModel.allBatches.collectAsStateWithLifecycle()
    val allAttendance by viewModel.allAttendance.collectAsStateWithLifecycle()
    val allAssignments by viewModel.allActiveAssignments.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val selectedDate by viewModel.attendanceSelectedDate.collectAsStateWithLifecycle()
    val persistedBatchId by viewModel.attendanceSelectedBatchId.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val adaptive = LocalAdaptiveLayoutInfo.current
    val activeBatches = remember(batches) { batches.filter { it.isActive } }
    val semantic = LocalSemanticColors.current
    val dateFormat = settings.dateFormat
    val todayIso = remember { DateUtils.todayIso() }

    // Keep selected batch stable across DB updates instead of snapping back to the first batch
    val selectedBatchId: Long? = remember(activeBatches, persistedBatchId) {
        when {
            persistedBatchId != null && activeBatches.any { it.id == persistedBatchId } -> persistedBatchId
            else -> activeBatches.firstOrNull()?.id
        }
    }

    LaunchedEffect(selectedBatchId) {
        if (selectedBatchId != null && persistedBatchId != selectedBatchId) {
            viewModel.attendanceSelectedBatchId.value = selectedBatchId
        }
    }

    // Track assigned student IDs for the active batch so newly enrolled students show up live
    val assignedIdsKey = remember(allAssignments, selectedBatchId) {
        selectedBatchId?.let { bid ->
            allAssignments.filter { it.batchId == bid && it.isActive }.map { it.studentId }.sorted()
        } ?: emptyList()
    }

    var activeTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Mark Attendance, 1 = History & Report
    var filterMonthPrefix by rememberSaveable { mutableStateOf(DateUtils.todayIso().substring(0, 7)) }
    var filterBatchId by rememberSaveable { mutableStateOf<Long?>(null) }

    var topic by remember { mutableStateOf("") }
    var isHoliday by remember { mutableStateOf(false) }
    var batchStudents by remember { mutableStateOf<List<StudentEntity>>(emptyList()) }
    var existingSessionFound by remember { mutableStateOf(false) }
    var showEditConfirm by remember { mutableStateOf(false) }

    val studentStatuses = remember { mutableStateMapOf<Long, AttendanceStatus>() }
    var lastLoadedKey by remember { mutableStateOf<Pair<Long, String>?>(null) }

    // Load students & any previously saved attendance for selected batch + date (and react to roster updates)
    LaunchedEffect(selectedBatchId, selectedDate, assignedIdsKey) {
        val bid = selectedBatchId ?: return@LaunchedEffect
        val students = viewModel.loadStudentsInBatch(bid)
        batchStudents = students
        val currentKey = bid to selectedDate
        if (lastLoadedKey != currentKey) {
            val (session, savedMap) = viewModel.loadSessionAttendance(bid, selectedDate)
            existingSessionFound = session != null
            topic = session?.topic ?: ""
            isHoliday = session?.isHoliday ?: false
            studentStatuses.clear()
            students.forEach { stu ->
                studentStatuses[stu.id] = savedMap[stu.id] ?: if (isHoliday) AttendanceStatus.HOLIDAY else AttendanceStatus.PRESENT
            }
            lastLoadedKey = currentKey
        } else {
            // Preserve unsaved toggles while syncing added/removed students
            val activeIds = students.map { it.id }.toSet()
            studentStatuses.keys.retainAll(activeIds)
            students.forEach { stu ->
                if (!studentStatuses.containsKey(stu.id)) {
                    studentStatuses[stu.id] = if (isHoliday) AttendanceStatus.HOLIDAY else AttendanceStatus.PRESENT
                }
            }
        }
    }

    if (showEditConfirm) {
        ConfirmActionDialog(
            title = "Update Existing Attendance?",
            message = "Attendance was already saved for this batch on ${DateUtils.formatDisplayDate(selectedDate, dateFormat)}. Do you want to update it with your changes?",
            confirmLabel = "Update",
            onConfirm = {
                showEditConfirm = false
                val bid = selectedBatchId ?: return@ConfirmActionDialog
                viewModel.saveAttendance(bid, selectedDate, studentStatuses.toMap(), topic, isHoliday) {
                    existingSessionFound = true
                }
            },
            onDismiss = { showEditConfirm = false }
        )
    }

    val presentCnt = studentStatuses.values.count { it == AttendanceStatus.PRESENT }
    val absentCnt = studentStatuses.values.count { it == AttendanceStatus.ABSENT }
    val excusedCnt = studentStatuses.values.count { it == AttendanceStatus.EXCUSED }
    val holidayCnt = studentStatuses.values.count { it == AttendanceStatus.HOLIDAY }

    val onSaveClick: () -> Unit = {
        val bid = selectedBatchId
        if (bid != null && !isBusy) {
            if (existingSessionFound) {
                showEditConfirm = true
            } else {
                viewModel.saveAttendance(
                    bid,
                    selectedDate,
                    studentStatuses.toMap(),
                    topic,
                    isHoliday
                ) {
                    existingSessionFound = true
                }
            }
        }
    }

    val sessionControlsContent: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TuitionCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                viewModel.attendanceSelectedDate.value = DateUtils.shiftIsoDate(selectedDate, -1)
                            }
                        ) {
                            Icon(Icons.Default.ChevronLeft, contentDescription = "Previous day")
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                DateUtils.formatDisplayDate(selectedDate, dateFormat),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (existingSessionFound) {
                                    StatusPill("Saved", semantic.successContainer, semantic.success)
                                }
                                if (selectedDate != todayIso) {
                                    TextButton(
                                        onClick = { viewModel.attendanceSelectedDate.value = todayIso },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                    ) {
                                        Text("Today", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                        IconButton(
                            onClick = {
                                viewModel.attendanceSelectedDate.value = DateUtils.shiftIsoDate(selectedDate, 1)
                            }
                        ) {
                            Icon(Icons.Default.ChevronRight, contentDescription = "Next day")
                        }
                    }

                    // Batch chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        activeBatches.forEach { batch ->
                            FilterChip(
                                selected = selectedBatchId == batch.id,
                                onClick = { viewModel.attendanceSelectedBatchId.value = batch.id },
                                label = { Text("${batch.name} (${batch.studentCount})") }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = topic,
                        onValueChange = { topic = it },
                        label = { Text("Class Topic / Note (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilledTonalButton(
                        onClick = {
                            isHoliday = false
                            batchStudents.forEach { studentStatuses[it.id] = AttendanceStatus.PRESENT }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("mark_all_present_btn")
                    ) {
                        Icon(Icons.Default.DoneAll, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("All Present")
                    }
                    OutlinedButton(
                        onClick = {
                            isHoliday = true
                            batchStudents.forEach { studentStatuses[it.id] = AttendanceStatus.HOLIDAY }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.BeachAccess, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Holiday")
                    }
                }

                if (batchStudents.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        StatusPill("P: $presentCnt", semantic.successContainer, semantic.success)
                        StatusPill("A: $absentCnt", semantic.dangerContainer, semantic.danger)
                        StatusPill("E: $excusedCnt", semantic.warningContainer, semantic.warning)
                        StatusPill("H: $holidayCnt", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(
                top = contentPadding.calculateTopPadding() + 12.dp,
                bottom = contentPadding.calculateBottomPadding(),
                start = adaptive.horizontalPadding,
                end = adaptive.horizontalPadding
            )
            .testTag("attendance_screen")
    ) {
        Text("Attendance", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Fast batch-wise daily attendance & monthly insights",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(10.dp))

        TabRow(selectedTabIndex = activeTab) {
            Tab(
                selected = activeTab == 0,
                onClick = { activeTab = 0 },
                text = { Text("Take Attendance") }
            )
            Tab(
                selected = activeTab == 1,
                onClick = { activeTab = 1 },
                text = { Text("History & Summary") }
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (activeTab == 0) {
            if (activeBatches.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Default.Class,
                    title = "Create a Batch First",
                    subtitle = "Attendance is tracked per batch and class date so records stay accurate and duplicate-free.",
                    actionLabel = "Go to Batches",
                    onAction = { viewModel.navigateTo(SubRoute.Batches) }
                )
            } else if (adaptive.isExpandedOrLarger) {
                // Tablet & Android Laptop 2-pane Attendance Workspace
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .width(340.dp)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        sessionControlsContent()
                        if (batchStudents.isNotEmpty()) {
                            Button(
                                enabled = !isBusy,
                                onClick = onSaveClick,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("save_attendance_button")
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (existingSessionFound) "Update Attendance" else "Save Attendance")
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                    }

                    VerticalDivider(color = semantic.cardBorder, thickness = 1.dp)

                    if (batchStudents.isEmpty()) {
                        Box(modifier = Modifier.weight(1f)) {
                            EmptyStateCard(
                                icon = Icons.Default.HowToReg,
                                title = "No Students in This Batch",
                                subtitle = "Assign active students to this batch before marking attendance.",
                                actionLabel = "Open Batch",
                                onAction = {
                                    selectedBatchId?.let { viewModel.navigateTo(SubRoute.BatchDetail(it)) }
                                }
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            contentPadding = PaddingValues(bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(
                                items = batchStudents,
                                key = { it.id },
                                contentType = { "attendance_row" }
                            ) { stu ->
                                AttendanceStudentRowCard(
                                    student = stu,
                                    currentStatus = studentStatuses[stu.id] ?: AttendanceStatus.PRESENT,
                                    onSelectStatus = { st ->
                                        if (st != AttendanceStatus.HOLIDAY) isHoliday = false
                                        studentStatuses[stu.id] = st
                                    }
                                )
                            }
                        }
                    }
                }
            } else {
                // Handheld Phone & Medium Portrait vertical flow
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item { sessionControlsContent() }

                    if (batchStudents.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Default.HowToReg,
                                title = "No Students in This Batch",
                                subtitle = "Assign active students to this batch before marking attendance.",
                                actionLabel = "Open Batch",
                                onAction = {
                                    selectedBatchId?.let { viewModel.navigateTo(SubRoute.BatchDetail(it)) }
                                }
                            )
                        }
                    } else {
                        items(
                            items = batchStudents,
                            key = { it.id },
                            contentType = { "attendance_row" }
                        ) { stu ->
                            AttendanceStudentRowCard(
                                student = stu,
                                currentStatus = studentStatuses[stu.id] ?: AttendanceStatus.PRESENT,
                                onSelectStatus = { st ->
                                    if (st != AttendanceStatus.HOLIDAY) isHoliday = false
                                    studentStatuses[stu.id] = st
                                }
                            )
                        }

                        item {
                            Button(
                                enabled = !isBusy,
                                onClick = onSaveClick,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("save_attendance_button")
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (existingSessionFound) "Update Attendance" else "Save Attendance")
                            }
                        }
                    }
                }
            }
        } else {
            // History & Monthly Summary
            val filteredRecords = remember(allAttendance, filterMonthPrefix, filterBatchId) {
                allAttendance.filter { rec ->
                    val mOk = filterMonthPrefix.isEmpty() || rec.attendanceDate.startsWith(filterMonthPrefix)
                    val bOk = filterBatchId == null || rec.batchId == filterBatchId
                    mOk && bOk
                }
            }

            val overallStats = remember(filteredRecords) {
                viewModel.repository.calculateAttendanceStats(filteredRecords)
            }

            val studentBreakdown = remember(filteredRecords) {
                filteredRecords.groupBy { it.studentId to it.studentName }
                    .map { (pair, recs) ->
                        Triple(pair.first, pair.second, viewModel.repository.calculateAttendanceStats(recs))
                    }
                    .sortedBy { it.second }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = filterMonthPrefix.isEmpty(),
                        onClick = { filterMonthPrefix = "" },
                        label = { Text("All Time") }
                    )
                    val recentMonths = remember { DateUtils.lastNMonths(6).reversed() }
                    recentMonths.forEach { (m, y) ->
                        val prefix = String.format(Locale.US, "%04d-%02d", y, m)
                        FilterChip(
                            selected = filterMonthPrefix == prefix,
                            onClick = { filterMonthPrefix = prefix },
                            label = { Text(DateUtils.monthShortLabel(m, y)) }
                        )
                    }
                }

                if (batches.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = filterBatchId == null,
                            onClick = { filterBatchId = null },
                            label = { Text("All Batches") }
                        )
                        batches.forEach { b ->
                            FilterChip(
                                selected = filterBatchId == b.id,
                                onClick = { filterBatchId = if (filterBatchId == b.id) null else b.id },
                                label = { Text(b.name) }
                            )
                        }
                    }
                }

                TuitionCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Attendance Rate", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                "${overallStats.percentage.roundToInt()}%",
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusPill("P:${overallStats.presentCount}", semantic.successContainer, semantic.success)
                            StatusPill("A:${overallStats.absentCount}", semantic.dangerContainer, semantic.danger)
                            StatusPill("E:${overallStats.excusedCount}", semantic.warningContainer, semantic.warning)
                        }
                    }
                }

                if (studentBreakdown.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Default.HowToReg,
                        title = "No Attendance Records",
                        subtitle = "Mark attendance for any batch and date to see student percentages and history here."
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (adaptive.widthDp >= 700.dp) {
                            val pairs = studentBreakdown.chunked(2)
                            items(
                                items = pairs,
                                key = { it.first().first },
                                contentType = { "attendance_summary_pair" }
                            ) { pair ->
                                AdaptivePairRow(items = pair, spacing = 10.dp) { (stuId, stuName, stats) ->
                                    AttendanceSummaryCard(
                                        stuName = stuName,
                                        presentCount = stats.presentCount,
                                        absentCount = stats.absentCount,
                                        excusedCount = stats.excusedCount,
                                        holidayCount = stats.holidayCount,
                                        percentage = stats.percentage,
                                        onClick = { viewModel.navigateTo(SubRoute.StudentDetail(stuId)) }
                                    )
                                }
                            }
                        } else {
                            items(
                                items = studentBreakdown,
                                key = { it.first },
                                contentType = { "attendance_summary" }
                            ) { (stuId, stuName, stats) ->
                                AttendanceSummaryCard(
                                    stuName = stuName,
                                    presentCount = stats.presentCount,
                                    absentCount = stats.absentCount,
                                    excusedCount = stats.excusedCount,
                                    holidayCount = stats.holidayCount,
                                    percentage = stats.percentage,
                                    onClick = { viewModel.navigateTo(SubRoute.StudentDetail(stuId)) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AttendanceStudentRowCard(
    student: StudentEntity,
    currentStatus: AttendanceStatus,
    onSelectStatus: (AttendanceStatus) -> Unit
) {
    val semantic = LocalSemanticColors.current
    TuitionCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    StudentAvatar(student.name)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(student.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        if (student.classGrade.isNotBlank()) {
                            Text(
                                student.classGrade,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                AttendanceStatusBadge(currentStatus)
            }
            Spacer(modifier = Modifier.height(10.dp))

            // Accessible 48dp touch-target segmented selector with pointer hover feedback
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    AttendanceStatus.PRESENT,
                    AttendanceStatus.ABSENT,
                    AttendanceStatus.EXCUSED,
                    AttendanceStatus.HOLIDAY
                ).forEach { st ->
                    val selected = currentStatus == st
                    val activeBg = when (st) {
                        AttendanceStatus.PRESENT -> semantic.successContainer
                        AttendanceStatus.ABSENT -> semantic.dangerContainer
                        AttendanceStatus.EXCUSED -> semantic.warningContainer
                        AttendanceStatus.HOLIDAY -> MaterialTheme.colorScheme.primaryContainer
                    }
                    val activeFg = when (st) {
                        AttendanceStatus.PRESENT -> semantic.success
                        AttendanceStatus.ABSENT -> semantic.danger
                        AttendanceStatus.EXCUSED -> semantic.warning
                        AttendanceStatus.HOLIDAY -> MaterialTheme.colorScheme.primary
                    }
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .pointerHoverIcon(PointerIcon.Hand)
                            .clickable { onSelectStatus(st) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) activeBg else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) activeFg else semantic.cardBorder
                        )
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = st.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (selected) activeFg else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AttendanceSummaryCard(
    stuName: String,
    presentCount: Int,
    absentCount: Int,
    excusedCount: Int,
    holidayCount: Int,
    percentage: Float,
    onClick: () -> Unit
) {
    val semantic = LocalSemanticColors.current
    TuitionCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stuName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    "Present $presentCount • Absent $absentCount • Excused $excusedCount • Holiday $holidayCount",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatusPill(
                text = "${percentage.roundToInt()}%",
                backgroundColor = if (percentage >= 75f) semantic.successContainer else semantic.warningContainer,
                contentColor = if (percentage >= 75f) semantic.success else semantic.warning
            )
        }
    }
}
