package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.entity.AttendanceStatus
import com.example.data.entity.BatchWithStudentCount
import com.example.data.entity.InvoiceWithDetails
import com.example.data.entity.PaymentMethod
import com.example.data.entity.PaymentWithDetails
import com.example.data.entity.StudentEntity
import com.example.services.ParentDueSummary
import com.example.services.ParentReminderService
import com.example.ui.MainTab
import com.example.ui.SubRoute
import com.example.ui.TuitionViewModel
import com.example.ui.components.AdaptivePairRow
import com.example.ui.components.AnimatedProgressRing
import com.example.ui.components.BarChartPoint
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InvoiceStatusBadge
import com.example.ui.components.LocalAdaptiveLayoutInfo
import com.example.ui.components.MinimalSparkline
import com.example.ui.components.MonthlyBarChart
import com.example.ui.components.SectionHeader
import com.example.ui.components.StudentAvatar
import com.example.ui.components.TuitionCard
import com.example.ui.components.minimalCardAccent
import com.example.ui.components.pressScale
import com.example.ui.theme.BrandAmberGlow
import com.example.ui.theme.BrandLogoSlate
import com.example.ui.theme.LocalSemanticColors
import com.example.utils.DateUtils
import com.example.utils.MoneyUtils
import kotlin.math.roundToLong

