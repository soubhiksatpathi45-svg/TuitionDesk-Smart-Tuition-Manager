package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.entity.StudentEntity
import com.example.ui.SubRoute
import com.example.ui.TuitionViewModel
import com.example.ui.components.AdaptivePairRow
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LocalAdaptiveLayoutInfo
import com.example.ui.components.StatusPill
import com.example.ui.components.StudentAvatar
import com.example.ui.components.TuitionCard
import com.example.ui.theme.LocalSemanticColors
import com.example.utils.MoneyUtils

@Composable
fun StudentsScreen(
    viewModel: TuitionViewModel,
    contentPadding: PaddingValues = PaddingValues(0.dp)
) {
    val students by viewModel.allStudents.collectAsStateWithLifecycle()
    val batches by viewModel.allBatches.collectAsStateWithLifecycle()
    val assignments by viewModel.allActiveAssignments.collectAsStateWithLifecycle()
    val invoices by viewModel.allInvoices.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    val searchQuery by viewModel.studentSearchQuery.collectAsStateWithLifecycle()
    val statusFilter by viewModel.studentStatusFilter.collectAsStateWithLifecycle()
    val batchFilterId by viewModel.studentBatchFilterId.collectAsStateWithLifecycle()
    val classFilter by viewModel.studentClassFilter.collectAsStateWithLifecycle()
    val selectedSplitId by viewModel.selectedSplitStudentId.collectAsStateWithLifecycle()

    val adaptive = LocalAdaptiveLayoutInfo.current
    val semantic = LocalSemanticColors.current
    val currency = settings.currencySymbol
    val useSplitPane = adaptive.supportsSplitPane

    val outstandingByStudent = remember(invoices) {
        invoices.groupBy { it.studentId }
            .mapValues { (_, list) -> list.sumOf { it.remainingBalancePaise } }
    }

    val batchIdsByStudent = remember(assignments) {
        assignments.groupBy { it.studentId }.mapValues { (_, list) -> list.map { it.batchId }.toSet() }
    }

    val availableClasses = remember(students) {
        students.map { it.classGrade.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
    }
    val activeStudentCount = remember(students) { students.count { it.isActive } }
    val activeBatches = remember(batches) { batches.filter { it.isActive } }

    val filteredStudents = remember(
        students, searchQuery, statusFilter, batchFilterId, classFilter, batchIdsByStudent
    ) {
        val q = searchQuery.trim().lowercase()
        students.filter { stu ->
            val matchesStatus = when (statusFilter) {
                "ACTIVE" -> stu.isActive
                "ARCHIVED" -> !stu.isActive
                else -> true
            }
            val matchesSearch = q.isEmpty() ||
                stu.name.lowercase().contains(q) ||
                stu.phone.lowercase().contains(q) ||
                stu.guardianName.lowercase().contains(q) ||
                stu.classGrade.lowercase().contains(q) ||
                stu.subjects.lowercase().contains(q)
            val matchesBatch = batchFilterId == null ||
                (batchIdsByStudent[stu.id]?.contains(batchFilterId) == true)
            val matchesClass = classFilter.isEmpty() || stu.classGrade.equals(classFilter, ignoreCase = true)

            matchesStatus && matchesSearch && matchesBatch && matchesClass
        }
    }

    // Keep split-pane selection valid on Tablets & Android Laptops
    val effectiveSelectedId = remember(filteredStudents, selectedSplitId) {
        when {
            selectedSplitId != null && filteredStudents.any { it.id == selectedSplitId } -> selectedSplitId
            else -> filteredStudents.firstOrNull()?.id
        }
    }
    LaunchedEffect(useSplitPane, effectiveSelectedId) {
        if (useSplitPane && effectiveSelectedId != selectedSplitId) {
            viewModel.selectedSplitStudentId.value = effectiveSelectedId
        }
    }

    val listPane: @Composable (Modifier) -> Unit = { paneModifier ->
        Box(modifier = paneModifier) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        top = contentPadding.calculateTopPadding() + 12.dp,
                        bottom = contentPadding.calculateBottomPadding(),
                        start = adaptive.horizontalPadding,
                        end = if (useSplitPane) 16.dp else adaptive.horizontalPadding
                    )
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Students", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            "${filteredStudents.size} shown • $activeStudentCount active",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { viewModel.studentSearchQuery.value = it },
                    placeholder = { Text("Search name, phone, class, subject...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { viewModel.studentSearchQuery.value = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("student_search_input")
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Active / Archived / All chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("ACTIVE" to "Active", "ARCHIVED" to "Archived", "ALL" to "All").forEach { (key, label) ->
                        FilterChip(
                            selected = statusFilter == key,
                            onClick = { viewModel.studentStatusFilter.value = key },
                            label = { Text(label) }
                        )
                    }
                    if (activeBatches.isNotEmpty()) {
                        FilterChip(
                            selected = batchFilterId == null,
                            onClick = { viewModel.studentBatchFilterId.value = null },
                            label = { Text("All Batches") }
                        )
                        activeBatches.forEach { batch ->
                            FilterChip(
                                selected = batchFilterId == batch.id,
                                onClick = {
                                    viewModel.studentBatchFilterId.value =
                                        if (batchFilterId == batch.id) null else batch.id
                                },
                                label = { Text(batch.name) }
                            )
                        }
                    }
                }

                // Class filter chips if classes exist
                if (availableClasses.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = classFilter.isEmpty(),
                            onClick = { viewModel.studentClassFilter.value = "" },
                            label = { Text("All Classes") }
                        )
                        availableClasses.forEach { cls ->
                            FilterChip(
                                selected = classFilter == cls,
                                onClick = {
                                    viewModel.studentClassFilter.value = if (classFilter == cls) "" else cls
                                },
                                label = { Text(cls) }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (filteredStudents.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Default.Groups,
                        title = if (students.isEmpty()) "No Students Yet" else "No Matching Students",
                        subtitle = if (students.isEmpty()) {
                            "Tap the + button to add your first tuition student with monthly fees and batches."
                        } else {
                            "Try adjusting your search or filter criteria."
                        },
                        actionLabel = if (students.isEmpty()) "Add Student" else "Clear Filters",
                        onAction = {
                            if (students.isEmpty()) {
                                viewModel.navigateTo(SubRoute.StudentForm(null))
                            } else {
                                viewModel.studentSearchQuery.value = ""
                                viewModel.studentStatusFilter.value = "ALL"
                                viewModel.studentBatchFilterId.value = null
                                viewModel.studentClassFilter.value = ""
                            }
                        }
                    )
                } else if (!useSplitPane && adaptive.widthDp >= 640.dp) {
                    // Medium Tablets / Unfolded Foldables: 2-column student card grid
                    val pairs = remember(filteredStudents) { filteredStudents.chunked(2) }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 84.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(
                            items = pairs,
                            key = { pair -> pair.first().id },
                            contentType = { "student_pair" }
                        ) { pair ->
                            AdaptivePairRow(items = pair, spacing = 10.dp) { stu ->
                                StudentListCard(
                                    student = stu,
                                    duePaise = outstandingByStudent[stu.id] ?: 0L,
                                    currency = currency,
                                    isSelectedInSplit = false,
                                    onClick = { viewModel.navigateTo(SubRoute.StudentDetail(stu.id)) }
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 84.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(
                            items = filteredStudents,
                            key = { it.id },
                            contentType = { "student" }
                        ) { stu ->
                            StudentListCard(
                                student = stu,
                                duePaise = outstandingByStudent[stu.id] ?: 0L,
                                currency = currency,
                                isSelectedInSplit = useSplitPane && effectiveSelectedId == stu.id,
                                onClick = {
                                    if (useSplitPane) {
                                        viewModel.selectedSplitStudentId.value = stu.id
                                    } else {
                                        viewModel.navigateTo(SubRoute.StudentDetail(stu.id))
                                    }
                                }
                            )
                        }
                    }
                }
            }

            FloatingActionButton(
                onClick = { viewModel.navigateTo(SubRoute.StudentForm(null)) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(
                        end = 16.dp,
                        bottom = contentPadding.calculateBottomPadding() + 16.dp
                    )
                    .testTag("fab_add_student")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add student")
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("students_screen")
    ) {
        if (useSplitPane) {
            // Canonical List-Detail split pane for Landscape Tablets, Foldables & Android Laptops
            Row(modifier = Modifier.fillMaxSize()) {
                listPane(Modifier.weight(0.44f).fillMaxHeight())
                VerticalDivider(color = semantic.cardBorder, thickness = 1.dp)
                Box(
                    modifier = Modifier
                        .weight(0.56f)
                        .fillMaxHeight()
                        .padding(
                            top = contentPadding.calculateTopPadding(),
                            bottom = contentPadding.calculateBottomPadding()
                        )
                ) {
                    if (effectiveSelectedId != null) {
                        StudentDetailPane(
                            viewModel = viewModel,
                            studentId = effectiveSelectedId,
                            isEmbeddedSplitPane = true
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            EmptyStateCard(
                                icon = Icons.Default.Groups,
                                title = "Select a Student",
                                subtitle = "Pick a student on the left to inspect their profile, fee ledger, receipts, and attendance side-by-side."
                            )
                        }
                    }
                }
            }
        } else {
            listPane(Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun StudentListCard(
    student: StudentEntity,
    duePaise: Long,
    currency: String,
    isSelectedInSplit: Boolean,
    onClick: () -> Unit
) {
    val semantic = LocalSemanticColors.current
    TuitionCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("student_card_${student.id}"),
        containerColor = if (isSelectedInSplit) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StudentAvatar(name = student.name, isActive = student.isActive)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = student.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!student.isActive) {
                        StatusPill(
                            "Archived",
                            MaterialTheme.colorScheme.surfaceVariant,
                            MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = buildString {
                        if (student.classGrade.isNotBlank()) append(student.classGrade)
                        if (student.subjects.isNotBlank()) {
                            if (isNotEmpty()) append(" • ")
                            append(student.subjects)
                        }
                        if (student.phone.isNotBlank()) {
                            if (isNotEmpty()) append(" • ")
                            append(student.phone)
                        }
                        if (isEmpty()) append("Monthly fee student")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${MoneyUtils.formatPaise(student.monthlyFeePaise, currency)}/mo",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary
                )
                if (duePaise > 0L) {
                    Spacer(modifier = Modifier.height(4.dp))
                    StatusPill(
                        text = "Due ${MoneyUtils.formatPaise(duePaise, currency)}",
                        backgroundColor = semantic.dangerContainer,
                        contentColor = semantic.danger
                    )
                } else {
                    Spacer(modifier = Modifier.height(4.dp))
                    StatusPill(
                        text = "Clear",
                        backgroundColor = semantic.successContainer,
                        contentColor = semantic.success
                    )
                }
            }
        }
    }
}
