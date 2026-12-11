package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.entity.ExpenseCategory
import com.example.data.entity.PaymentMethod
import com.example.services.ReportExportService
import com.example.services.ReportTableData
import com.example.ui.TuitionViewModel
import com.example.ui.components.AdaptiveScreenContainer
import com.example.ui.components.BarChartPoint
import com.example.ui.components.LocalAdaptiveLayoutInfo
import com.example.ui.components.MonthlyBarChart
import com.example.ui.components.StatusPill
import com.example.ui.components.SubScreenTopBar
import com.example.ui.components.TuitionCard
import com.example.ui.theme.LocalSemanticColors
import com.example.utils.DateUtils
import com.example.utils.MoneyUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt

enum class ReportType(val label: String, val filePrefix: String) {
    MONTHLY_COLLECTION("Fee Collection", "Monthly_Fee_Collection"),
    OUTSTANDING_FEES("Outstanding Fees", "Outstanding_Fees"),
    STUDENT_PAYMENTS("Student Payments", "Student_Payment_History"),
    ATTENDANCE("Attendance", "Attendance_Report"),
    BATCH_ATTENDANCE("Batch Attendance", "Batch_Attendance_Report"),
    MONTHLY_EXPENSES("Expenses", "Monthly_Expense_Report"),
    INCOME_VS_EXPENSE("Income & Expense", "Income_Expense_Summary")
}

