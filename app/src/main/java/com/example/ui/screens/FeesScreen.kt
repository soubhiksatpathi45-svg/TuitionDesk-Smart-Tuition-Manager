package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.entity.InvoiceStatus
import com.example.data.entity.InvoiceWithDetails
import com.example.data.entity.PaymentMethod
import com.example.data.entity.PaymentWithDetails
import com.example.services.ParentDueSummary
import com.example.services.ParentReminderService
import com.example.ui.SubRoute
import com.example.ui.TuitionViewModel
import com.example.ui.components.AdaptivePairRow
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InvoiceStatusBadge
import com.example.ui.components.LocalAdaptiveLayoutInfo
import com.example.ui.components.StatusPill
import com.example.ui.components.TuitionCard
import com.example.ui.theme.LocalSemanticColors
import com.example.utils.DateUtils
import com.example.utils.MoneyUtils

@Composable
fun FeesScreen(
    viewModel: TuitionViewModel,
    contentPadding: PaddingValues = PaddingValues(0.dp)
) {
    val students by viewModel.allStudents.collectAsStateWithLifecycle()
    val invoices by viewModel.allInvoices.collectAsStateWithLifecycle()
    val payments by viewModel.allPayments.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    val searchQuery by viewModel.feeSearchQuery.collectAsStateWithLifecycle()
    val statusFilter by viewModel.feeStatusFilter.collectAsStateWithLifecycle()
    val selectedMonth by viewModel.feeSelectedMonth.collectAsStateWithLifecycle()
    val selectedYear by viewModel.feeSelectedYear.collectAsStateWithLifecycle()

    var activeSubTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Invoices, 1 = Payments
    var showGenerateDialog by remember { mutableStateOf(false) }
    var adjustingInvoice by remember { mutableStateOf<InvoiceWithDetails?>(null) }
    var reminderTarget by remember { mutableStateOf<ParentDueSummary?>(null) }
    val studentsById = remember(students) { students.associateBy { it.id } }

    val adaptive = LocalAdaptiveLayoutInfo.current
    val useTwoColumns = adaptive.widthDp >= 700.dp
    val semantic = LocalSemanticColors.current
    val currency = settings.currencySymbol
    val dateFormat = settings.dateFormat

    val filteredInvoices = remember(invoices, searchQuery, statusFilter, selectedMonth, selectedYear) {
        val q = searchQuery.trim().lowercase()
        invoices.filter { inv ->
            val matchSearch = q.isEmpty() || inv.studentName.lowercase().contains(q) ||
                DateUtils.monthYearLabel(inv.feeMonth, inv.feeYear).lowercase().contains(q)
            val matchStatus = when (statusFilter) {
                "PAID" -> inv.status == InvoiceStatus.PAID
                "PARTIAL" -> inv.status == InvoiceStatus.PARTIAL
                "UNPAID" -> inv.status == InvoiceStatus.UNPAID
                "PENDING" -> inv.remainingBalancePaise > 0L
                else -> true
            }
            val matchMonth = selectedMonth == null || inv.feeMonth == selectedMonth
            val matchYear = selectedYear == null || inv.feeYear == selectedYear
            matchSearch && matchStatus && matchMonth && matchYear
        }
    }

    val filteredPayments = remember(payments, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) payments
        else payments.filter {
            it.studentName.lowercase().contains(q) ||
                it.receiptNumber.lowercase().contains(q) ||
                it.paymentMethod.lowercase().contains(q)
        }
    }

    val totalInvoicedPaise = remember(filteredInvoices) { filteredInvoices.sumOf { it.finalPayablePaise } }
    val totalAllocatedPaidPaise = remember(filteredInvoices) { filteredInvoices.sumOf { it.allocatedPaidPaise } }
    val totalPendingPaise = remember(filteredInvoices) { filteredInvoices.sumOf { it.remainingBalancePaise } }

    if (showGenerateDialog) {
        GenerateInvoicesDialog(
            onDismiss = { showGenerateDialog = false },
            onGenerate = { month, year ->
                showGenerateDialog = false
                viewModel.generateMonthlyInvoices(month, year)
            }
        )
    }

    adjustingInvoice?.let { inv ->
        AdjustInvoiceDialog(
            invoice = inv,
            currency = currency,
            onDismiss = { adjustingInvoice = null },
            onSave = { discountPaise, adjustmentPaise, notes ->
                viewModel.adjustInvoice(inv.id, discountPaise, adjustmentPaise, notes) {
                    adjustingInvoice = null
                }
            }
        )
    }

    reminderTarget?.let { target ->
        ReminderComposerDialog(
            summary = target,
            settings = settings,
            onDismiss = { reminderTarget = null },
            onSaveCustomTemplate = { newTpl ->
                viewModel.saveSettings(
                    settings.copy(customReminderTemplate = newTpl),
                    "Custom reminder template saved"
                )
            },
            onReminderSent = { channel, msg ->
                viewModel.logFeeReminderSent(target.studentId, target.studentName, channel)
                viewModel.showMessage(msg)
            },
            onShowMessage = { viewModel.showMessage(it) }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("fees_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    top = contentPadding.calculateTopPadding() + 12.dp,
                    bottom = contentPadding.calculateBottomPadding(),
                    start = adaptive.horizontalPadding,
                    end = adaptive.horizontalPadding
                )
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Fees & Ledger", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Monthly tuition invoices & payments",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { viewModel.navigateTo(SubRoute.FeeReminders) },
                        modifier = Modifier.testTag("open_fee_reminders_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send student fee reminders",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    FilledTonalButton(
                        onClick = { showGenerateDialog = true },
                        modifier = Modifier.testTag("generate_invoices_btn")
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Generate")
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Ledger summary strip
            TuitionCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(horizontalAlignment = Alignment.Start) {
                        Text("Invoiced", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            MoneyUtils.formatPaise(totalInvoicedPaise, currency),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Collected", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            MoneyUtils.formatPaise(totalAllocatedPaidPaise, currency),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = semantic.success
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Pending", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            MoneyUtils.formatPaise(totalPendingPaise, currency),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (totalPendingPaise > 0L) semantic.danger else semantic.success
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            TabRow(selectedTabIndex = activeSubTab) {
                Tab(
                    selected = activeSubTab == 0,
                    onClick = { activeSubTab = 0 },
                    text = { Text("Invoices (${filteredInvoices.size})") }
                )
                Tab(
                    selected = activeSubTab == 1,
                    onClick = { activeSubTab = 1 },
                    text = { Text("Payments (${filteredPayments.size})") }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { viewModel.feeSearchQuery.value = it },
                placeholder = { Text("Search student, month, or receipt no...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.feeSearchQuery.value = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            if (activeSubTab == 0) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "ALL" to "All",
                        "PENDING" to "Pending",
                        "UNPAID" to "Unpaid",
                        "PARTIAL" to "Partial",
                        "PAID" to "Paid"
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = statusFilter == key,
                            onClick = { viewModel.feeStatusFilter.value = key },
                            label = { Text(label) }
                        )
                    }
                }

                // Month quick filter strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedMonth == null,
                        onClick = {
                            viewModel.feeSelectedMonth.value = null
                            viewModel.feeSelectedYear.value = null
                        },
                        label = { Text("All Months") }
                    )
                    val recentMonths = remember { DateUtils.lastNMonths(6).reversed() }
                    recentMonths.forEach { (m, y) ->
                        FilterChip(
                            selected = selectedMonth == m && selectedYear == y,
                            onClick = {
                                viewModel.feeSelectedMonth.value = m
                                viewModel.feeSelectedYear.value = y
                            },
                            label = { Text(DateUtils.monthShortLabel(m, y)) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (activeSubTab == 0) {
                if (filteredInvoices.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Default.ReceiptLong,
                        title = "No Fee Invoices Found",
                        subtitle = "Generate monthly invoices for your active students to start tracking payments and dues.",
                        actionLabel = "Generate Invoices",
                        onAction = { showGenerateDialog = true }
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 84.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (useTwoColumns) {
                            val pairs = filteredInvoices.chunked(2)
                            items(
                                items = pairs,
                                key = { it.first().id },
                                contentType = { "invoice_pair" }
                            ) { pair ->
                                AdaptivePairRow(items = pair, spacing = 12.dp) { inv ->
                                    InvoiceLedgerCard(
                                        inv = inv,
                                        currency = currency,
                                        dateFormat = dateFormat,
                                        onAdjust = { adjustingInvoice = inv },
                                        onRemind = {
                                            reminderTarget = ParentReminderService.buildSummaryForInvoice(
                                                student = studentsById[inv.studentId],
                                                invoice = inv
                                            )
                                        },
                                        onCollect = {
                                            viewModel.navigateTo(SubRoute.CollectPayment(inv.studentId, inv.id))
                                        }
                                    )
                                }
                            }
                        } else {
                            items(
                                items = filteredInvoices,
                                key = { it.id },
                                contentType = { "invoice" }
                            ) { inv ->
                                InvoiceLedgerCard(
                                    inv = inv,
                                    currency = currency,
                                    dateFormat = dateFormat,
                                    onAdjust = { adjustingInvoice = inv },
                                    onRemind = {
                                        reminderTarget = ParentReminderService.buildSummaryForInvoice(
                                            student = studentsById[inv.studentId],
                                            invoice = inv
                                        )
                                    },
                                    onCollect = {
                                        viewModel.navigateTo(SubRoute.CollectPayment(inv.studentId, inv.id))
                                    }
                                )
                            }
                        }
                    }
                }
            } else {
                if (filteredPayments.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Default.Payments,
                        title = "No Payments Yet",
                        subtitle = "Record full or partial student fee payments to generate unique printable PDF receipts.",
                        actionLabel = "Record Payment",
                        onAction = { viewModel.navigateTo(SubRoute.CollectPayment()) }
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 84.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (useTwoColumns) {
                            val pairs = filteredPayments.chunked(2)
                            items(
                                items = pairs,
                                key = { it.first().id },
                                contentType = { "payment_pair" }
                            ) { pair ->
                                AdaptivePairRow(items = pair, spacing = 12.dp) { pay ->
                                    PaymentLedgerCard(
                                        pay = pay,
                                        currency = currency,
                                        dateFormat = dateFormat,
                                        onClick = { viewModel.navigateTo(SubRoute.ReceiptPreview(pay.id)) }
                                    )
                                }
                            }
                        } else {
                            items(
                                items = filteredPayments,
                                key = { it.id },
                                contentType = { "payment" }
                            ) { pay ->
                                PaymentLedgerCard(
                                    pay = pay,
                                    currency = currency,
                                    dateFormat = dateFormat,
                                    onClick = { viewModel.navigateTo(SubRoute.ReceiptPreview(pay.id)) }
                                )
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { viewModel.navigateTo(SubRoute.CollectPayment()) },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(
                    end = 16.dp,
                    bottom = contentPadding.calculateBottomPadding() + 16.dp
                )
                .testTag("fab_collect_payment")
        ) {
            Icon(Icons.Default.Payments, contentDescription = "Record payment")
        }
    }
}

@Composable
private fun InvoiceLedgerCard(
    inv: InvoiceWithDetails,
    currency: String,
    dateFormat: String,
    onAdjust: () -> Unit,
    onRemind: () -> Unit,
    onCollect: () -> Unit
) {
    val semantic = LocalSemanticColors.current
    TuitionCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(inv.studentName, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${DateUtils.monthYearLabel(inv.feeMonth, inv.feeYear)} • Due ${DateUtils.formatDisplayDate(inv.dueDate, dateFormat)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                InvoiceStatusBadge(inv.status)
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Payable", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(MoneyUtils.formatPaise(inv.finalPayablePaise, currency), style = MaterialTheme.typography.titleSmall)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Paid", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        MoneyUtils.formatPaise(inv.allocatedPaidPaise, currency),
                        style = MaterialTheme.typography.titleSmall,
                        color = semantic.success
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Balance", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        MoneyUtils.formatPaise(inv.remainingBalancePaise, currency),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (inv.remainingBalancePaise > 0L) semantic.danger else semantic.success
                    )
                }
            }

            if (inv.discountPaise > 0L || inv.adjustmentPaise != 0L) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Original: ${MoneyUtils.formatPaise(inv.originalAmountPaise, currency)}" +
                        (if (inv.discountPaise > 0L) "  •  Discount: -${MoneyUtils.formatPaise(inv.discountPaise, currency)}" else "") +
                        (if (inv.adjustmentPaise != 0L) "  •  Adj: ${MoneyUtils.formatPaise(inv.adjustmentPaise, currency)}" else ""),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onAdjust,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Discount / Adj", style = MaterialTheme.typography.labelMedium)
                }
                if (inv.remainingBalancePaise > 0L) {
                    OutlinedButton(
                        onClick = onRemind,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("remind_invoice_btn_${inv.id}")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Remind student")
                    }
                    Button(
                        onClick = onCollect,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Text("Collect Fee", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun PaymentLedgerCard(
    pay: PaymentWithDetails,
    currency: String,
    dateFormat: String,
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(pay.studentName, style = MaterialTheme.typography.titleMedium)
                    if (pay.isReversed) {
                        StatusPill("REVERSED", semantic.dangerContainer, semantic.danger)
                    }
                }
                Text(
                    "${pay.receiptNumber} • ${PaymentMethod.fromCode(pay.paymentMethod).label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    DateUtils.formatDisplayDate(pay.paymentDate, dateFormat),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    MoneyUtils.formatPaise(pay.amountPaise, currency),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (pay.isReversed) semantic.danger else semantic.success
                )
                Text(
                    "View Receipt →",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun GenerateInvoicesDialog(
    onDismiss: () -> Unit,
    onGenerate: (Int, Int) -> Unit
) {
    var month by remember { mutableIntStateOf(DateUtils.currentMonth()) }
    var yearText by remember { mutableStateOf(DateUtils.currentYear().toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Generate Monthly Invoices") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Creates one invoice per active student using their current monthly fee. Existing invoices for this month are automatically skipped to prevent duplicates.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DateUtils.MONTH_SHORT_NAMES.forEachIndexed { idx, name ->
                        val mNum = idx + 1
                        FilterChip(
                            selected = month == mNum,
                            onClick = { month = mNum },
                            label = { Text(name) }
                        )
                    }
                }
                OutlinedTextField(
                    value = yearText,
                    onValueChange = { yearText = it.filter { ch -> ch.isDigit() }.take(4) },
                    label = { Text("Year") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val y = yearText.toIntOrNull() ?: DateUtils.currentYear()
                    onGenerate(month, y)
                }
            ) {
                Text("Generate")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun AdjustInvoiceDialog(
    invoice: InvoiceWithDetails,
    currency: String,
    onDismiss: () -> Unit,
    onSave: (Long, Long, String) -> Unit
) {
    var discountInput by remember { mutableStateOf(MoneyUtils.paiseToInputString(invoice.discountPaise)) }
    var adjustmentInput by remember {
        mutableStateOf(
            if (invoice.adjustmentPaise == 0L) ""
            else MoneyUtils.paiseToInputString(invoice.adjustmentPaise)
        )
    }
    var notes by remember { mutableStateOf(invoice.notes) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Discount & Adjustment") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "${invoice.studentName} • ${DateUtils.monthYearLabel(invoice.feeMonth, invoice.feeYear)}",
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    "Original: ${MoneyUtils.formatPaise(invoice.originalAmountPaise, currency)}  •  Paid: ${MoneyUtils.formatPaise(invoice.allocatedPaidPaise, currency)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (error != null) {
                    Text(error!!, color = LocalSemanticColors.current.danger, style = MaterialTheme.typography.bodySmall)
                }
                OutlinedTextField(
                    value = discountInput,
                    onValueChange = { discountInput = it; error = null },
                    label = { Text("Discount ($currency)") },
                    placeholder = { Text("0") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = adjustmentInput,
                    onValueChange = { adjustmentInput = it; error = null },
                    label = { Text("Fee Adjustment (+ or - $currency)") },
                    placeholder = { Text("e.g. 100 or -50") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Reason / Note") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val disc = if (discountInput.isBlank()) 0L else MoneyUtils.parseRupeesToPaise(discountInput)
                    val adj = if (adjustmentInput.isBlank()) 0L else MoneyUtils.parseRupeesToPaise(adjustmentInput)
                    when {
                        disc == null || disc < 0L -> error = "Enter a valid non-negative discount."
                        adj == null -> error = "Enter a valid adjustment number."
                        else -> onSave(disc, adj, notes)
                    }
                }
            ) {
                Text("Apply")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
