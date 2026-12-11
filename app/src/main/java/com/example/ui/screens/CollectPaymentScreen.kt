package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.entity.PaymentMethod
import com.example.data.repository.PaymentAllocationInput
import com.example.ui.SubRoute
import com.example.ui.TuitionViewModel
import com.example.ui.components.AdaptiveScreenContainer
import com.example.ui.components.InvoiceStatusBadge
import com.example.ui.components.LocalAdaptiveLayoutInfo
import com.example.ui.components.StatusPill
import com.example.ui.components.SubScreenTopBar
import com.example.ui.components.TuitionCard
import com.example.ui.theme.LocalSemanticColors
import com.example.utils.DateUtils
import com.example.utils.MoneyUtils

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CollectPaymentScreen(
    viewModel: TuitionViewModel,
    preselectedStudentId: Long?,
    preselectedInvoiceId: Long?,
    onBack: () -> Unit,
    onReceiptReady: (Long) -> Unit
) {
    BackHandler { onBack() }

    val students by viewModel.allStudents.collectAsStateWithLifecycle()
    val allInvoices by viewModel.allInvoices.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val adaptive = LocalAdaptiveLayoutInfo.current

    val currency = settings.currencySymbol
    val semantic = LocalSemanticColors.current

    var selectedStudentId by remember(preselectedStudentId) { mutableStateOf(preselectedStudentId) }
    var showStudentPicker by remember { mutableStateOf(false) }
    var studentPickerSearch by remember { mutableStateOf("") }

    val selectedStudent = remember(students, selectedStudentId) {
        students.find { it.id == selectedStudentId }
    }

    // Precompute due totals per student once in O(M) instead of O(N*M) inside picker loop
    val dueByStudent = remember(allInvoices) {
        val map = HashMap<Long, Long>()
        for (inv in allInvoices) {
            if (inv.remainingBalancePaise > 0L) {
                map[inv.studentId] = (map[inv.studentId] ?: 0L) + inv.remainingBalancePaise
            }
        }
        map
    }

    // All pending invoices for the chosen student, ordered oldest first
    val studentPendingInvoices = remember(allInvoices, selectedStudentId) {
        if (selectedStudentId == null) emptyList()
        else allInvoices
            .filter { it.studentId == selectedStudentId && it.remainingBalancePaise > 0L }
            .sortedWith(compareBy({ it.feeYear }, { it.feeMonth }))
    }

    // Map of invoiceId -> rupee input text (only checked/non-empty invoices get allocated)
    val allocationInputs = remember { mutableStateMapOf<Long, String>() }
    val checkedInvoices = remember { mutableStateMapOf<Long, Boolean>() }

    var paymentDate by remember { mutableStateOf(DateUtils.todayIso()) }
    var paymentMethod by remember { mutableStateOf(PaymentMethod.CASH) }
    var note by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Track which student has been initialized so user partial-payment edits are never wiped on DB re-emissions
    var initializedForStudentId by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(selectedStudentId, preselectedInvoiceId, studentPendingInvoices.map { it.id }) {
        if (selectedStudentId == null) {
            allocationInputs.clear()
            checkedInvoices.clear()
            initializedForStudentId = null
            return@LaunchedEffect
        }
        if (initializedForStudentId != selectedStudentId) {
            allocationInputs.clear()
            checkedInvoices.clear()
            if (studentPendingInvoices.isNotEmpty()) {
                initializedForStudentId = selectedStudentId
                if (preselectedInvoiceId != null) {
                    val target = studentPendingInvoices.find { it.id == preselectedInvoiceId }
                    if (target != null) {
                        checkedInvoices[target.id] = true
                        allocationInputs[target.id] = MoneyUtils.paiseToInputString(target.remainingBalancePaise)
                    }
                } else if (studentPendingInvoices.size == 1) {
                    val only = studentPendingInvoices.first()
                    checkedInvoices[only.id] = true
                    allocationInputs[only.id] = MoneyUtils.paiseToInputString(only.remainingBalancePaise)
                }
            }
        }
    }

    val totalAllocatedPaise = studentPendingInvoices.sumOf { inv ->
        if (checkedInvoices[inv.id] == true) {
            MoneyUtils.parseRupeesToPaise(allocationInputs[inv.id] ?: "")?.coerceAtLeast(0L) ?: 0L
        } else {
            0L
        }
    }

    if (showStudentPicker) {
        AlertDialog(
            onDismissRequest = { showStudentPicker = false },
            title = { Text("Select Student") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = studentPickerSearch,
                        onValueChange = { studentPickerSearch = it },
                        placeholder = { Text("Search student...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    val matching = remember(students, studentPickerSearch) {
                        val q = studentPickerSearch.trim()
                        if (q.isEmpty()) students
                        else students.filter { it.name.contains(q, ignoreCase = true) }
                    }
                    LazyColumn(
                        modifier = Modifier.height(260.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(
                            items = matching,
                            key = { it.id },
                            contentType = { "picker_student" }
                        ) { stu ->
                            val stuDue = dueByStudent[stu.id] ?: 0L
                            TuitionCard(
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    selectedStudentId = stu.id
                                    showStudentPicker = false
                                    errorMessage = null
                                }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(stu.name, style = MaterialTheme.typography.titleSmall)
                                        if (stu.classGrade.isNotBlank()) {
                                            Text(
                                                stu.classGrade,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Text(
                                        text = if (stuDue > 0L) "Due ${MoneyUtils.formatPaise(stuDue, currency)}" else "Clear",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (stuDue > 0L) semantic.danger else semantic.success
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showStudentPicker = false }) { Text("Close") }
            }
        )
    }

    Scaffold(
        topBar = {
            SubScreenTopBar(
                title = "Collect Fee Payment",
                subtitle = "Manual ledger entry with explicit invoice allocation",
                onBack = onBack
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        AdaptiveScreenContainer(
            maxWidth = 780.dp,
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
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
            if (errorMessage != null) {
                StatusPill(
                    text = errorMessage!!,
                    backgroundColor = semantic.dangerContainer,
                    contentColor = semantic.danger
                )
            }

            // Student selector card
            TuitionCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("payment_select_student_card"),
                onClick = { showStudentPicker = true }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Student",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = selectedStudent?.name ?: "Tap to choose student",
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (selectedStudent != null) {
                            val totalDue = studentPendingInvoices.sumOf { it.remainingBalancePaise }
                            Text(
                                text = "Total Outstanding: ${MoneyUtils.formatPaise(totalDue, currency)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (totalDue > 0L) semantic.danger else semantic.success
                            )
                        }
                    }
                    Icon(Icons.Default.ArrowDropDown, contentDescription = "Select student")
                }
            }

            // Outstanding Invoices explicit allocation section
            if (selectedStudent != null) {
                TuitionCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Select Invoices to Pay", style = MaterialTheme.typography.titleMedium)
                            if (studentPendingInvoices.isNotEmpty()) {
                                TextButton(
                                    onClick = {
                                        studentPendingInvoices.forEach { inv ->
                                            checkedInvoices[inv.id] = true
                                            allocationInputs[inv.id] = MoneyUtils.paiseToInputString(inv.remainingBalancePaise)
                                        }
                                        errorMessage = null
                                    }
                                ) {
                                    Text("Select All Full")
                                }
                            }
                        }

                        if (studentPendingInvoices.isEmpty()) {
                            Text(
                                "This student has no unpaid invoices. Generate a monthly invoice first if you want to record a payment.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = {
                                    viewModel.generateMonthlyInvoices(
                                        DateUtils.currentMonth(),
                                        DateUtils.currentYear(),
                                        selectedStudent.id
                                    )
                                }
                            ) {
                                Text("Generate ${DateUtils.monthYearLabel(DateUtils.currentMonth(), DateUtils.currentYear())} Invoice")
                            }
                        } else {
                            studentPendingInvoices.forEach { inv ->
                                val isChecked = checkedInvoices[inv.id] == true
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                val next = !isChecked
                                                checkedInvoices[inv.id] = next
                                                if (next && allocationInputs[inv.id].isNullOrBlank()) {
                                                    allocationInputs[inv.id] = MoneyUtils.paiseToInputString(inv.remainingBalancePaise)
                                                }
                                                errorMessage = null
                                            },
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = isChecked,
                                            onCheckedChange = { next ->
                                                checkedInvoices[inv.id] = next
                                                if (next && allocationInputs[inv.id].isNullOrBlank()) {
                                                    allocationInputs[inv.id] = MoneyUtils.paiseToInputString(inv.remainingBalancePaise)
                                                }
                                                errorMessage = null
                                            }
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                DateUtils.monthYearLabel(inv.feeMonth, inv.feeYear),
                                                style = MaterialTheme.typography.titleSmall
                                            )
                                            Text(
                                                "Remaining: ${MoneyUtils.formatPaise(inv.remainingBalancePaise, currency)} of ${MoneyUtils.formatPaise(inv.finalPayablePaise, currency)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        InvoiceStatusBadge(inv.status)
                                    }

                                    if (isChecked) {
                                        OutlinedTextField(
                                            value = allocationInputs[inv.id] ?: "",
                                            onValueChange = {
                                                allocationInputs[inv.id] = it
                                                errorMessage = null
                                            },
                                            label = { Text("Allocate Amount ($currency) — partial or full") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            singleLine = true,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 40.dp, top = 4.dp)
                                                .testTag("alloc_input_${inv.id}")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Payment details card
            TuitionCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Payment Details", style = MaterialTheme.typography.titleMedium)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Total Payment Amount", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = MoneyUtils.formatPaise(totalAllocatedPaise, currency, true),
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = semantic.success
                        )
                    }

                    OutlinedTextField(
                        value = paymentDate,
                        onValueChange = { paymentDate = it; errorMessage = null },
                        label = { Text("Payment Date (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Payment Method (Manually Recorded)", style = MaterialTheme.typography.labelMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PaymentMethod.entries.forEach { m ->
                            FilterChip(
                                selected = paymentMethod == m,
                                onClick = { paymentMethod = m },
                                label = { Text(m.label) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Optional Note (e.g. UPI ref / Cash received by)") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Button(
                enabled = !isBusy,
                onClick = {
                    val stu = selectedStudent
                    if (stu == null) {
                        errorMessage = "Please select a student first."
                        return@Button
                    }
                    if (!DateUtils.isValidIsoDate(paymentDate.trim())) {
                        errorMessage = "Enter a valid payment date (YYYY-MM-DD)."
                        return@Button
                    }
                    val allocations = mutableListOf<PaymentAllocationInput>()
                    for (inv in studentPendingInvoices) {
                        if (checkedInvoices[inv.id] == true) {
                            val amt = MoneyUtils.parseRupeesToPaise(allocationInputs[inv.id] ?: "")
                            if (amt == null || amt <= 0L) {
                                errorMessage = "Enter a valid amount (> 0) for ${DateUtils.monthYearLabel(inv.feeMonth, inv.feeYear)}."
                                return@Button
                            }
                            if (amt > inv.remainingBalancePaise) {
                                errorMessage = "Amount for ${DateUtils.monthYearLabel(inv.feeMonth, inv.feeYear)} exceeds remaining balance (${MoneyUtils.formatPaise(inv.remainingBalancePaise, currency)})."
                                return@Button
                            }
                            allocations.add(PaymentAllocationInput(inv.id, amt))
                        }
                    }
                    if (allocations.isEmpty()) {
                        errorMessage = "Check at least one invoice to allocate this payment."
                        return@Button
                    }
                    val total = allocations.sumOf { it.amountPaise }
                    viewModel.recordPayment(
                        studentId = stu.id,
                        amountPaise = total,
                        paymentDate = paymentDate.trim(),
                        method = paymentMethod,
                        allocations = allocations,
                        note = note,
                        onSuccess = { paymentId ->
                            onReceiptReady(paymentId)
                        }
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("confirm_payment_button")
            ) {
                Text("Record Payment & Generate Receipt")
            }

            Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}
