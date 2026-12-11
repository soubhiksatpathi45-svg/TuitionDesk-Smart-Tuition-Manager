package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.services.BackupMetadata
import com.example.services.BackupRestoreService
import com.example.services.ReportExportService
import com.example.ui.TuitionViewModel
import com.example.ui.components.AdaptiveScreenContainer
import com.example.ui.components.LocalAdaptiveLayoutInfo
import com.example.ui.components.StatusPill
import com.example.ui.components.SubScreenTopBar
import com.example.ui.components.TuitionCard
import com.example.ui.theme.LocalSemanticColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class LocalBackupEntry(
    val file: File,
    val sizeKb: Long,
    val formattedModified: String,
    val isSafetyBackup: Boolean,
    val summary: BackupMetadata?
)

@Composable
fun BackupRestoreScreen(
    viewModel: TuitionViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val semantic = LocalSemanticColors.current
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val adaptive = LocalAdaptiveLayoutInfo.current

    // 0 = Backup, 1 = Restore
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    // Create backup state
    var backupPassword by remember { mutableStateOf("") }
    var showBackupPassword by remember { mutableStateOf(false) }
    var lastBackupMeta by remember { mutableStateOf<BackupMetadata?>(null) }
    var lastBackupFile by remember { mutableStateOf<File?>(null) }
    var refreshTrigger by remember { mutableIntStateOf(0) }

    // Restore flow state
    var isInspectingBackup by remember { mutableStateOf(false) }
    var candidateZipFile by remember { mutableStateOf<File?>(null) }
    var candidateDisplayName by remember { mutableStateOf("") }
    var candidateMeta by remember { mutableStateOf<BackupMetadata?>(null) }
    var restoreInspectError by remember { mutableStateOf<String?>(null) }
    var restorePasswordPrompt by remember { mutableStateOf(false) }
    var restorePasswordInput by remember { mutableStateOf("") }
    var showRestorePassword by remember { mutableStateOf(false) }
    var restoreValidationError by remember { mutableStateOf<String?>(null) }
    var showRestoreConfirm by remember { mutableStateOf(false) }
    var lastRestoredMeta by remember { mutableStateOf<BackupMetadata?>(null) }
    var fileToDelete by remember { mutableStateOf<File?>(null) }

    var localBackups by remember { mutableStateOf<List<LocalBackupEntry>>(emptyList()) }

    LaunchedEffect(refreshTrigger) {
        localBackups = withContext(Dispatchers.IO) {
            val dir = File(context.filesDir, "backups")
            val formatter = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
            dir.listFiles { f -> f.extension.equals("zip", ignoreCase = true) }
                ?.sortedByDescending { it.lastModified() }
                ?.map { file ->
                    LocalBackupEntry(
                        file = file,
                        sizeKb = (file.length() / 1024L).coerceAtLeast(1L),
                        formattedModified = formatter.format(Date(file.lastModified())),
                        isSafetyBackup = file.name.startsWith("Safety_PreRestore_"),
                        summary = BackupRestoreService.readBackupSummary(file)
                    )
                }
                ?: emptyList()
        }
    }

    fun inspectLocalFileForRestore(file: File, displayName: String) {
        selectedTab = 1
        isInspectingBackup = true
        restoreInspectError = null
        lastRestoredMeta = null
        scope.launch {
            try {
                val validation = withContext(Dispatchers.IO) {
                    BackupRestoreService.validateBackupFile(context, file, null)
                }
                candidateZipFile = file
                candidateDisplayName = displayName
                if (validation.requiresPassword) {
                    candidateMeta = validation.metadata
                    restorePasswordInput = ""
                    showRestorePassword = false
                    restoreValidationError = null
                    restorePasswordPrompt = true
                } else if (validation.isValid && validation.metadata != null) {
                    candidateMeta = validation.metadata
                    showRestoreConfirm = true
                } else {
                    candidateZipFile = null
                    candidateMeta = null
                    val err = validation.errorMessage ?: "Invalid backup archive."
                    restoreInspectError = err
                    viewModel.showMessage(err)
                }
            } catch (e: Exception) {
                candidateZipFile = null
                candidateMeta = null
                val err = "Failed to inspect backup: ${e.message ?: "Unknown error"}"
                restoreInspectError = err
                viewModel.showMessage(err)
            } finally {
                isInspectingBackup = false
            }
        }
    }

    fun handlePickedBackupUri(uri: Uri?) {
        if (uri == null) return
        selectedTab = 1
        isInspectingBackup = true
        restoreInspectError = null
        lastRestoredMeta = null
        scope.launch {
            try {
                val (tempFile, displayName) = withContext(Dispatchers.IO) {
                    val name = BackupRestoreService.getDisplayFileName(context, uri)
                    val temp = BackupRestoreService.copyUriToTempFile(context, uri)
                    temp to name
                }
                val validation = withContext(Dispatchers.IO) {
                    BackupRestoreService.validateBackupFile(context, tempFile, null)
                }
                candidateZipFile = tempFile
                candidateDisplayName = displayName
                if (validation.requiresPassword) {
                    candidateMeta = validation.metadata
                    restorePasswordInput = ""
                    showRestorePassword = false
                    restoreValidationError = null
                    restorePasswordPrompt = true
                } else if (validation.isValid && validation.metadata != null) {
                    candidateMeta = validation.metadata
                    showRestoreConfirm = true
                } else {
                    candidateZipFile = null
                    candidateMeta = null
                    val err = validation.errorMessage ?: "Selected file is not a valid TuitionDesk backup."
                    restoreInspectError = err
                    viewModel.showMessage(err)
                }
            } catch (e: Exception) {
                candidateZipFile = null
                candidateMeta = null
                val err = "Could not open selected backup file: ${e.message ?: "Access denied"}"
                restoreInspectError = err
                viewModel.showMessage(err)
            } finally {
                isInspectingBackup = false
            }
        }
    }

    // SAF Save Backup Location
    val saveBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        val src = lastBackupFile
        if (uri != null && src != null) {
            scope.launch(Dispatchers.IO) {
                try {
                    BackupRestoreService.copyFileToUri(context, src, uri)
                    viewModel.showMessage("Backup saved to chosen folder.")
                } catch (e: Exception) {
                    viewModel.showMessage("Could not save to chosen folder: ${e.message}")
                }
            }
        }
    }

    // Primary SAF OpenDocument picker + OEM fallback GetContent picker
    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> handlePickedBackupUri(uri) }

    val fallbackGetContentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri -> handlePickedBackupUri(uri) }

    fun launchBackupFilePicker() {
        try {
            openDocumentLauncher.launch(
                arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream", "*/*")
            )
        } catch (_: ActivityNotFoundException) {
            try {
                fallbackGetContentLauncher.launch("*/*")
            } catch (_: Exception) {
                viewModel.showMessage("No file picker app found on this device.")
            }
        } catch (_: SecurityException) {
            try {
                fallbackGetContentLauncher.launch("*/*")
            } catch (_: Exception) {
                viewModel.showMessage("Unable to open file picker on this device.")
            }
        }
    }

    // Password dialog for AES-256 encrypted backups
    if (restorePasswordPrompt && candidateZipFile != null) {
        AlertDialog(
            onDismissRequest = { restorePasswordPrompt = false },
            title = { Text("Unlock Encrypted Backup") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (candidateDisplayName.isNotBlank()) {
                        Text(
                            candidateDisplayName,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        "Enter the password used when this TuitionDesk backup was created.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (restoreValidationError != null) {
                        Text(
                            restoreValidationError!!,
                            color = semantic.danger,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    OutlinedTextField(
                        value = restorePasswordInput,
                        onValueChange = {
                            restorePasswordInput = it
                            restoreValidationError = null
                        },
                        label = { Text("Backup Password") },
                        visualTransformation = if (showRestorePassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showRestorePassword = !showRestorePassword }) {
                                Icon(
                                    imageVector = if (showRestorePassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (showRestorePassword) "Hide password" else "Show password"
                                )
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = restorePasswordInput.isNotEmpty() && !isInspectingBackup,
                    onClick = {
                        val file = candidateZipFile ?: return@Button
                        isInspectingBackup = true
                        scope.launch {
                            val res = withContext(Dispatchers.IO) {
                                BackupRestoreService.validateBackupFile(context, file, restorePasswordInput)
                            }
                            isInspectingBackup = false
                            if (res.isValid && res.metadata != null) {
                                candidateMeta = res.metadata
                                restorePasswordPrompt = false
                                showRestoreConfirm = true
                            } else {
                                restoreValidationError = res.errorMessage ?: "Incorrect password."
                            }
                        }
                    }
                ) {
                    Text("Verify Password")
                }
            },
            dismissButton = {
                TextButton(onClick = { restorePasswordPrompt = false }) { Text("Cancel") }
            }
        )
    }

    // Final Restore Confirmation Dialog
    if (showRestoreConfirm && candidateZipFile != null && candidateMeta != null) {
        val meta = candidateMeta!!
        AlertDialog(
            onDismissRequest = { showRestoreConfirm = false },
            title = { Text("Confirm Backup Restore") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "This will replace your current TuitionDesk records with the selected backup. An automatic safety backup of your current database will be saved first.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    HorizontalDivider()
                    if (candidateDisplayName.isNotBlank()) {
                        Text(
                            "File: $candidateDisplayName",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text("Created: ${meta.createdAt}", style = MaterialTheme.typography.labelMedium)
                    Text("Database Schema: v${meta.databaseVersion}", style = MaterialTheme.typography.labelMedium)
                    Text(
                        "Records: ${meta.studentCount} students • ${meta.invoiceCount} invoices • ${meta.paymentCount} payments",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !isBusy,
                    onClick = {
                        val file = candidateZipFile ?: return@Button
                        val pwd = if (meta.encrypted) restorePasswordInput else null
                        showRestoreConfirm = false
                        viewModel.restoreFromBackup(file, pwd) { restoredMeta ->
                            lastRestoredMeta = restoredMeta
                            candidateZipFile = null
                            candidateMeta = null
                            candidateDisplayName = ""
                            restorePasswordInput = ""
                            refreshTrigger++
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = semantic.danger,
                        contentColor = Color.White
                    )
                ) {
                    Text("Restore Now")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreConfirm = false }) { Text("Cancel") }
            }
        )
    }

    // Delete Local Backup Confirmation Dialog
    fileToDelete?.let { targetFile ->
        AlertDialog(
            onDismissRequest = { fileToDelete = null },
            title = { Text("Delete Saved Backup?") },
            text = {
                Text(
                    "Remove \"${targetFile.name}\" from on-device backup storage? This cannot be undone.",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val file = targetFile
                        fileToDelete = null
                        scope.launch {
                            val deleted = withContext(Dispatchers.IO) {
                                BackupRestoreService.deleteLocalBackup(context, file)
                            }
                            if (deleted) {
                                if (candidateZipFile?.absolutePath == file.absolutePath) {
                                    candidateZipFile = null
                                    candidateMeta = null
                                }
                                refreshTrigger++
                                viewModel.showMessage("Backup file deleted.")
                            } else {
                                viewModel.showMessage("Could not delete backup file.")
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = semantic.danger,
                        contentColor = Color.White
                    )
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { fileToDelete = null }) { Text("Cancel") }
            }
        )
    }

    Scaffold(
        topBar = {
            SubScreenTopBar(
                title = "Backup & Restore",
                subtitle = "Save or restore offline ZIP backups",
                onBack = onBack
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag("backup_restore_screen")
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    modifier = Modifier.testTag("backup_tab"),
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text("Backup", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    modifier = Modifier.testTag("restore_tab"),
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(
                                if (localBackups.isNotEmpty()) "Restore (${localBackups.size})" else "Restore",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                )
            }

            if (isBusy || isInspectingBackup) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            AdaptiveScreenContainer(
                maxWidth = 860.dp,
                modifier = Modifier.weight(1f)
            ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding(),
                contentPadding = PaddingValues(horizontal = adaptive.horizontalPadding, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (selectedTab == 0) {
                    // --- BACKUP TAB ---
                    item(key = "create_backup_card") {
                        TuitionCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Backup,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Text("Create Manual Backup", style = MaterialTheme.typography.titleMedium)
                                }
                                Text(
                                    "Exports your SQLite database, settings, and SHA-256 integrity metadata into ${BackupRestoreService.defaultBackupFileName()}.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                OutlinedTextField(
                                    value = backupPassword,
                                    onValueChange = { backupPassword = it },
                                    label = { Text("Optional Encryption Password (AES-256)") },
                                    placeholder = { Text("Leave blank for standard ZIP") },
                                    visualTransformation = if (showBackupPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                    trailingIcon = {
                                        IconButton(onClick = { showBackupPassword = !showBackupPassword }) {
                                            Icon(
                                                imageVector = if (showBackupPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                contentDescription = if (showBackupPassword) "Hide password" else "Show password"
                                            )
                                        }
                                    },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(
                                        enabled = !isBusy,
                                        onClick = {
                                            viewModel.createLocalBackup(backupPassword.ifBlank { null }) { file, meta ->
                                                lastBackupFile = file
                                                lastBackupMeta = meta
                                                refreshTrigger++
                                                try {
                                                    saveBackupLauncher.launch(file.name)
                                                } catch (_: Exception) {
                                                    viewModel.showMessage("Backup saved inside app storage (${file.name}).")
                                                }
                                            }
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("create_save_backup_btn")
                                    ) {
                                        Text("Create & Save", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    OutlinedButton(
                                        enabled = !isBusy,
                                        onClick = {
                                            viewModel.createLocalBackup(backupPassword.ifBlank { null }) { file, meta ->
                                                lastBackupFile = file
                                                lastBackupMeta = meta
                                                refreshTrigger++
                                                ReportExportService.shareFile(
                                                    context,
                                                    file,
                                                    "application/zip",
                                                    "Share TuitionDesk Backup"
                                                )
                                            }
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Share ZIP", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }

                                lastBackupMeta?.let { meta ->
                                    HorizontalDivider()
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = semantic.success)
                                        Column {
                                            Text(
                                                "Verified Backup Created",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = semantic.success
                                            )
                                            Text(
                                                "${meta.studentCount} students • ${meta.invoiceCount} invoices • ${meta.paymentCount} payments" +
                                                    if (meta.encrypted) " • AES-256 Encrypted" else "",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Quick Restore Shortcut Card (always visible above the fold on Backup tab)
                    item(key = "quick_restore_shortcut") {
                        TuitionCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("quick_restore_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.Restore, contentDescription = null, tint = semantic.warning)
                                    Text("Restore a Backup File", style = MaterialTheme.typography.titleMedium)
                                }
                                Text(
                                    "Already have a TuitionDesk .zip backup file? Choose a file from your device or restore a saved backup.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    FilledTonalButton(
                                        enabled = !isBusy && !isInspectingBackup,
                                        onClick = { launchBackupFilePicker() },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("pick_restore_file_btn")
                                    ) {
                                        Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Choose Backup File", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    if (localBackups.isNotEmpty()) {
                                        OutlinedButton(
                                            onClick = { selectedTab = 1 },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text("Saved (${localBackups.size})")
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // --- RESTORE TAB ---
                    item(key = "restore_picker_card") {
                        TuitionCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.Restore, contentDescription = null, tint = semantic.warning)
                                    Text("Restore From Backup File", style = MaterialTheme.typography.titleMedium)
                                }
                                Text(
                                    "Select a TuitionDesk .zip backup file from Downloads, Documents, WhatsApp, Google Drive, or SD Card. Integrity, checksum, and SQLite tables are verified before restoring.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(
                                    enabled = !isBusy && !isInspectingBackup,
                                    onClick = { launchBackupFilePicker() },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("pick_restore_file_btn")
                                ) {
                                    Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Choose Backup File (.zip)")
                                }

                                if (isInspectingBackup) {
                                    Text(
                                        "Inspecting backup file and verifying integrity...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }

                                restoreInspectError?.let { errorMsg ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(semantic.dangerContainer)
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = semantic.danger)
                                        Text(
                                            errorMsg,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = semantic.danger,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Selected Validated Backup Preview Card
                    val readyFile = candidateZipFile
                    val readyMeta = candidateMeta
                    if (readyFile != null && readyMeta != null && (!readyMeta.encrypted || restorePasswordInput.isNotEmpty())) {
                        item(key = "selected_backup_preview") {
                            TuitionCard(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Default.Shield, contentDescription = null, tint = semantic.success)
                                            Text("Verified Backup Ready", style = MaterialTheme.typography.titleSmall)
                                        }
                                        StatusPill(
                                            text = if (readyMeta.encrypted) "AES-256" else "Standard ZIP",
                                            contentColor = if (readyMeta.encrypted) MaterialTheme.colorScheme.primary else semantic.success,
                                            backgroundColor = if (readyMeta.encrypted) {
                                                MaterialTheme.colorScheme.primaryContainer
                                            } else {
                                                semantic.successContainer
                                            }
                                        )
                                    }

                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            candidateDisplayName.ifBlank { readyFile.name },
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            "Created ${readyMeta.createdAt} • ${(readyFile.length() / 1024L).coerceAtLeast(1L)} KB • DB v${readyMeta.databaseVersion}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        BackupMetricChip(
                                            label = "Students",
                                            value = readyMeta.studentCount.toString(),
                                            modifier = Modifier.weight(1f)
                                        )
                                        BackupMetricChip(
                                            label = "Invoices",
                                            value = readyMeta.invoiceCount.toString(),
                                            modifier = Modifier.weight(1f)
                                        )
                                        BackupMetricChip(
                                            label = "Payments",
                                            value = readyMeta.paymentCount.toString(),
                                            modifier = Modifier.weight(1f)
                                        )
                                    }

                                    Text(
                                        "An automatic safety backup of your current records will be saved before restoring.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Button(
                                            enabled = !isBusy,
                                            onClick = { showRestoreConfirm = true },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = semantic.danger,
                                                contentColor = Color.White
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("confirm_restore_btn")
                                        ) {
                                            Text("Restore Backup Now")
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                candidateZipFile = null
                                                candidateMeta = null
                                                candidateDisplayName = ""
                                                restorePasswordInput = ""
                                            },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text("Clear")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Restore Complete Success Banner
                    lastRestoredMeta?.let { restored ->
                        item(key = "restore_success_banner") {
                            TuitionCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(semantic.successContainer)
                                        .padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = semantic.success,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            "Backup Restored Successfully",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = semantic.success
                                        )
                                        Text(
                                            "${restored.studentCount} students • ${restored.invoiceCount} invoices • ${restored.paymentCount} payments restored. A safety backup of your previous data was saved below.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Saved On-Device & Safety Backups
                    item(key = "saved_backups_header") {
                        Text(
                            "Saved On-Device & Safety Backups (${localBackups.size})",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    if (localBackups.isEmpty()) {
                        item(key = "saved_backups_empty") {
                            TuitionCard(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text("No on-device backups saved yet", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "You can still restore any TuitionDesk .zip backup file from your device storage using the \"Choose Backup File (.zip)\" button above.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(localBackups, key = { it.file.absolutePath }, contentType = { "local_backup" }) { entry ->
                            LocalBackupCard(
                                entry = entry,
                                isBusy = isBusy || isInspectingBackup,
                                onRestore = { inspectLocalFileForRestore(entry.file, entry.file.name) },
                                onShare = {
                                    ReportExportService.shareFile(
                                        context,
                                        entry.file,
                                        "application/zip",
                                        "Share TuitionDesk Backup"
                                    )
                                },
                                onDelete = { fileToDelete = entry.file }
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
private fun BackupMetricChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
            .padding(vertical = 8.dp, horizontal = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun LocalBackupCard(
    entry: LocalBackupEntry,
    isBusy: Boolean,
    onRestore: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    val semantic = LocalSemanticColors.current
    TuitionCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        entry.file.name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "${entry.formattedModified} • ${entry.sizeKb} KB",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    enabled = !isBusy,
                    onClick = onDelete
                ) {
                    Icon(
                        Icons.Default.DeleteOutline,
                        contentDescription = "Delete backup ${entry.file.name}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (entry.isSafetyBackup || entry.summary != null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (entry.isSafetyBackup) {
                        StatusPill(
                            text = "Safety Backup",
                            contentColor = semantic.warning,
                            backgroundColor = semantic.warningContainer
                        )
                    }
                    entry.summary?.let { meta ->
                        if (meta.encrypted) {
                            StatusPill(
                                text = "Encrypted",
                                contentColor = MaterialTheme.colorScheme.primary,
                                backgroundColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        }
                        Text(
                            "${meta.studentCount} students • ${meta.paymentCount} payments",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    enabled = !isBusy,
                    onClick = onRestore,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("restore_local_backup_btn")
                ) {
                    Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Restore")
                }
                OutlinedButton(
                    enabled = !isBusy,
                    onClick = onShare,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share")
                }
            }
        }
    }
}
