package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Class
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.TuitionDeskDatabase
import com.example.ui.SubRoute
import com.example.ui.TuitionViewModel
import com.example.ui.components.AdaptivePairRow
import com.example.ui.components.AdaptiveScreenContainer
import com.example.ui.components.LocalAdaptiveLayoutInfo
import com.example.ui.components.StatusPill
import com.example.ui.components.SubScreenTopBar
import com.example.ui.components.TuitionCard
import com.example.ui.theme.BrandLogoSlate
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.theme.PrimaryNavy

private data class MoreMenuEntry(
    val icon: ImageVector,
    val accent: Color,
    val title: String,
    val subtitle: String,
    val testTag: String,
    val destination: SubRoute
)

@Composable
fun MoreScreen(
    viewModel: TuitionViewModel,
    contentPadding: PaddingValues = PaddingValues(0.dp)
) {
    val students by viewModel.allStudents.collectAsStateWithLifecycle()
    val batches by viewModel.allBatches.collectAsStateWithLifecycle()
    val invoices by viewModel.allInvoices.collectAsStateWithLifecycle()
    val payments by viewModel.allPayments.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val semantic = LocalSemanticColors.current
    val adaptive = LocalAdaptiveLayoutInfo.current

    val dueStudentCount = remember(invoices) {
        invoices
            .asSequence()
            .filter { it.remainingBalancePaise > 0L }
            .map { it.studentId }
            .distinct()
            .count()
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val menuEntries = remember(dueStudentCount, primaryColor, secondaryColor, semantic) {
        listOf(
            MoreMenuEntry(
                icon = Icons.AutoMirrored.Filled.Send,
                accent = semantic.success,
                title = "Student Fee Reminders",
                subtitle = if (dueStudentCount > 0) {
                    "$dueStudentCount students with pending dues • WhatsApp & SMS"
                } else {
                    "Send custom WhatsApp & SMS due reminders to students"
                },
                testTag = "more_fee_reminders",
                destination = SubRoute.FeeReminders
            ),
            MoreMenuEntry(
                icon = Icons.Default.Class,
                accent = primaryColor,
                title = "Batches",
                subtitle = "Create batches, manage schedules & student lists",
                testTag = "more_batches",
                destination = SubRoute.Batches
            ),
            MoreMenuEntry(
                icon = Icons.Default.Assessment,
                accent = semantic.success,
                title = "Reports & Analytics",
                subtitle = "Fee, attendance, expense reports • Export PDF & CSV",
                testTag = "more_reports",
                destination = SubRoute.Reports
            ),
            MoreMenuEntry(
                icon = Icons.Default.AccountBalanceWallet,
                accent = semantic.warning,
                title = "Expenses",
                subtitle = "Track tuition expenses & real cash net income",
                testTag = "more_expenses",
                destination = SubRoute.Expenses
            ),
            MoreMenuEntry(
                icon = Icons.Default.Backup,
                accent = primaryColor,
                title = "Backup & Restore",
                subtitle = "Manual ZIP backup, optional encryption & safe restore",
                testTag = "more_backup",
                destination = SubRoute.BackupRestore
            ),
            MoreMenuEntry(
                icon = Icons.Default.Settings,
                accent = secondaryColor,
                title = "Settings",
                subtitle = "Teacher profile, theme, reminders & PIN security",
                testTag = "more_settings",
                destination = SubRoute.Settings
            ),
            MoreMenuEntry(
                icon = Icons.Default.Info,
                accent = semantic.subtleText,
                title = "About TuitionDesk",
                subtitle = "Version 1.0.0 • Offline privacy guarantee",
                testTag = "more_about",
                destination = SubRoute.About
            )
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("more_screen"),
        contentPadding = PaddingValues(
            start = adaptive.horizontalPadding,
            end = adaptive.horizontalPadding,
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("More", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Batches, analytics, expenses, offline backups & preferences",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            TuitionCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Students", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${students.size}", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Batches", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${batches.size}", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Receipts", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${payments.size}", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                    }
                }
            }
        }

        if (adaptive.widthDp >= 640.dp) {
            menuEntries.chunked(2).forEach { pair ->
                item {
                    AdaptivePairRow(items = pair, spacing = 12.dp) { entry ->
                        MoreMenuItem(
                            icon = entry.icon,
                            accent = entry.accent,
                            title = entry.title,
                            subtitle = entry.subtitle,
                            testTag = entry.testTag,
                            onClick = { viewModel.navigateTo(entry.destination) }
                        )
                    }
                }
            }
        } else {
            menuEntries.forEach { entry ->
                item {
                    MoreMenuItem(
                        icon = entry.icon,
                        accent = entry.accent,
                        title = entry.title,
                        subtitle = entry.subtitle,
                        testTag = entry.testTag,
                        onClick = { viewModel.navigateTo(entry.destination) }
                    )
                }
            }
        }

        if (settings.pinEnabled) {
            item {
                TuitionCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = semantic.success)
                        Text(
                            "App PIN Protection is enabled (auto-lock after ${settings.autoLockMinutes} min).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MoreMenuItem(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit
) {
    TuitionCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun AboutScreen(onBack: () -> Unit) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val adaptive = LocalAdaptiveLayoutInfo.current

    Scaffold(
        topBar = { SubScreenTopBar(title = "About TuitionDesk", onBack = onBack) },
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
                    .testTag("about_screen"),
                contentPadding = PaddingValues(horizontal = adaptive.horizontalPadding, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(BrandLogoSlate)
                            .padding(horizontal = 20.dp, vertical = 22.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.tuitiondesk_brand_logo),
                                contentDescription = stringResource(R.string.app_name),
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth(0.86f)
                                    .height(72.dp)
                            )
                            Text(
                                text = stringResource(R.string.app_tagline),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                            Text(
                                text = "Version 1.0.0  •  SQLite Schema v${TuitionDeskDatabase.DATABASE_VERSION}",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFF59E0B)
                            )
                        }
                    }
                }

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
                                Icon(
                                    Icons.Default.VerifiedUser,
                                    contentDescription = null,
                                    tint = LocalSemanticColors.current.success
                                )
                                Text(
                                    stringResource(R.string.privacy_notice_title),
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                            Text(
                                stringResource(R.string.privacy_notice_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            HorizontalDivider()
                            Text("Built For", style = MaterialTheme.typography.labelLarge)
                            Text(
                                "Individual private tuition teachers across India managing batches, monthly tuition fees in Indian Rupees (₹), printable PDF receipts, attendance, expenses, and local ZIP backups completely offline.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                item {
                    val semantic = LocalSemanticColors.current
                    val developerEmail = "soubhiksatpathi45@gmail.com"
                    val developerInstagramHandle = "@soubhik_satpathi_official"
                    val developerInstagramUrl = "https://www.instagram.com/soubhik_satpathi_official"

                    TuitionCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("developer_info_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Default.Code,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Developer Information",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(CircleShape)
                                        .background(PrimaryNavy),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "SS",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "Soubhik Satpathi",
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    StatusPill(
                                        text = "Independent Android Developer",
                                        backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            Text(
                                text = "TuitionDesk is independently designed, engineered, and maintained by Soubhik Satpathi. Built with a focus on speed, accurate fee accounting, and complete offline privacy, it helps private educators organize their classes with confidence — free from subscriptions or cloud dependency.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            HorizontalDivider(color = semantic.cardBorder)

                            Text(
                                text = "Connect & Support",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .pointerHoverIcon(PointerIcon.Hand)
                                    .clickable {
                                        try {
                                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(developerInstagramUrl))
                                            context.startActivity(intent)
                                        } catch (_: Exception) {
                                            Toast.makeText(context, "Unable to open Instagram link", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                    .testTag("developer_instagram_row"),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                border = BorderStroke(1.dp, semantic.cardBorder)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Default.AlternateEmail,
                                            contentDescription = "Instagram",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Instagram",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = developerInstagramHandle,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(
                                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = "Open Instagram profile",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .pointerHoverIcon(PointerIcon.Hand)
                                    .clickable {
                                        try {
                                            val intent = Intent(
                                                Intent.ACTION_SENDTO,
                                                Uri.parse("mailto:$developerEmail")
                                            ).apply {
                                                putExtra(Intent.EXTRA_SUBJECT, "TuitionDesk Feedback & Support")
                                            }
                                            context.startActivity(intent)
                                        } catch (_: Exception) {
                                            Toast.makeText(context, "No email app found on this device", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                    .testTag("developer_email_row"),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                border = BorderStroke(1.dp, semantic.cardBorder)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Default.Email,
                                            contentDescription = "Email",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Email",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = developerEmail,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                            clipboard?.setPrimaryClip(
                                                ClipData.newPlainText("Developer Email", developerEmail)
                                            )
                                            Toast.makeText(context, "Email copied to clipboard", Toast.LENGTH_SHORT).show()
                                        },
                                        modifier = Modifier.testTag("copy_developer_email_btn")
                                    ) {
                                        Icon(
                                            Icons.Default.ContentCopy,
                                            contentDescription = "Copy email address",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }

                            Text(
                                text = "Have feedback, feature suggestions, or support questions? Feel free to reach out anytime via Instagram or Email.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            HorizontalDivider(color = semantic.cardBorder)

                            Text(
                                text = "No mandatory login • No cloud lock-in • No subscription • Zero third-party analytics.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