@Composable
fun DashboardScreen(
    viewModel: TuitionViewModel,
    contentPadding: PaddingValues = PaddingValues(0.dp)
) {
    val students by viewModel.allStudents.collectAsStateWithLifecycle()
    val batches by viewModel.allBatches.collectAsStateWithLifecycle()
    val invoices by viewModel.allInvoices.collectAsStateWithLifecycle()
    val payments by viewModel.allPayments.collectAsStateWithLifecycle()
    val attendance by viewModel.allAttendance.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    val adaptive = LocalAdaptiveLayoutInfo.current
    val semantic = LocalSemanticColors.current
    val currency = settings.currencySymbol
    val dateFormat = settings.dateFormat
    val today = remember { DateUtils.todayIso() }
    val todayDayCode = remember { DateUtils.currentDayOfWeekCode() }
    val currentMonthPrefix = remember { today.substring(0, 7) }

    val activeStudents = remember(students) { students.filter { it.isActive } }
    val recentStudents = remember(activeStudents) {
        activeStudents.sortedByDescending { it.createdAt }.take(4)
    }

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
    val collectedThisMonthPaise = paymentsByMonth[currentMonthPrefix] ?: 0L
    val latestPayments = remember(validPayments) { validPayments.take(5) }

    val pendingFeesPaise = remember(invoices) {
        invoices.sumOf { it.remainingBalancePaise }
    }
    val openInvoiceCount = remember(invoices) {
        invoices.count { it.remainingBalancePaise > 0L }
    }
    val pendingInvoices = remember(invoices) {
        invoices.filter { it.remainingBalancePaise > 0L }
            .sortedBy { it.dueDate }
            .take(5)
    }

    val todayAttendanceRecords = remember(attendance, today) {
        attendance.filter { it.attendanceDate == today }
    }
    val todayPresentCount = remember(todayAttendanceRecords) {
        todayAttendanceRecords.count { it.status == AttendanceStatus.PRESENT.code }
    }
    val todayTotalMarked = todayAttendanceRecords.size

    val todayBatches = remember(batches, todayDayCode) {
        batches.filter { batch ->
            batch.isActive && batch.teachingDays.split(",").any { it.trim() == todayDayCode }
        }.sortedBy { it.startTime }
    }

    val monthlyChartPoints = remember(paymentsByMonth) {
        DateUtils.lastNMonths(6).map { (m, y) ->
            val prefix = String.format(java.util.Locale.US, "%04d-%02d", y, m)
            BarChartPoint(
                label = DateUtils.MONTH_SHORT_NAMES[m - 1],
                valuePaise = paymentsByMonth[prefix] ?: 0L
            )
        }
    }

    val animatedActiveStudents by animateIntAsState(
        targetValue = activeStudents.size,
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
        label = "kpi_active_students_anim"
    )
    val animatedCollectedPaise by animateFloatAsState(
        targetValue = collectedThisMonthPaise.toFloat(),
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "kpi_collected_anim"
    )
    val animatedPendingPaise by animateFloatAsState(
        targetValue = pendingFeesPaise.toFloat(),
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "kpi_pending_anim"
    )
    val attendanceRatio = if (todayTotalMarked > 0) {
        todayPresentCount.toFloat() / todayTotalMarked.toFloat()
    } else {
        0f
    }
    val sparklineValues = remember(monthlyChartPoints) {
        monthlyChartPoints.map { it.valuePaise.toFloat() }
    }
    val studentsById = remember(students) { students.associateBy { it.id } }
    var reminderTarget by remember { mutableStateOf<ParentDueSummary?>(null) }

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

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("dashboard_screen"),
        contentPadding = PaddingValues(
            start = adaptive.horizontalPadding,
            end = adaptive.horizontalPadding,
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Minimalist Dark-Mode Brand Hero Header
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (adaptive.isExpandedOrLarger) 138.dp else 152.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(BrandLogoSlate)
                    .border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.08f),
                        shape = RoundedCornerShape(20.dp)
                    )
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_home_minimal_dark_1797022781376),
                    contentDescription = "Minimalist geometric TuitionDesk banner",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color(0xFF141B23).copy(alpha = 0.88f),
                                    Color(0xFF141B23).copy(alpha = 0.56f),
                                    Color.Transparent
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = settings.centreName.ifBlank { "TuitionDesk" },
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (settings.teacherName.isNotBlank()) {
                                    "Welcome back, ${settings.teacherName}"
                                } else {
                                    "Your Tuition, Organized."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.82f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarToday,
                            contentDescription = null,
                            tint = Color(0xFFF59E0B),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${DateUtils.formatDisplayDate(today, dateFormat)}  •  $todayDayCode",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                    }
                }
            }
        }

        // 4 KPI Summary Cards: 4-across on Tablets/Android Laptops (>= 840dp), 2x2 on Phones/Medium
        item {
            val kpiActiveStudents: @Composable (Modifier) -> Unit = { mod ->
                DashboardKpiCard(
                    title = "Active Students",
                    value = animatedActiveStudents.toString(),
                    subtitle = "${students.size - activeStudents.size} archived",
                    icon = Icons.Default.Groups,
                    accentColor = MaterialTheme.colorScheme.primary,
                    modifier = mod.testTag("kpi_active_students"),
                    onClick = { viewModel.selectTab(MainTab.STUDENTS) }
                )
            }
            val kpiCollected: @Composable (Modifier) -> Unit = { mod ->
                DashboardKpiCard(
                    title = "Collected This Month",
                    value = MoneyUtils.formatPaise(animatedCollectedPaise.roundToLong(), currency),
                    subtitle = DateUtils.MONTH_NAMES[DateUtils.currentMonth() - 1],
                    icon = Icons.Default.Payments,
                    accentColor = semantic.success,
                    trailingGraphic = {
                        if (sparklineValues.any { it > 0f }) {
                            MinimalSparkline(
                                values = sparklineValues,
                                lineColor = semantic.success,
                                modifier = Modifier
                                    .width(52.dp)
                                    .height(26.dp)
                            )
                        }
                    },
                    modifier = mod.testTag("kpi_collected_month"),
                    onClick = { viewModel.selectTab(MainTab.FEES) }
                )
            }
            val kpiPending: @Composable (Modifier) -> Unit = { mod ->
                DashboardKpiCard(
                    title = "Pending Fees",
                    value = MoneyUtils.formatPaise(animatedPendingPaise.roundToLong(), currency),
                    subtitle = "$openInvoiceCount open invoices",
                    icon = Icons.Default.AccountBalanceWallet,
                    accentColor = if (pendingFeesPaise > 0L) semantic.warning else semantic.success,
                    modifier = mod.testTag("kpi_pending_fees"),
                    onClick = {
                        viewModel.feeStatusFilter.value = "UNPAID"
                        viewModel.selectTab(MainTab.FEES)
                    }
                )
            }
            val kpiAttendance: @Composable (Modifier) -> Unit = { mod ->
                DashboardKpiCard(
                    title = "Today's Attendance",
                    value = if (todayTotalMarked > 0) "$todayPresentCount/$todayTotalMarked" else "—",
                    subtitle = if (todayTotalMarked > 0) {
                        val pct = ((todayPresentCount * 100f) / todayTotalMarked).toInt()
                        "$pct% present"
                    } else {
                        "Not marked yet"
                    },
                    icon = Icons.Default.HowToReg,
                    accentColor = BrandAmberGlow,
                    trailingGraphic = {
                        AnimatedProgressRing(
                            progress = attendanceRatio,
                            accentColor = if (todayTotalMarked > 0) BrandAmberGlow else MaterialTheme.colorScheme.outline,
                            size = 36.dp,
                            strokeWidth = 3.5.dp,
                            centerLabel = if (todayTotalMarked > 0) "${(attendanceRatio * 100).toInt()}%" else null
                        )
                    },
                    modifier = mod.testTag("kpi_today_attendance"),
                    onClick = { viewModel.selectTab(MainTab.ATTENDANCE) }
                )
            }

            if (adaptive.isExpandedOrLarger) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    kpiActiveStudents(Modifier.weight(1f))
                    kpiCollected(Modifier.weight(1f))
                    kpiPending(Modifier.weight(1f))
                    kpiAttendance(Modifier.weight(1f))
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        kpiActiveStudents(Modifier.weight(1f))
                        kpiCollected(Modifier.weight(1f))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        kpiPending(Modifier.weight(1f))
                        kpiAttendance(Modifier.weight(1f))
                    }
                }
            }
        }

        // Quick Actions
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(title = "Quick Actions")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionChip(
                        label = "Add Student",
                        icon = Icons.Default.PersonAdd,
                        testTag = "quick_add_student",
                        onClick = { viewModel.navigateTo(SubRoute.StudentForm(null)) }
                    )
                    QuickActionChip(
                        label = "Collect Fee",
                        icon = Icons.Default.Payments,
                        testTag = "quick_collect_fee",
                        onClick = { viewModel.navigateTo(SubRoute.CollectPayment()) }
                    )
                    QuickActionChip(
                        label = "Remind Students",
                        icon = Icons.AutoMirrored.Filled.Send,
                        testTag = "quick_fee_reminders",
                        onClick = { viewModel.navigateTo(SubRoute.FeeReminders) }
                    )
                    QuickActionChip(
                        label = "Take Attendance",
                        icon = Icons.Default.HowToReg,
                        testTag = "quick_take_attendance",
                        onClick = { viewModel.selectTab(MainTab.ATTENDANCE) }
                    )
                    QuickActionChip(
                        label = "Add Batch",
                        icon = Icons.Default.Add,
                        testTag = "quick_add_batch",
                        onClick = { viewModel.navigateTo(SubRoute.Batches) }
                    )
                    QuickActionChip(
                        label = "Generate Report",
                        icon = Icons.Default.Assessment,
                        testTag = "quick_generate_report",
                        onClick = { viewModel.navigateTo(SubRoute.Reports) }
                    )
                }
            }
        }

        if (adaptive.isExpandedOrLarger) {
            // Wide Tablet / Android Laptop 2-column balanced dashboard
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(modifier = Modifier.weight(1.15f)) {
                        MonthlyCollectionSection(
                            hasPayments = validPayments.isNotEmpty(),
                            monthlyChartPoints = monthlyChartPoints,
                            currency = currency,
                            onOpenReports = { viewModel.navigateTo(SubRoute.Reports) }
                        )
                    }
                    Box(modifier = Modifier.weight(0.85f)) {
                        TodaysClassesSection(
                            todayBatches = todayBatches,
                            todayDayCode = todayDayCode,
                            onManageBatches = { viewModel.navigateTo(SubRoute.Batches) },
                            onOpenBatch = { viewModel.navigateTo(SubRoute.BatchDetail(it)) },
                            onTakeAttendance = { viewModel.openAttendanceForBatch(it) }
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        FeeRemindersSection(
                            pendingInvoices = pendingInvoices,
                            today = today,
                            currency = currency,
                            dateFormat = dateFormat,
                            onOpenAllReminders = { viewModel.navigateTo(SubRoute.FeeReminders) },
                            onCollectInvoice = { inv ->
                                viewModel.navigateTo(
                                    SubRoute.CollectPayment(
                                        preselectedStudentId = inv.studentId,
                                        preselectedInvoiceId = inv.id
                                    )
                                )
                            },
                            onRemindInvoice = { inv ->
                                reminderTarget = ParentReminderService.buildSummaryForInvoice(
                                    student = studentsById[inv.studentId],
                                    invoice = inv,
                                    todayIso = today
                                )
                            }
                        )
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        RecentPaymentsSection(
                            latestPayments = latestPayments,
                            currency = currency,
                            dateFormat = dateFormat,
                            onCollect = { viewModel.navigateTo(SubRoute.CollectPayment()) },
                            onOpenReceipt = { viewModel.navigateTo(SubRoute.ReceiptPreview(it)) }
                        )
                    }
                }
            }
        } else {
            // Mobile / Compact vertical stack
            item {
                MonthlyCollectionSection(
                    hasPayments = validPayments.isNotEmpty(),
                    monthlyChartPoints = monthlyChartPoints,
                    currency = currency,
                    onOpenReports = { viewModel.navigateTo(SubRoute.Reports) }
                )
            }
            item {
                TodaysClassesSection(
                    todayBatches = todayBatches,
                    todayDayCode = todayDayCode,
                    onManageBatches = { viewModel.navigateTo(SubRoute.Batches) },
                    onOpenBatch = { viewModel.navigateTo(SubRoute.BatchDetail(it)) },
                    onTakeAttendance = { viewModel.openAttendanceForBatch(it) }
                )
            }
            item {
                FeeRemindersSection(
                    pendingInvoices = pendingInvoices,
                    today = today,
                    currency = currency,
                    dateFormat = dateFormat,
                    onOpenAllReminders = { viewModel.navigateTo(SubRoute.FeeReminders) },
                    onCollectInvoice = { inv ->
                        viewModel.navigateTo(
                            SubRoute.CollectPayment(
                                preselectedStudentId = inv.studentId,
                                preselectedInvoiceId = inv.id
                            )
                        )
                    },
                    onRemindInvoice = { inv ->
                        reminderTarget = ParentReminderService.buildSummaryForInvoice(
                            student = studentsById[inv.studentId],
                            invoice = inv,
                            todayIso = today
                        )
                    }
                )
            }
            item {
                RecentPaymentsSection(
                    latestPayments = latestPayments,
                    currency = currency,
                    dateFormat = dateFormat,
                    onCollect = { viewModel.navigateTo(SubRoute.CollectPayment()) },
                    onOpenReceipt = { viewModel.navigateTo(SubRoute.ReceiptPreview(it)) }
                )
            }
        }

        // Recently Added Students (2-column on Medium/Expanded/Desktop, 1-column on phones)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(
                    title = "Recently Added Students",
                    actionLabel = "View All",
                    onActionClick = { viewModel.selectTab(MainTab.STUDENTS) }
                )
                if (recentStudents.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Default.PersonAdd,
                        title = "Start Adding Your Students",
                        subtitle = "Add your students with their monthly tuition fee to track attendance, fees, and receipts offline.",
                        actionLabel = "Add First Student",
                        onAction = { viewModel.navigateTo(SubRoute.StudentForm(null)) }
                    )
                } else if (adaptive.widthDp >= 680.dp) {
                    recentStudents.chunked(2).forEach { pair ->
                        AdaptivePairRow(items = pair, spacing = 12.dp) { stu ->
                            RecentStudentCard(
                                student = stu,
                                currency = currency,
                                dateFormat = dateFormat,
                                onClick = { viewModel.navigateTo(SubRoute.StudentDetail(stu.id)) }
                            )
                        }
                    }
                } else {
                    recentStudents.forEach { stu ->
                        RecentStudentCard(
                            student = stu,
                            currency = currency,
                            dateFormat = dateFormat,
                            onClick = { viewModel.navigateTo(SubRoute.StudentDetail(stu.id)) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthlyCollectionSection(
    hasPayments: Boolean,
    monthlyChartPoints: List<BarChartPoint>,
    currency: String,
    onOpenReports: () -> Unit
) {
    TuitionCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Monthly Collection",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Actual cash collected (last 6 months)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledTonalButton(
                    onClick = onOpenReports,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text("Reports", style = MaterialTheme.typography.labelMedium)
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            if (!hasPayments) {
                Text(
                    text = "Record fee payments to see your monthly collection trends here.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            } else {
                MonthlyBarChart(
                    points = monthlyChartPoints,
                    currencySymbol = currency,
                    primaryColor = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun TodaysClassesSection(
    todayBatches: List<BatchWithStudentCount>,
    todayDayCode: String,
    onManageBatches: () -> Unit,
    onOpenBatch: (Long) -> Unit,
    onTakeAttendance: (Long) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeader(
            title = "Today's Scheduled Classes",
            actionLabel = "All Batches",
            onActionClick = onManageBatches
        )
        if (todayBatches.isEmpty()) {
            EmptyStateCard(
                icon = Icons.Default.Schedule,
                title = "No Classes Scheduled Today",
                subtitle = "Create a batch with $todayDayCode in its teaching days to track today's schedule.",
                actionLabel = "Manage Batches",
                onAction = onManageBatches
            )
        } else {
            todayBatches.forEach { batch ->
                TuitionCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onOpenBatch(batch.id) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(batch.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "${batch.subject}${if (batch.classGrade.isNotBlank()) " • ${batch.classGrade}" else ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${batch.startTime} - ${batch.endTime}  •  ${batch.studentCount} students",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        FilledTonalButton(onClick = { onTakeAttendance(batch.id) }) {
                            Text("Attend")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FeeRemindersSection(
    pendingInvoices: List<InvoiceWithDetails>,
    today: String,
    currency: String,
    dateFormat: String,
    onOpenAllReminders: () -> Unit,
    onCollectInvoice: (InvoiceWithDetails) -> Unit,
    onRemindInvoice: (InvoiceWithDetails) -> Unit
) {
    val semantic = LocalSemanticColors.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeader(
            title = "Fee Reminders",
            actionLabel = "Send All",
            onActionClick = onOpenAllReminders
        )
        if (pendingInvoices.isEmpty()) {
            TuitionCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = semantic.success
                    )
                    Column {
                        Text("All caught up!", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "No pending or overdue invoices right now.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            pendingInvoices.forEach { inv ->
                val isOverdue = inv.dueDate < today
                TuitionCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onCollectInvoice(inv) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (isOverdue) Icons.Default.Warning else Icons.Default.NotificationsActive,
                                contentDescription = null,
                                tint = if (isOverdue) semantic.danger else semantic.warning,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    inv.studentName,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${DateUtils.monthYearLabel(inv.feeMonth, inv.feeYear)} • Due ${DateUtils.formatDisplayDate(inv.dueDate, dateFormat)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isOverdue) semantic.danger else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = MoneyUtils.formatPaise(inv.remainingBalancePaise, currency),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (isOverdue) semantic.danger else MaterialTheme.colorScheme.onSurface
                                )
                                InvoiceStatusBadge(inv.status)
                            }
                            IconButton(
                                onClick = { onRemindInvoice(inv) },
                                modifier = Modifier.testTag("dashboard_remind_btn_${inv.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Send fee reminder for ${inv.studentName}",
                                    tint = MaterialTheme.colorScheme.primary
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
private fun RecentPaymentsSection(
    latestPayments: List<PaymentWithDetails>,
    currency: String,
    dateFormat: String,
    onCollect: () -> Unit,
    onOpenReceipt: (Long) -> Unit
) {
    val semantic = LocalSemanticColors.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeader(
            title = "Recent Payments",
            actionLabel = "Collect",
            onActionClick = onCollect
        )
        if (latestPayments.isEmpty()) {
            EmptyStateCard(
                icon = Icons.Default.ReceiptLong,
                title = "No Payments Recorded Yet",
                subtitle = "Generate monthly invoices and record fee payments to build your ledger and PDF receipts.",
                actionLabel = "Collect Fee",
                onAction = onCollect
            )
        } else {
            latestPayments.forEach { pay ->
                TuitionCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onOpenReceipt(pay.id) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(pay.studentName, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "${pay.receiptNumber} • ${PaymentMethod.fromCode(pay.paymentMethod).label} • ${DateUtils.formatDisplayDate(pay.paymentDate, dateFormat)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "+${MoneyUtils.formatPaise(pay.amountPaise, currency)}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = semantic.success
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentStudentCard(
    student: StudentEntity,
    currency: String,
    dateFormat: String,
    onClick: () -> Unit
) {
    TuitionCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StudentAvatar(name = student.name, isActive = student.isActive)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(student.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = buildString {
                        if (student.classGrade.isNotBlank()) append(student.classGrade)
                        if (student.subjects.isNotBlank()) {
                            if (isNotEmpty()) append(" • ")
                            append(student.subjects)
                        }
                        if (isEmpty()) append("Admitted ${DateUtils.formatDisplayDate(student.admissionDate, dateFormat)}")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = "${MoneyUtils.formatPaise(student.monthlyFeePaise, currency)}/mo",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun DashboardKpiCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier,
    trailingGraphic: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    TuitionCard(modifier = modifier, onClick = onClick) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .minimalCardAccent(accentColor)
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
                if (trailingGraphic != null) {
                    trailingGraphic()
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickActionChip(
    label: String,
    icon: ImageVector,
    testTag: String,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val borderColor by animateColorAsState(
        targetValue = if (isHovered) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
        } else {
            LocalSemanticColors.current.cardBorder
        },
        animationSpec = tween(140),
        label = "quick_action_hover_border"
    )
    Surface(
        modifier = Modifier
            .pressScale(interactionSource, pressedScale = 0.96f)
            .clip(RoundedCornerShape(14.dp))
            .pointerHoverIcon(PointerIcon.Hand)
            .hoverable(interactionSource = interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick
            )
            .testTag(testTag),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = if (isHovered) 3.dp else 1.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
