package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Wallet
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.entity.ExpenseCategory
import com.example.data.entity.ExpenseEntity
import com.example.ui.TuitionViewModel
import com.example.ui.components.AdaptivePairRow
import com.example.ui.components.AdaptiveScreenContainer
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LocalAdaptiveLayoutInfo
import com.example.ui.components.StatusPill
import com.example.ui.components.SubScreenTopBar
import com.example.ui.components.TuitionCard
import com.example.ui.theme.LocalSemanticColors
import com.example.utils.DateUtils
import com.example.utils.MoneyUtils
import java.util.Locale

@Composable
fun ExpensesScreen(
    viewModel: TuitionViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val expenses by viewModel.allExpenses.collectAsStateWithLifecycle()
    val payments by viewModel.allPayments.collectAsStateWithLifecycle()
    val invoices by viewModel.allInvoices.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val adaptive = LocalAdaptiveLayoutInfo.current

    val currency = settings.currencySymbol
    val dateFormat = settings.dateFormat
    val semantic = LocalSemanticColors.current

    var selectedMonthPrefix by rememberSaveable { mutableStateOf(DateUtils.todayIso().substring(0, 7)) }
    var selectedCategory by rememberSaveable { mutableStateOf<String?>(null) }
    var showFormDialog by remember { mutableStateOf(false) }
    var editingExpense by remember { mutableStateOf<ExpenseEntity?>(null) }
    var deletingExpense by remember { mutableStateOf<ExpenseEntity?>(null) }

    val filteredExpenses = remember(expenses, selectedMonthPrefix, selectedCategory) {
        expenses.filter { exp ->
            val mOk = selectedMonthPrefix.isEmpty() || exp.expenseDate.startsWith(selectedMonthPrefix)
            val cOk = selectedCategory == null || exp.category == selectedCategory
            mOk && cOk
        }
    }

    // Actual Cash Collected (non-reversed payments) strictly distinguished from invoiced amounts
    val totalCashIncomePaise = remember(payments, selectedMonthPrefix) {
        payments.filter {
            !it.isReversed && (selectedMonthPrefix.isEmpty() || it.paymentDate.startsWith(selectedMonthPrefix))
        }.sumOf { it.amountPaise }
    }
    val totalInvoicedPaise = remember(invoices, selectedMonthPrefix) {
        invoices.filter { inv ->
            if (selectedMonthPrefix.isEmpty()) true
            else String.format(Locale.US, "%04d-%02d", inv.feeYear, inv.feeMonth) == selectedMonthPrefix
        }.sumOf { it.finalPayablePaise }
    }
    val totalExpensePaise = remember(filteredExpenses) { filteredExpenses.sumOf { it.amountPaise } }
    val netIncomePaise = totalCashIncomePaise - totalExpensePaise

    if (showFormDialog || editingExpense != null) {
        ExpenseFormDialog(
            existing = editingExpense,
            currency = currency,
            isBusy = isBusy,
            onDismiss = {
                showFormDialog = false
                editingExpense = null
            },
            onSave = { name, amountPaise, date, cat, desc ->
                viewModel.saveExpense(editingExpense, name, amountPaise, date, cat, desc) {
                    showFormDialog = false
                    editingExpense = null
                }
            }
        )
    }

    deletingExpense?.let { exp ->
        ConfirmActionDialog(
            title = "Delete Expense?",
            message = "Delete '${exp.name}' (${MoneyUtils.formatPaise(exp.amountPaise, currency)})?",
            confirmLabel = "Delete",
            isDestructive = true,
            onConfirm = {
                viewModel.deleteExpense(exp.id)
                deletingExpense = null
            },
            onDismiss = { deletingExpense = null }
        )
    }

    Scaffold(
        topBar = {
            SubScreenTopBar(
                title = "Expenses & Net Income",
                subtitle = "Cash collected vs tuition expenses",
                onBack = onBack
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showFormDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("fab_add_expense")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add expense")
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
            // Financial P&L Card
            item {
                TuitionCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("Cash Collected", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    MoneyUtils.formatPaise(totalCashIncomePaise, currency),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = semantic.success
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Total Expenses", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    MoneyUtils.formatPaise(totalExpensePaise, currency),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = semantic.danger
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Net Income", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    MoneyUtils.formatPaise(netIncomePaise, currency),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (netIncomePaise >= 0L) MaterialTheme.colorScheme.primary else semantic.danger
                                )
                            }
                        }
                        HorizontalDivider()
                        Text(
                            text = "Invoiced amount for period: ${MoneyUtils.formatPaise(totalInvoicedPaise, currency)} (Net Income uses actual cash collected, not unpaid invoices).",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Month filter strip
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedMonthPrefix.isEmpty(),
                        onClick = { selectedMonthPrefix = "" },
                        label = { Text("All Time") }
                    )
                    val recentMonths = remember { DateUtils.lastNMonths(6).reversed() }
                    recentMonths.forEach { (m, y) ->
                        val prefix = String.format(Locale.US, "%04d-%02d", y, m)
                        FilterChip(
                            selected = selectedMonthPrefix == prefix,
                            onClick = { selectedMonthPrefix = prefix },
                            label = { Text(DateUtils.monthShortLabel(m, y)) }
                        )
                    }
                }
            }

            // Category filter strip
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        label = { Text("All Categories") }
                    )
                    ExpenseCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat.code,
                            onClick = {
                                selectedCategory = if (selectedCategory == cat.code) null else cat.code
                            },
                            label = { Text(cat.label) }
                        )
                    }
                }
            }

            if (filteredExpenses.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.Wallet,
                        title = "No Expenses Recorded",
                        subtitle = "Track rent, electricity, internet, stationery, and teaching materials to see your true net income.",
                        actionLabel = "Add Expense",
                        onAction = { showFormDialog = true }
                    )
                }
            } else if (adaptive.widthDp >= 700.dp) {
                val pairs = filteredExpenses.chunked(2)
                items(
                    items = pairs,
                    key = { it.first().id },
                    contentType = { "expense_pair" }
                ) { pair ->
                    AdaptivePairRow(items = pair, spacing = 12.dp) { exp ->
                        ExpenseItemCard(
                            exp = exp,
                            currency = currency,
                            dateFormat = dateFormat,
                            onEdit = { editingExpense = exp },
                            onDelete = { deletingExpense = exp }
                        )
                    }
                }
            } else {
                items(
                    items = filteredExpenses,
                    key = { it.id },
                    contentType = { "expense" }
                ) { exp ->
                    ExpenseItemCard(
                        exp = exp,
                        currency = currency,
                        dateFormat = dateFormat,
                        onEdit = { editingExpense = exp },
                        onDelete = { deletingExpense = exp }
                    )
                }
            }
        }
        }
    }
}