@Composable
fun ReportsScreen(
    viewModel: TuitionViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val semantic = LocalSemanticColors.current
    val adaptive = LocalAdaptiveLayoutInfo.current

    val students by viewModel.allStudents.collectAsStateWithLifecycle()
    val batches by viewModel.allBatches.collectAsStateWithLifecycle()
    val invoices by viewModel.allInvoices.collectAsStateWithLifecycle()
    val payments by viewModel.allPayments.collectAsStateWithLifecycle()
    val attendance by viewModel.allAttendance.collectAsStateWithLifecycle()
    val expenses by viewModel.allExpenses.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    val currency = settings.currencySymbol
    val dateFormat = settings.dateFormat

    var selectedReportName by rememberSaveable { mutableStateOf(ReportType.MONTHLY_COLLECTION.name) }
    val selectedReport = remember(selectedReportName) {
        ReportType.entries.find { it.name == selectedReportName } ?: ReportType.MONTHLY_COLLECTION
    }
    var startDate by rememberSaveable { mutableStateOf(DateUtils.buildIsoDate(DateUtils.currentYear(), 1, 1)) }
    var endDate by rememberSaveable { mutableStateOf(DateUtils.todayIso()) }
    var filterStudentId by rememberSaveable { mutableStateOf<Long?>(null) }
    var filterBatchId by rememberSaveable { mutableStateOf<Long?>(null) }

    val startValid = DateUtils.isValidIsoDate(startDate.trim())
    val endValid = DateUtils.isValidIsoDate(endDate.trim())
    val dateRangeError: String? = when {
        !startValid -> "Start date must be in YYYY-MM-DD format."
        !endValid -> "End date must be in YYYY-MM-DD format."
        startDate.trim() > endDate.trim() -> "Start date cannot be after end date."
        else -> null
    }
    val effectiveStart = if (dateRangeError == null) startDate.trim() else "0000-01-01"
    val effectiveEnd = if (dateRangeError == null) endDate.trim() else "9999-12-31"

    val validPayments = remember(payments) { payments.filter { !it.isReversed } }
    val paymentsByMonth = remember(validPayments) {
        val map = HashMap<String, Long>()
        for (p in validPayments) {
            if (p.paymentDate.length >= 7) {
                val key = p.paymentDate.substring(0, 7)
                map[key] = (map[key] ?: 0L) + p.amountPaise
            }
        }
        map
    }
    val expensesByMonth = remember(expenses) {
        val map = HashMap<String, Long>()
        for (e in expenses) {
            if (e.expenseDate.length >= 7) {
                val key = e.expenseDate.substring(0, 7)
                map[key] = (map[key] ?: 0L) + e.amountPaise
            }
        }
        map
    }

    // Build dynamic report table directly from real Room database records
    val reportData: ReportTableData = remember(
        selectedReport, effectiveStart, effectiveEnd, filterStudentId, filterBatchId,
        students, batches, invoices, validPayments, paymentsByMonth, expensesByMonth,
        attendance, expenses, currency, dateFormat
    ) {
        when (selectedReport) {
            ReportType.MONTHLY_COLLECTION -> {
                val filtered = validPayments.filter {
                    it.paymentDate in effectiveStart..effectiveEnd &&
                        (filterStudentId == null || it.studentId == filterStudentId)
                }
                val totalCollected = filtered.sumOf { it.amountPaise }
                ReportTableData(
                    title = "Monthly Fee Collection Report",
                    subtitle = "Period: $effectiveStart to $effectiveEnd",
                    summaryPairs = listOf(
                        "Payments Count" to filtered.size.toString(),
                        "Cash Collected" to MoneyUtils.formatPaise(totalCollected, currency, true)
                    ),
                    headers = listOf("Date", "Receipt", "Student", "Method", "Amount"),
                    rows = filtered.map {
                        listOf(
                            DateUtils.formatDisplayDate(it.paymentDate, dateFormat),
                            it.receiptNumber,
                            it.studentName,
                            PaymentMethod.fromCode(it.paymentMethod).label,
                            MoneyUtils.formatPaise(it.amountPaise, currency, true)
                        )
                    }
                )
            }

            ReportType.OUTSTANDING_FEES -> {
                val pending = invoices.filter {
                    it.remainingBalancePaise > 0L &&
                        (filterStudentId == null || it.studentId == filterStudentId)
                }
                val totalPending = pending.sumOf { it.remainingBalancePaise }
                ReportTableData(
                    title = "Outstanding Fees Report",
                    subtitle = "Generated on ${DateUtils.formatDisplayDate(DateUtils.todayIso(), dateFormat)}",
                    summaryPairs = listOf(
                        "Open Invoices" to pending.size.toString(),
                        "Total Outstanding" to MoneyUtils.formatPaise(totalPending, currency, true)
                    ),
                    headers = listOf("Student", "Month", "Payable", "Paid", "Balance"),
                    rows = pending.map {
                        listOf(
                            it.studentName,
                            DateUtils.monthShortLabel(it.feeMonth, it.feeYear),
                            MoneyUtils.formatPaise(it.finalPayablePaise, currency),
                            MoneyUtils.formatPaise(it.allocatedPaidPaise, currency),
                            MoneyUtils.formatPaise(it.remainingBalancePaise, currency)
                        )
                    }
                )
            }

            ReportType.STUDENT_PAYMENTS -> {
                val filtered = payments.filter {
                    it.paymentDate in effectiveStart..effectiveEnd &&
                        (filterStudentId == null || it.studentId == filterStudentId)
                }
                val netPaid = filtered.filter { !it.isReversed }.sumOf { it.amountPaise }
                ReportTableData(
                    title = "Student Payment History",
                    subtitle = "Period: $effectiveStart to $effectiveEnd",
                    summaryPairs = listOf(
                        "Records" to filtered.size.toString(),
                        "Valid Collected" to MoneyUtils.formatPaise(netPaid, currency, true)
                    ),
                    headers = listOf("Date", "Receipt", "Student", "Status", "Amount"),
                    rows = filtered.map {
                        listOf(
                            DateUtils.formatDisplayDate(it.paymentDate, dateFormat),
                            it.receiptNumber,
                            it.studentName,
                            if (it.isReversed) "REVERSED" else PaymentMethod.fromCode(it.paymentMethod).label,
                            MoneyUtils.formatPaise(it.amountPaise, currency, true)
                        )
                    }
                )
            }

            ReportType.ATTENDANCE -> {
                val filtered = attendance.filter {
                    it.attendanceDate in effectiveStart..effectiveEnd &&
                        (filterStudentId == null || it.studentId == filterStudentId) &&
                        (filterBatchId == null || it.batchId == filterBatchId)
                }
                val stats = viewModel.repository.calculateAttendanceStats(filtered)
                // Group by (studentId, studentName) so students sharing the same name are never merged
                val grouped = filtered
                    .groupBy { it.studentId to it.studentName }
                    .entries
                    .sortedBy { it.key.second.lowercase() }
                ReportTableData(
                    title = "Student Attendance Report",
                    subtitle = "Period: $effectiveStart to $effectiveEnd",
                    summaryPairs = listOf(
                        "Overall Rate" to "${stats.percentage.roundToInt()}%",
                        "Present" to stats.presentCount.toString(),
                        "Absent" to stats.absentCount.toString()
                    ),
                    headers = listOf("Student", "Present", "Absent", "Excused", "Rate"),
                    rows = grouped.map { (key, list) ->
                        val s = viewModel.repository.calculateAttendanceStats(list)
                        listOf(
                            key.second,
                            s.presentCount.toString(),
                            s.absentCount.toString(),
                            s.excusedCount.toString(),
                            "${s.percentage.roundToInt()}%"
                        )
                    }
                )
            }

            ReportType.BATCH_ATTENDANCE -> {
                val filtered = attendance.filter {
                    it.attendanceDate in effectiveStart..effectiveEnd &&
                        (filterBatchId == null || it.batchId == filterBatchId)
                }
                // Group by (batchId, batchName) so batches sharing the same name are never merged
                val grouped = filtered
                    .groupBy { it.batchId to it.batchName }
                    .entries
                    .sortedBy { it.key.second.lowercase() }
                val overall = viewModel.repository.calculateAttendanceStats(filtered)
                ReportTableData(
                    title = "Batch Attendance Report",
                    subtitle = "Period: $effectiveStart to $effectiveEnd",
                    summaryPairs = listOf(
                        "Batches" to grouped.size.toString(),
                        "Overall Rate" to "${overall.percentage.roundToInt()}%"
                    ),
                    headers = listOf("Batch", "Present", "Absent", "Holidays", "Rate"),
                    rows = grouped.map { (key, list) ->
                        val s = viewModel.repository.calculateAttendanceStats(list)
                        listOf(
                            key.second,
                            s.presentCount.toString(),
                            s.absentCount.toString(),
                            s.holidayCount.toString(),
                            "${s.percentage.roundToInt()}%"
                        )
                    }
                )
            }

            ReportType.MONTHLY_EXPENSES -> {
                val filtered = expenses.filter { it.expenseDate in effectiveStart..effectiveEnd }
                val totalExp = filtered.sumOf { it.amountPaise }
                ReportTableData(
                    title = "Monthly Expense Report",
                    subtitle = "Period: $effectiveStart to $effectiveEnd",
                    summaryPairs = listOf(
                        "Entries" to filtered.size.toString(),
                        "Total Expenses" to MoneyUtils.formatPaise(totalExp, currency, true)
                    ),
                    headers = listOf("Date", "Expense", "Category", "Amount"),
                    rows = filtered.map {
                        listOf(
                            DateUtils.formatDisplayDate(it.expenseDate, dateFormat),
                            it.name,
                            ExpenseCategory.fromCode(it.category).label,
                            MoneyUtils.formatPaise(it.amountPaise, currency, true)
                        )
                    }
                )
            }

            ReportType.INCOME_VS_EXPENSE -> {
                val months = DateUtils.lastNMonths(6)
                var totalInc = 0L
                var totalExp = 0L
                val rows = months.map { (m, y) ->
                    val prefix = String.format(Locale.US, "%04d-%02d", y, m)
                    val inc = paymentsByMonth[prefix] ?: 0L
                    val exp = expensesByMonth[prefix] ?: 0L
                    val net = inc - exp
                    totalInc += inc
                    totalExp += exp
                    listOf(
                        DateUtils.monthShortLabel(m, y),
                        MoneyUtils.formatPaise(inc, currency),
                        MoneyUtils.formatPaise(exp, currency),
                        MoneyUtils.formatPaise(net, currency)
                    )
                }
                ReportTableData(
                    title = "Income & Expense Summary",
                    subtitle = "Last 6 Months (Cash Basis)",
                    summaryPairs = listOf(
                        "Cash Income" to MoneyUtils.formatPaise(totalInc, currency),
                        "Expenses" to MoneyUtils.formatPaise(totalExp, currency),
                        "Net Income" to MoneyUtils.formatPaise(totalInc - totalExp, currency)
                    ),
                    headers = listOf("Month", "Cash In", "Expenses", "Net"),
                    rows = rows
                )
            }
        }
    }

    val chartPoints = remember(paymentsByMonth, expensesByMonth) {
        DateUtils.lastNMonths(6).map { (m, y) ->
            val prefix = String.format(Locale.US, "%04d-%02d", y, m)
            BarChartPoint(
                label = DateUtils.MONTH_SHORT_NAMES[m - 1],
                valuePaise = paymentsByMonth[prefix] ?: 0L,
                secondaryValuePaise = expensesByMonth[prefix] ?: 0L
            )
        }
    }

    Scaffold(
        topBar = {
            SubScreenTopBar(
                title = "Reports & Analytics",
                subtitle = "Real SQLite analytics • PDF & CSV export",
                onBack = onBack
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        AdaptiveScreenContainer(
            maxWidth = 1120.dp,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("reports_screen"),
                contentPadding = PaddingValues(horizontal = adaptive.horizontalPadding, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Report Type selector chips
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ReportType.entries.forEach { type ->
                            FilterChip(
                                selected = selectedReport == type,
                                onClick = { selectedReportName = type.name },
                                label = { Text(type.label) }
                            )
                        }
                    }
                }

                // Date & entity filters
                item {
                    TuitionCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Report Filters", style = MaterialTheme.typography.titleSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = startDate,
                                    onValueChange = { startDate = it },
                                    label = { Text("Start Date") },
                                    placeholder = { Text("YYYY-MM-DD") },
                                    isError = !startValid || (endValid && startDate.trim() > endDate.trim()),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = endDate,
                                    onValueChange = { endDate = it },
                                    label = { Text("End Date") },
                                    placeholder = { Text("YYYY-MM-DD") },
                                    isError = !endValid || (startValid && startDate.trim() > endDate.trim()),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (dateRangeError != null) {
                                StatusPill(
                                    text = "$dateRangeError Showing all dates until fixed.",
                                    backgroundColor = semantic.warningContainer,
                                    contentColor = semantic.warning
                                )
                            }
                            if (students.isNotEmpty() && selectedReport in listOf(
                                    ReportType.MONTHLY_COLLECTION,
                                    ReportType.OUTSTANDING_FEES,
                                    ReportType.STUDENT_PAYMENTS,
                                    ReportType.ATTENDANCE
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    FilterChip(
                                        selected = filterStudentId == null,
                                        onClick = { filterStudentId = null },
                                        label = { Text("All Students (${students.size})") }
                                    )
                                    students.forEach { stu ->
                                        FilterChip(
                                            selected = filterStudentId == stu.id,
                                            onClick = { filterStudentId = if (filterStudentId == stu.id) null else stu.id },
                                            label = { Text(stu.name) }
                                        )
                                    }
                                }
                            }
                            if (batches.isNotEmpty() && selectedReport in listOf(
                                    ReportType.ATTENDANCE,
                                    ReportType.BATCH_ATTENDANCE
                                )
                            ) {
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
                        }
                    }
                }

                // Visual Chart
                item {
                    TuitionCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("6-Month Financial Trend", style = MaterialTheme.typography.titleMedium)
                            Spacer(modifier = Modifier.height(10.dp))
                            MonthlyBarChart(
                                points = chartPoints,
                                currencySymbol = currency,
                                primaryColor = semantic.success,
                                secondaryColor = semantic.danger,
                                primaryLegend = "Cash Collected",
                                secondaryLegend = "Expenses"
                            )
                        }
                    }
                }

                // Export Actions
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                scope.launch {
                                    val file = withContext(Dispatchers.IO) {
                                        ReportExportService.exportToPdf(context, reportData, selectedReport.filePrefix)
                                    }
                                    viewModel.showMessage("PDF report created: ${file.name}")
                                    ReportExportService.shareFile(context, file, "application/pdf", "Share PDF Report")
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_report_pdf_btn")
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("PDF & Share")
                        }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    val file = withContext(Dispatchers.IO) {
                                        ReportExportService.exportToCsv(context, reportData, selectedReport.filePrefix)
                                    }
                                    viewModel.showMessage("CSV exported: ${file.name}")
                                    ReportExportService.shareFile(context, file, "text/csv", "Share CSV Report")
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_report_csv_btn")
                        ) {
                            Icon(Icons.Default.Description, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("CSV & Share")
                        }
                    }
                }

                // Summary Metrics Card
                item {
                    TuitionCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(reportData.title, style = MaterialTheme.typography.titleMedium)
                            Text(
                                reportData.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            HorizontalDivider()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                reportData.summaryPairs.forEach { (k, v) ->
                                    Column {
                                        Text(k, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(v, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                    }
                                }
                            }
                        }
                    }
                }

                // Data Rows preview: Desktop/Tablet crisp table vs Phone stacked cards
                if (reportData.rows.isEmpty()) {
                    item {
                        TuitionCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                "No records found for the selected report and filters.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else if (adaptive.isExpandedOrLarger) {
                    item(key = "desktop_report_table") {
                        TuitionCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    reportData.headers.forEachIndexed { idx, header ->
                                        Text(
                                            text = header,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(if (idx == 0) 1.3f else 1f)
                                        )
                                    }
                                }
                                reportData.rows.take(150).forEachIndexed { rowIdx, row ->
                                    if (rowIdx > 0) {
                                        HorizontalDivider(color = semantic.cardBorder)
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        reportData.headers.indices.forEach { idx ->
                                            val cell = row.getOrElse(idx) { "" }
                                            Text(
                                                text = cell,
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    fontWeight = if (idx == 0 || idx == row.lastIndex) FontWeight.SemiBold else FontWeight.Normal
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(if (idx == 0) 1.3f else 1f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    items(
                        items = reportData.rows.take(100),
                        contentType = { "report_row" }
                    ) { row ->
                        TuitionCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                reportData.headers.forEachIndexed { idx, header ->
                                    val cell = row.getOrElse(idx) { "" }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            header,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            cell,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontWeight = if (idx == 0 || idx == row.lastIndex) FontWeight.SemiBold else FontWeight.Normal
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
