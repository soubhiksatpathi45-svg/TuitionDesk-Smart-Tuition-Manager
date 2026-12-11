package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.entity.PaymentMethod
import com.example.data.repository.PaymentReceiptData
import com.example.services.BackupRestoreService
import com.example.services.PdfReceiptService
import com.example.ui.TuitionViewModel
import com.example.ui.components.AdaptiveScreenContainer
import com.example.ui.components.LocalAdaptiveLayoutInfo
import com.example.ui.components.StatusPill
import com.example.ui.components.SubScreenTopBar
import com.example.ui.components.TuitionCard
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.theme.PrimaryNavy
import com.example.utils.DateUtils
import com.example.utils.MoneyUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun ReceiptPreviewScreen(
    viewModel: TuitionViewModel,
    paymentId: Long,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val semantic = LocalSemanticColors.current
    val adaptive = LocalAdaptiveLayoutInfo.current
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    var receiptData by remember { mutableStateOf<PaymentReceiptData?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var showReverseDialog by remember { mutableStateOf(false) }
    var reverseReason by remember { mutableStateOf("") }
    var pendingPdfFile by remember { mutableStateOf<File?>(null) }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val file = pendingPdfFile
        if (uri != null && file != null) {
            scope.launch(Dispatchers.IO) {
                try {
                    BackupRestoreService.copyFileToUri(context, file, uri)
                    viewModel.showMessage("Receipt PDF saved successfully.")
                } catch (e: Exception) {
                    viewModel.showMessage("Could not save PDF: ${e.message}")
                }
            }
        }
    }

    LaunchedEffect(paymentId) {
        isLoading = true
        receiptData = viewModel.loadReceiptData(paymentId)
        isLoading = false
    }

    if (showReverseDialog && receiptData != null) {
        AlertDialog(
            onDismissRequest = { showReverseDialog = false },
            title = { Text("Reverse Payment?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Reversing ${receiptData!!.payment.receiptNumber} keeps an audit record and immediately restores the invoice remaining balance.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = reverseReason,
                        onValueChange = { reverseReason = it },
                        label = { Text("Reason for reversal *") },
                        placeholder = { Text("e.g. Entered wrong amount") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !isBusy && reverseReason.trim().isNotEmpty(),
                    onClick = {
                        if (!isBusy && reverseReason.trim().isNotEmpty()) {
                            showReverseDialog = false
                            viewModel.reversePayment(paymentId, reverseReason.trim()) {
                                scope.launch {
                                    receiptData = viewModel.loadReceiptData(paymentId)
                                }
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = semantic.danger, contentColor = Color.White)
                ) {
                    Text("Reverse Payment")
                }
            },
            dismissButton = {
                TextButton(onClick = { showReverseDialog = false }) { Text("Cancel") }
            }
        )
    }

    Scaffold(
        topBar = {
            SubScreenTopBar(
                title = "Payment Receipt",
                subtitle = receiptData?.payment?.receiptNumber,
                onBack = onBack
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        val data = receiptData
        if (data == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text("Receipt not found.")
            }
            return@Scaffold
        }

        val currency = data.settings.currencySymbol
        val dateFormat = data.settings.dateFormat

        AdaptiveScreenContainer(
            maxWidth = 720.dp,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = adaptive.horizontalPadding, vertical = 16.dp)
                .testTag("receipt_preview_screen"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Printable Receipt Visual Card
            TuitionCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Navy Header
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                            .background(PrimaryNavy)
                            .padding(18.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "TUITIONDESK",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                                StatusPill(
                                    text = if (data.payment.isReversed) "REVERSED" else "PAID",
                                    backgroundColor = if (data.payment.isReversed) semantic.danger else semantic.success,
                                    contentColor = Color.White
                                )
                            }
                            if (data.settings.centreName.isNotBlank()) {
                                Text(data.settings.centreName, style = MaterialTheme.typography.titleSmall, color = Color.White)
                            }
                            val teacherMeta = listOf(data.settings.teacherName, data.settings.phone)
                                .filter { it.isNotBlank() }
                                .joinToString(" • ")
                            if (teacherMeta.isNotBlank()) {
                                Text(teacherMeta, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.8f))
                            }
                            if (data.settings.address.isNotBlank()) {
                                Text(data.settings.address, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.72f))
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ReceiptRow("Receipt Number", data.payment.receiptNumber, boldValue = true)
                        ReceiptRow("Payment Date", DateUtils.formatDisplayDate(data.payment.paymentDate, dateFormat))
                        ReceiptRow("Payment Method", PaymentMethod.fromCode(data.payment.paymentMethod).label)
                        HorizontalDivider()

                        ReceiptRow("Student", data.payment.studentName, boldValue = true)
                        if (data.payment.studentClass.isNotBlank()) {
                            ReceiptRow("Class / Grade", data.payment.studentClass)
                        }
                        if (data.payment.guardianName.isNotBlank()) {
                            ReceiptRow("Guardian", data.payment.guardianName)
                        }
                        if (data.payment.studentPhone.isNotBlank()) {
                            ReceiptRow("Phone", data.payment.studentPhone)
                        }
                        HorizontalDivider()

                        Text("Allocated Fee Month(s)", style = MaterialTheme.typography.labelLarge)
                        data.allocations.forEach { alloc ->
                            ReceiptRow(
                                DateUtils.monthYearLabel(alloc.feeMonth, alloc.feeYear),
                                MoneyUtils.formatPaise(alloc.allocatedAmountPaise, currency, true)
                            )
                        }
                        HorizontalDivider()

                        ReceiptRow(
                            "Previous Outstanding",
                            MoneyUtils.formatPaise(data.payment.previousOutstandingPaise, currency, true)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Amount Paid", style = MaterialTheme.typography.titleMedium)
                            Text(
                                MoneyUtils.formatPaise(data.payment.amountPaise, currency, true),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (data.payment.isReversed) semantic.danger else semantic.success
                            )
                        }
                        ReceiptRow(
                            "Remaining Balance",
                            MoneyUtils.formatPaise(data.payment.remainingOutstandingPaise, currency, true),
                            boldValue = true
                        )

                        if (data.payment.note.isNotBlank()) {
                            HorizontalDivider()
                            ReceiptRow("Note", data.payment.note)
                        }
                        if (data.payment.isReversed && !data.payment.reversalReason.isNullOrBlank()) {
                            HorizontalDivider()
                            Text(
                                "Reversed: ${data.payment.reversalReason}",
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.danger
                            )
                        }

                        HorizontalDivider()
                        Text(
                            text = "Thank you for your payment.",
                            style = MaterialTheme.typography.titleSmall,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp)
                        )
                    }
                }
            }

            // PDF Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        scope.launch {
                            val file = withContext(Dispatchers.IO) {
                                PdfReceiptService.generateReceiptPdf(context, data)
                            }
                            PdfReceiptService.sharePdfFile(context, file, "Share ${data.payment.receiptNumber}")
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("share_receipt_pdf_btn")
                ) {
                    Icon(Icons.Default.Share, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share PDF")
                }
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            val file = withContext(Dispatchers.IO) {
                                PdfReceiptService.generateReceiptPdf(context, data)
                            }
                            pendingPdfFile = file
                            savePdfLauncher.launch(file.name)
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("save_receipt_pdf_btn")
                ) {
                    Icon(Icons.Default.Download, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save PDF")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            val file = withContext(Dispatchers.IO) {
                                PdfReceiptService.generateReceiptPdf(context, data)
                            }
                            PdfReceiptService.printPdfFile(context, file, "TuitionDesk_${data.payment.receiptNumber}")
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.Print, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Print Receipt")
                }

                if (!data.payment.isReversed) {
                    OutlinedButton(
                        enabled = !isBusy,
                        onClick = { showReverseDialog = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.danger),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("reverse_payment_btn")
                    ) {
                        Icon(Icons.Default.Undo, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reverse")
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun ReceiptRow(label: String, value: String, boldValue: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = if (boldValue) {
                MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
            } else {
                MaterialTheme.typography.bodyMedium
            }
        )
    }
}
