package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.TuitionDeskDatabase
import com.example.services.ReminderService
import com.example.ui.SubRoute
import com.example.ui.TuitionViewModel
import com.example.ui.components.AdaptiveScreenContainer
import com.example.ui.components.LocalAdaptiveLayoutInfo
import com.example.ui.components.SubScreenTopBar
import com.example.ui.components.TuitionCard
import com.example.ui.theme.LocalSemanticColors
import com.example.utils.SecurityUtils

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    viewModel: TuitionViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val auditLogs by viewModel.recentAuditLogs.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val adaptive = LocalAdaptiveLayoutInfo.current
    val semantic = LocalSemanticColors.current

    var teacherName by rememberSaveable { mutableStateOf(settings.teacherName) }
    var centreName by rememberSaveable { mutableStateOf(settings.centreName) }
    var phone by rememberSaveable { mutableStateOf(settings.phone) }
    var address by rememberSaveable { mutableStateOf(settings.address) }
    var feeDueDayText by rememberSaveable { mutableStateOf(settings.feeDueDay.toString()) }

    var syncedTeacherName by rememberSaveable { mutableStateOf(settings.teacherName) }
    var syncedCentreName by rememberSaveable { mutableStateOf(settings.centreName) }
    var syncedPhone by rememberSaveable { mutableStateOf(settings.phone) }
    var syncedAddress by rememberSaveable { mutableStateOf(settings.address) }
    var syncedFeeDueDay by rememberSaveable { mutableStateOf(settings.feeDueDay.toString()) }

    LaunchedEffect(settings) {
        if (teacherName == syncedTeacherName) teacherName = settings.teacherName
        syncedTeacherName = settings.teacherName
        if (centreName == syncedCentreName) centreName = settings.centreName
        syncedCentreName = settings.centreName
        if (phone == syncedPhone) phone = settings.phone
        syncedPhone = settings.phone
        if (address == syncedAddress) address = settings.address
        syncedAddress = settings.address
        val newDueDay = settings.feeDueDay.toString()
        if (feeDueDayText == syncedFeeDueDay) feeDueDayText = newDueDay
        syncedFeeDueDay = newDueDay
    }

    var showPinDialog by remember { mutableStateOf(false) }
    var showAuditDialog by remember { mutableStateOf(false) }

    // Zero-permission Android Photo Picker for optional teacher profile photo
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {
                // Non-persistable URI still works in current session
            }
            viewModel.saveSettings(settings.copy(profileImageUri = uri.toString()), "Profile photo updated")
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            ReminderService.showImmediateLocalNotification(
                context,
                3001,
                "TuitionDesk Reminders Active",
                "Offline reminders are enabled on this device."
            )
            viewModel.showMessage("Notification permission granted.")
        } else {
            viewModel.showMessage("Notification permission denied. Enable in system settings to receive local reminders.")
        }
    }

    if (showPinDialog) {
        PinSetupDialog(
            isChanging = settings.pinEnabled,
            onDismiss = { showPinDialog = false },
            onSetPin = { newPin ->
                val salt = SecurityUtils.generateSalt()
                val hash = SecurityUtils.hashPin(newPin, salt)
                viewModel.saveSettings(
                    settings.copy(pinEnabled = true, pinSalt = salt, pinHash = hash),
                    "App PIN saved"
                )
                showPinDialog = false
            },
            onDisablePin = {
                viewModel.saveSettings(
                    settings.copy(pinEnabled = false, pinSalt = "", pinHash = ""),
                    "App PIN disabled"
                )
                showPinDialog = false
            }
        )
    }

    if (showAuditDialog) {
        AlertDialog(
            onDismissRequest = { showAuditDialog = false },
            title = { Text("Audit Trail (${auditLogs.size})") },
            text = {
                if (auditLogs.isEmpty()) {
                    Text("No audit entries recorded yet.")
                } else {
                    LazyColumn(
                        modifier = Modifier.height(300.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(auditLogs, key = { it.id }) { log ->
                            Column {
                                Text("${log.action} • ${log.entityType}", style = MaterialTheme.typography.labelMedium)
                                Text(log.summary, style = MaterialTheme.typography.bodySmall)
                                Text(
                                    log.createdAt,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                HorizontalDivider(modifier = Modifier.padding(top = 6.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAuditDialog = false }) { Text("Close") }
            }
        )
    }

    val dbFile = remember { context.getDatabasePath(TuitionDeskDatabase.DATABASE_NAME) }
    val dbSizeKb = remember(auditLogs.size) { (dbFile.length() / 1024L).coerceAtLeast(1L) }

    Scaffold(
        topBar = { SubScreenTopBar(title = "Settings", onBack = onBack) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        AdaptiveScreenContainer(
            maxWidth = 780.dp,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
                    .testTag("settings_screen"),
                contentPadding = PaddingValues(horizontal = adaptive.horizontalPadding, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
            // 1. Teacher Profile
            item {
                TuitionCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Teacher Profile (Shown on Receipts)", style = MaterialTheme.typography.titleMedium)

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(60.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                                    .clickable {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (settings.profileImageUri.isNotBlank()) {
                                    AsyncImage(
                                        model = settings.profileImageUri,
                                        contentDescription = "Teacher profile photo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(
                                        Icons.Default.AccountCircle,
                                        contentDescription = "Pick profile photo",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(34.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            OutlinedButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                            ) {
                                Icon(Icons.Default.PhotoCamera, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Choose Photo")
                            }
                        }

                        OutlinedTextField(
                            value = teacherName,
                            onValueChange = { teacherName = it },
                            label = { Text("Teacher Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = centreName,
                            onValueChange = { centreName = it },
                            label = { Text("Tuition Centre Name (Optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it },
                            label = { Text("Contact Phone") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = address,
                            onValueChange = { address = it },
                            label = { Text("Address") },
                            maxLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = feeDueDayText,
                            onValueChange = { feeDueDayText = it.filter { c -> c.isDigit() }.take(2) },
                            label = { Text("Monthly Fee Due Day (1 - 28)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            enabled = !isBusy,
                            onClick = {
                                val dueDay = (feeDueDayText.toIntOrNull() ?: 10).coerceIn(1, 28)
                                viewModel.saveSettings(
                                    settings.copy(
                                        teacherName = teacherName.trim(),
                                        centreName = centreName.trim(),
                                        phone = phone.trim(),
                                        address = address.trim(),
                                        feeDueDay = dueDay
                                    ),
                                    "Profile saved"
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Save Profile & Billing Preferences")
                        }
                    }
                }
            }

            // 2. Application Preferences
            item {
                TuitionCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Application", style = MaterialTheme.typography.titleMedium)

                        SettingToggleRow(
                            title = "Dark Mode",
                            subtitle = "Midnight Slate dark theme by default (turn off for Light Mode)",
                            checked = settings.darkMode,
                            onCheckedChange = {
                                viewModel.saveSettings(settings.copy(darkMode = it), "Theme updated")
                            }
                        )

                        HorizontalDivider()
                        Text("Currency Symbol", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("₹", "$", "£", "€").forEach { sym ->
                                FilterChip(
                                    selected = settings.currencySymbol == sym,
                                    onClick = { viewModel.saveSettings(settings.copy(currencySymbol = sym)) },
                                    label = { Text(sym) }
                                )
                            }
                        }

                        Text("Date Format", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("DD MMM YYYY", "DD/MM/YYYY", "YYYY-MM-DD").forEach { fmt ->
                                FilterChip(
                                    selected = settings.dateFormat == fmt,
                                    onClick = { viewModel.saveSettings(settings.copy(dateFormat = fmt)) },
                                    label = { Text(fmt) }
                                )
                            }
                        }
                    }
                }
            }

            // 3. Offline Local Reminders
            item {
                TuitionCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Offline Local Reminders", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            "Reminders run strictly on-device via Android notifications. TuitionDesk never sends automatic messages without your confirmation.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        SettingToggleRow(
                            title = "Upcoming Monthly Fees",
                            subtitle = "Remind before monthly due dates",
                            checked = settings.upcomingFeeReminders,
                            onCheckedChange = {
                                viewModel.saveSettings(settings.copy(upcomingFeeReminders = it))
                            }
                        )
                        SettingToggleRow(
                            title = "Overdue Fee Reminders",
                            subtitle = "Daily reminder when invoices are overdue",
                            checked = settings.overdueFeeReminders,
                            onCheckedChange = {
                                viewModel.saveSettings(settings.copy(overdueFeeReminders = it))
                            }
                        )
                        SettingToggleRow(
                            title = "Scheduled Class Reminders",
                            subtitle = "Afternoon alert for today's teaching batches",
                            checked = settings.classScheduleReminders,
                            onCheckedChange = {
                                viewModel.saveSettings(settings.copy(classScheduleReminders = it))
                            }
                        )
                        SettingToggleRow(
                            title = "Attendance Reminders",
                            subtitle = "Evening reminder to log daily attendance",
                            checked = settings.attendanceReminders,
                            onCheckedChange = {
                                viewModel.saveSettings(settings.copy(attendanceReminders = it))
                            }
                        )

                        OutlinedButton(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    !ReminderService.hasNotificationPermission(context)
                                ) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    val sent = ReminderService.showImmediateLocalNotification(
                                        context,
                                        3002,
                                        "TuitionDesk Local Reminder",
                                        "Offline notifications are working properly on this device."
                                    )
                                    viewModel.showMessage(
                                        if (sent) "Test notification sent."
                                        else "Please grant notification permission."
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Send Test Local Notification")
                        }
                    }
                }
            }

            // 4. Security (Optional App PIN)
            item {
                TuitionCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = semantic.success)
                            Text("Security & App Lock", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            if (settings.pinEnabled) "4-digit App PIN is active." else "Optional 4-digit PIN lock is currently off.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = { showPinDialog = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (settings.pinEnabled) "Change or Disable PIN" else "Set Up 4-Digit App PIN")
                        }
                        if (settings.pinEnabled) {
                            Text("Auto-Lock After Inactivity", style = MaterialTheme.typography.labelLarge)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(0 to "Immediate", 1 to "1 min", 5 to "5 min", 15 to "15 min").forEach { (mins, label) ->
                                    FilterChip(
                                        selected = settings.autoLockMinutes == mins,
                                        onClick = {
                                            viewModel.saveSettings(settings.copy(autoLockMinutes = mins))
                                        },
                                        label = { Text(label) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 5. Data & Database Info
            item {
                TuitionCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Database & Audit Info", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "SQLite Engine: Room v${TuitionDeskDatabase.DATABASE_VERSION}  •  11 Normalized Tables  •  Size: ${dbSizeKb} KB",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = { viewModel.navigateTo(SubRoute.BackupRestore) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Backup, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Backup")
                            }
                            OutlinedButton(
                                onClick = { showAuditDialog = true },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Audit Trail (${auditLogs.size})")
                            }
                        }
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun PinSetupDialog(
    isChanging: Boolean,
    onDismiss: () -> Unit,
    onSetPin: (String) -> Unit,
    onDisablePin: () -> Unit
) {
    var pin1 by remember { mutableStateOf("") }
    var pin2 by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isChanging) "Manage App PIN" else "Set 4-Digit App PIN") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (error != null) {
                    Text(error!!, color = LocalSemanticColors.current.danger, style = MaterialTheme.typography.bodySmall)
                }
                OutlinedTextField(
                    value = pin1,
                    onValueChange = { pin1 = it.filter { c -> c.isDigit() }.take(4); error = null },
                    label = { Text("Enter 4-Digit PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = pin2,
                    onValueChange = { pin2 = it.filter { c -> c.isDigit() }.take(4); error = null },
                    label = { Text("Confirm 4-Digit PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (isChanging) {
                    TextButton(onClick = onDisablePin) {
                        Text("Disable App PIN", color = LocalSemanticColors.current.danger)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        pin1.length != 4 -> error = "PIN must be exactly 4 digits."
                        pin1 != pin2 -> error = "PINs do not match."
                        else -> onSetPin(pin1)
                    }
                }
            ) {
                Text("Save PIN")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