@Composable
private fun ExpenseItemCard(
    exp: ExpenseEntity,
    currency: String,
    dateFormat: String,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val semantic = LocalSemanticColors.current
    TuitionCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(exp.name, style = MaterialTheme.typography.titleMedium)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(
                        ExpenseCategory.fromCode(exp.category).label,
                        MaterialTheme.colorScheme.surfaceVariant,
                        MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        DateUtils.formatDisplayDate(exp.expenseDate, dateFormat),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (exp.description.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        exp.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    MoneyUtils.formatPaise(exp.amountPaise, currency),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = semantic.danger
                )
                Row {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit expense")
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete expense", tint = semantic.danger)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExpenseFormDialog(
    existing: ExpenseEntity?,
    currency: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, Long, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var amountInput by remember { mutableStateOf(existing?.let { MoneyUtils.paiseToInputString(it.amountPaise) } ?: "") }
    var date by remember { mutableStateOf(existing?.expenseDate ?: DateUtils.todayIso()) }
    var category by remember { mutableStateOf(existing?.category ?: ExpenseCategory.RENT.code) }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add Expense" else "Edit Expense") },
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
                    label = { Text("Expense Name *") },
                    placeholder = { Text("e.g. Tuition Room Rent") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = amountInput,
                        onValueChange = { amountInput = it; error = null },
                        label = { Text("Amount ($currency) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = date,
                        onValueChange = { date = it; error = null },
                        label = { Text("Date *") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text("Category", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ExpenseCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat.code,
                            onClick = { category = cat.code },
                            label = { Text(cat.label, style = MaterialTheme.typography.labelSmall) }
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
                    val paise = MoneyUtils.parseRupeesToPaise(amountInput)
                    when {
                        name.trim().isEmpty() -> error = "Expense name is required."
                        paise == null || paise <= 0L -> error = "Enter a valid positive amount."
                        !DateUtils.isValidIsoDate(date.trim()) -> error = "Use YYYY-MM-DD date format."
                        else -> onSave(name.trim(), paise, date.trim(), category, description.trim())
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
