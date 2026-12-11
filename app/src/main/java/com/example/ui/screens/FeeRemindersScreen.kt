package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.entity.TeacherSettings
import com.example.services.ParentDueSummary
import com.example.services.ParentReminderService
import com.example.services.ReminderTemplateStyle
import com.example.ui.SubRoute
import com.example.ui.TuitionViewModel
import com.example.ui.components.AdaptivePairRow
import com.example.ui.components.AdaptiveScreenContainer
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LocalAdaptiveLayoutInfo
import com.example.ui.components.StatusPill
import com.example.ui.components.StudentAvatar
import com.example.ui.components.SubScreenTopBar
import com.example.ui.components.TuitionCard
import com.example.ui.components.minimalCardAccent
import com.example.ui.theme.LocalSemanticColors
import com.example.utils.DateUtils
import com.example.utils.MoneyUtils

private val WhatsAppGreen = Color(0xFF16A34A)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FeeRemindersScreen(
    viewModel: TuitionViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val students by viewModel.allStudents.collectAsStateWithLifecycle()
    val invoices by viewModel.allInvoices.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val semantic = LocalSemanticColors.current

    val today = remember { DateUtils.todayIso() }
    val allDueSummaries = remember(students, invoices, today) {
        ParentReminderService.buildDueSummaries(students, invoices, today)
    }

    val adaptive = LocalAdaptiveLayoutInfo.current
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var activeFilter by rememberSaveable { mutableStateOf("ALL") } // ALL, OVERDUE, HAS_PHONE, NO_PHONE
    var defaultStyle by remember(settings.customReminderTemplate) {
        mutableStateOf(
            if (settings.customReminderTemplate.isNotBlank()) ReminderTemplateStyle.CUSTOM
            else ReminderTemplateStyle.POLITE
        )
    }
    var showTemplateEditor by remember { mutableStateOf(false) }
    var templateDraft by remember(settings.customReminderTemplate) {
        mutableStateOf(
            settings.customReminderTemplate.ifBlank { ParentReminderService.DEFAULT_CUSTOM_TEMPLATE }
        )
    }
    var composerTarget by remember { mutableStateOf<ParentDueSummary?>(null) }

    val filteredSummaries = remember(allDueSummaries, searchQuery, activeFilter) {
        val q = searchQuery.trim().lowercase()
        allDueSummaries.filter { item ->
            val matchQuery = q.isEmpty() ||
                item.studentName.lowercase().contains(q) ||
                item.guardianName.lowercase().contains(q) ||
                item.guardianPhone.contains(q) ||
                item.studentPhone.contains(q)
            val matchFilter = when (activeFilter) {
                "OVERDUE" -> item.isOverdue
                "HAS_PHONE" -> item.preferredPhone.isNotBlank()
                "NO_PHONE" -> item.preferredPhone.isBlank()
                else -> true
            }
            matchQuery && matchFilter
        }
    }

    val totalPendingPaise = remember(allDueSummaries) { allDueSummaries.sumOf { it.totalDuePaise } }
    val overdueCount = remember(allDueSummaries) { allDueSummaries.count { it.isOverdue } }

    composerTarget?.let { summary ->
        ReminderComposerDialog(
            summary = summary,
            settings = settings,
            initialStyle = if (summary.isOverdue && defaultStyle == ReminderTemplateStyle.POLITE) {
                ReminderTemplateStyle.OVERDUE
            } else {
                defaultStyle
            },
            onDismiss = { composerTarget = null },
            onSaveCustomTemplate = { newTemplate ->
                viewModel.saveSettings(
                    settings.copy(customReminderTemplate = newTemplate),
                    "Custom reminder template saved"
                )
            },
            onReminderSent = { channel, msg ->
                viewModel.logFeeReminderSent(summary.studentId, summary.studentName, channel)
                viewModel.showMessage(msg)
            },
            onShowMessage = { viewModel.showMessage(it) }
        )
    }

    Scaffold(
        topBar = {
            SubScreenTopBar(
                title = "Student Fee Reminders",
                subtitle = "Generate & send WhatsApp or SMS due notices",
                onBack = onBack,
                actions = {
                    IconButton(
                        onClick = { showTemplateEditor = !showTemplateEditor },
                        modifier = Modifier.testTag("toggle_template_editor_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = "Customize reminder template"
                        )
                    }
                }
            )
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
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .testTag("fee_reminders_screen"),
            contentPadding = PaddingValues(horizontal = adaptive.horizontalPadding, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Summary Card
            item(key = "reminders_summary_card") {
                TuitionCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimalCardAccent(
                                if (overdueCount > 0) semantic.warning else MaterialTheme.colorScheme.primary
                            )
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    "Students with Dues",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    "${allDueSummaries.size}",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    "Total Due",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    MoneyUtils.formatPaise(totalPendingPaise, settings.currencySymbol),
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = if (totalPendingPaise > 0L) semantic.warning else semantic.success
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    "Overdue",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    "$overdueCount",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = if (overdueCount > 0) semantic.danger else semantic.success
                                )
                            }
                        }

                        HorizontalDivider()

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Quick-Send Message Style",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                TextButton(
                                    onClick = { showTemplateEditor = !showTemplateEditor },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(if (showTemplateEditor) "Hide Editor" else "Edit Template")
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ReminderTemplateStyle.entries.forEach { style ->
                                    FilterChip(
                                        selected = defaultStyle == style,
                                        onClick = { defaultStyle = style },
                                        label = { Text(style.label) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Collapsible Custom Template Editor
            item(key = "custom_template_editor") {
                AnimatedVisibility(visible = showTemplateEditor) {
                    TuitionCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("My Custom Reminder Template", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Tap a variable chip to insert dynamic details automatically for every student.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                listOf(
                                    "{student_name}" to "Student",
                                    "{due_amount}" to "Amount",
                                    "{months}" to "Months",
                                    "{due_date}" to "Due Date",
                                    "{centre_name}" to "Centre",
                                    "{teacher_name}" to "Teacher",
                                    "{parent_name}" to "Guardian"
                                ).forEach { (token, label) ->
                                    AssistChip(
                                        onClick = {
                                            templateDraft = if (templateDraft.isBlank()) token else "$templateDraft $token"
                                        },
                                        label = { Text("+ $label", style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = templateDraft,
                                onValueChange = { templateDraft = it },
                                label = { Text("Template Text") },
                                minLines = 3,
                                maxLines = 6,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        viewModel.saveSettings(
                                            settings.copy(customReminderTemplate = templateDraft.trim()),
                                            "Custom reminder template saved"
                                        )
                                        defaultStyle = ReminderTemplateStyle.CUSTOM
                                        showTemplateEditor = false
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("save_reminder_template_btn")
                                ) {
                                    Text("Save Template")
                                }
                                OutlinedButton(
                                    onClick = { templateDraft = ParentReminderService.DEFAULT_CUSTOM_TEMPLATE },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Reset")
                                }
                            }
                        }
                    }
                }
            }

            // Search & Filter Bar
            item(key = "reminders_search_filters") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search student, phone, or guardian...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            "ALL" to "All Due (${allDueSummaries.size})",
                            "OVERDUE" to "Overdue ($overdueCount)",
                            "HAS_PHONE" to "With Phone",
                            "NO_PHONE" to "Missing Phone"
                        ).forEach { (key, label) ->
                            FilterChip(
                                selected = activeFilter == key,
                                onClick = { activeFilter = key },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }

            if (filteredSummaries.isEmpty()) {
                item(key = "reminders_empty_state") {
                    EmptyStateCard(
                        icon = Icons.Default.CheckCircle,
                        title = if (allDueSummaries.isEmpty()) "All Fees Are Cleared!" else "No Matching Students",
                        subtitle = if (allDueSummaries.isEmpty()) {
                            "Every student's tuition fee is paid up to date. New pending invoices will appear here automatically."
                        } else {
                            "Try clearing your search text or switching the filter chip above."
                        }
                    )
                }
            } else if (adaptive.widthDp >= 720.dp) {
                val pairs = filteredSummaries.chunked(2)
                items(
                    items = pairs,
                    key = { pair -> pair.joinToString("_") { it.studentId.toString() } },
                    contentType = { "parent_due_card_pair" }
                ) { pair ->
                    AdaptivePairRow(items = pair) { item ->
                        ParentDueReminderCard(
                            summary = item,
                            currency = settings.currencySymbol,
                            dateFormat = settings.dateFormat,
                            onQuickWhatsApp = {
                                val styleToUse = if (item.isOverdue && defaultStyle == ReminderTemplateStyle.POLITE) {
                                    ReminderTemplateStyle.OVERDUE
                                } else {
                                    defaultStyle
                                }
                                val msg = ParentReminderService.generateMessage(item, settings, styleToUse)
                                val result = ParentReminderService.sendViaWhatsApp(context, item.preferredPhone, msg)
                                if (result.launched) {
                                    viewModel.logFeeReminderSent(item.studentId, item.studentName, "WHATSAPP")
                                }
                                viewModel.showMessage(result.message)
                            },
                            onQuickSms = {
                                val styleToUse = if (defaultStyle == ReminderTemplateStyle.POLITE) {
                                    ReminderTemplateStyle.SHORT_SMS
                                } else {
                                    defaultStyle
                                }
                                val msg = ParentReminderService.generateMessage(item, settings, styleToUse)
                                val result = ParentReminderService.sendViaSms(context, item.preferredPhone, msg)
                                if (result.launched) {
                                    viewModel.logFeeReminderSent(item.studentId, item.studentName, "SMS")
                                }
                                viewModel.showMessage(result.message)
                            },
                            onCustomize = { composerTarget = item },
                            onAddPhone = { viewModel.navigateTo(SubRoute.StudentForm(item.studentId)) }
                        )
                    }
                }
            } else {
                items(
                    items = filteredSummaries,
                    key = { it.studentId },
                    contentType = { "parent_due_card" }
                ) { item ->
                    ParentDueReminderCard(
                        summary = item,
                        currency = settings.currencySymbol,
                        dateFormat = settings.dateFormat,
                        onQuickWhatsApp = {
                            val styleToUse = if (item.isOverdue && defaultStyle == ReminderTemplateStyle.POLITE) {
                                ReminderTemplateStyle.OVERDUE
                            } else {
                                defaultStyle
                            }
                            val msg = ParentReminderService.generateMessage(item, settings, styleToUse)
                            val result = ParentReminderService.sendViaWhatsApp(context, item.preferredPhone, msg)
                            if (result.launched) {
                                viewModel.logFeeReminderSent(item.studentId, item.studentName, "WHATSAPP")
                            }
                            viewModel.showMessage(result.message)
                        },
                        onQuickSms = {
                            val styleToUse = if (defaultStyle == ReminderTemplateStyle.POLITE) {
                                ReminderTemplateStyle.SHORT_SMS
                            } else {
                                defaultStyle
                            }
                            val msg = ParentReminderService.generateMessage(item, settings, styleToUse)
                            val result = ParentReminderService.sendViaSms(context, item.preferredPhone, msg)
                            if (result.launched) {
                                viewModel.logFeeReminderSent(item.studentId, item.studentName, "SMS")
                            }
                            viewModel.showMessage(result.message)
                        },
                        onCustomize = { composerTarget = item },
                        onAddPhone = { viewModel.navigateTo(SubRoute.StudentForm(item.studentId)) }
                    )
                }
            }
        }
        }
    }
}

@Composable
private fun ParentDueReminderCard(
    summary: ParentDueSummary,
    currency: String,
    dateFormat: String,
    onQuickWhatsApp: () -> Unit,
    onQuickSms: () -> Unit,
    onCustomize: () -> Unit,
    onAddPhone: () -> Unit
) {
    val semantic = LocalSemanticColors.current
    val hasPhone = summary.preferredPhone.isNotBlank()

    TuitionCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    StudentAvatar(name = summary.studentName, isActive = true)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            summary.studentName,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (hasPhone) {
                                "${summary.preferredRecipientLabel} • ${summary.preferredPhone}"
                            } else {
                                "No student or guardian phone saved"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (hasPhone) MaterialTheme.colorScheme.onSurfaceVariant else semantic.warning,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = MoneyUtils.formatPaise(summary.totalDuePaise, currency),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (summary.isOverdue) semantic.danger else semantic.warning
                    )
                    StatusPill(
                        text = if (summary.isOverdue) "OVERDUE" else "DUE",
                        backgroundColor = if (summary.isOverdue) semantic.dangerContainer else semantic.warningContainer,
                        contentColor = if (summary.isOverdue) semantic.danger else semantic.warning
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${summary.monthsSummary} • Due ${DateUtils.formatDisplayDate(summary.earliestDueDate, dateFormat)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (!hasPhone) {
                    TextButton(
                        onClick = onAddPhone,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Phone", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onQuickWhatsApp,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WhatsAppGreen,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("send_whatsapp_btn_${summary.studentId}")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("WhatsApp", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                FilledTonalButton(
                    onClick = onQuickSms,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("send_sms_btn_${summary.studentId}")
                ) {
                    Icon(Icons.Default.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("SMS", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onCustomize,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("customize_reminder_btn_${summary.studentId}")
                ) {
                    Icon(Icons.Default.EditNote, contentDescription = "Customize reminder", modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

/**
 * Reusable custom WhatsApp / SMS fee reminder composer dialog.
 * Can be opened from Fee Reminders Hub, Home Dashboard, Fees Screen, or Student Detail Screen.
 */
@Composable
fun ReminderComposerDialog(
    summary: ParentDueSummary,
    settings: TeacherSettings,
    initialStyle: ReminderTemplateStyle = if (summary.isOverdue) ReminderTemplateStyle.OVERDUE else ReminderTemplateStyle.POLITE,
    onDismiss: () -> Unit,
    onSaveCustomTemplate: (String) -> Unit,
    onReminderSent: (channel: String, statusMessage: String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val semantic = LocalSemanticColors.current

    var selectedStyle by remember(summary.studentId) { mutableStateOf(initialStyle) }
    var recipientPhone by remember(summary.studentId) { mutableStateOf(summary.preferredPhone) }
    var messageBody by remember(summary.studentId) {
        mutableStateOf(ParentReminderService.generateMessage(summary, settings, initialStyle))
    }

    val smsSegments = ((messageBody.length.coerceAtLeast(1) - 1) / 160) + 1

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Send Fee Reminder", style = MaterialTheme.typography.titleLarge)
                Text(
                    "${summary.studentName} • ${MoneyUtils.formatPaise(summary.totalDuePaise, settings.currencySymbol)} (${summary.monthsSummary})",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (summary.isOverdue) semantic.danger else semantic.warning,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Quick recipient switcher if both Student & Guardian numbers are present
                if (summary.studentPhone.isNotBlank() && summary.guardianPhone.isNotBlank() &&
                    summary.guardianPhone != summary.studentPhone
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = recipientPhone == summary.studentPhone,
                            onClick = { recipientPhone = summary.studentPhone },
                            label = { Text("Student") }
                        )
                        FilterChip(
                            selected = recipientPhone == summary.guardianPhone,
                            onClick = { recipientPhone = summary.guardianPhone },
                            label = { Text("Guardian") }
                        )
                    }
                }

                OutlinedTextField(
                    value = recipientPhone,
                    onValueChange = { recipientPhone = it },
                    label = { Text("Student / Recipient Phone") },
                    placeholder = { Text("e.g. +91 9876543210") },
                    leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reminder_phone_input")
                )

                if (recipientPhone.isBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(semantic.warningContainer)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.Warning,
                            contentDescription = null,
                            tint = semantic.warning,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            "Enter a phone number above or pick a contact directly inside WhatsApp/SMS.",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.warning
                        )
                    }
                }

                // Style selector chips
                Text(
                    "Message Tone",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ReminderTemplateStyle.entries.forEach { style ->
                        FilterChip(
                            selected = selectedStyle == style,
                            onClick = {
                                selectedStyle = style
                                messageBody = ParentReminderService.generateMessage(summary, settings, style)
                            },
                            label = { Text(style.label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = messageBody,
                    onValueChange = { messageBody = it },
                    label = { Text("Custom Reminder Message") },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reminder_message_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "${messageBody.length} chars • $smsSegments SMS",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(
                            onClick = {
                                ParentReminderService.copyMessage(context, messageBody)
                                onShowMessage("Reminder copied to clipboard.")
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Copy", style = MaterialTheme.typography.labelSmall)
                        }
                        TextButton(
                            onClick = { onSaveCustomTemplate(messageBody.trim()) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text("Save Default", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                // Primary Send Actions (WhatsApp + SMS)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        enabled = messageBody.isNotBlank(),
                        onClick = {
                            val res = ParentReminderService.sendViaWhatsApp(context, recipientPhone, messageBody)
                            if (res.launched) {
                                onReminderSent("WHATSAPP", res.message)
                                onDismiss()
                            } else {
                                onShowMessage(res.message)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = WhatsAppGreen,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("composer_send_whatsapp_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("WhatsApp", maxLines = 1)
                    }
                    FilledTonalButton(
                        enabled = messageBody.isNotBlank(),
                        onClick = {
                            val res = ParentReminderService.sendViaSms(context, recipientPhone, messageBody)
                            if (res.launched) {
                                onReminderSent("SMS", res.message)
                                onDismiss()
                            } else {
                                onShowMessage(res.message)
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("composer_send_sms_btn")
                    ) {
                        Icon(Icons.Default.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("SMS", maxLines = 1)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}
