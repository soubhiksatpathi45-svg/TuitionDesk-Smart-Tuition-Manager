package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.entity.AttendanceStatus
import com.example.data.entity.InvoiceStatus
import com.example.ui.theme.BrandAmberGlow
import com.example.ui.theme.LocalSemanticColors
import com.example.utils.MoneyUtils

@Composable
fun TuitionCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    content: @Composable () -> Unit
) {
    val semantic = LocalSemanticColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val borderColor by animateColorAsState(
        targetValue = if (onClick != null && isHovered) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.58f)
        } else {
            semantic.cardBorder
        },
        animationSpec = tween(durationMillis = 140),
        label = "tuition_card_hover_border"
    )
    val cardModifier = if (onClick != null) {
        modifier
            .pressScale(interactionSource)
            .clip(RoundedCornerShape(16.dp))
            .pointerHoverIcon(PointerIcon.Hand)
            .hoverable(interactionSource = interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick
            )
    } else {
        modifier
    }
    Card(
        modifier = cardModifier.animateContentSize(
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        ),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (onClick != null && isHovered) 3.dp else 1.dp
        ),
        border = BorderStroke(1.dp, borderColor)
    ) {
        content()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubScreenTopBar(
    title: String,
    onBack: () -> Unit,
    subtitle: String? = null,
    actions: @Composable () -> Unit = {}
) {
    TopAppBar(
        title = {
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        navigationIcon = {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("top_bar_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Navigate back"
                )
            }
        },
        actions = { actions() },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface
        )
    )
}

@Composable
fun StatusPill(
    text: String,
    backgroundColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = backgroundColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(50)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            maxLines = 1
        )
    }
}

@Composable
fun InvoiceStatusBadge(status: InvoiceStatus) {
    val semantic = LocalSemanticColors.current
    when (status) {
        InvoiceStatus.PAID -> StatusPill("PAID", semantic.successContainer, semantic.success)
        InvoiceStatus.PARTIAL -> StatusPill("PARTIAL", semantic.warningContainer, semantic.warning)
        InvoiceStatus.UNPAID -> StatusPill("UNPAID", semantic.dangerContainer, semantic.danger)
    }
}

@Composable
fun AttendanceStatusBadge(status: AttendanceStatus) {
    val semantic = LocalSemanticColors.current
    when (status) {
        AttendanceStatus.PRESENT -> StatusPill("Present", semantic.successContainer, semantic.success)
        AttendanceStatus.ABSENT -> StatusPill("Absent", semantic.dangerContainer, semantic.danger)
        AttendanceStatus.EXCUSED -> StatusPill("Excused", semantic.warningContainer, semantic.warning)
        AttendanceStatus.HOLIDAY -> StatusPill(
            "Holiday",
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (actionLabel != null && onActionClick != null) {
            TextButton(onClick = onActionClick) {
                Text(actionLabel, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    TuitionCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            MinimalEmptyIllustration(
                icon = icon,
                accentColor = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(16.dp))
                Button(onClick = onAction) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
fun ConfirmActionDialog(
    title: String,
    message: String,
    confirmLabel: String = "Confirm",
    isDestructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = LocalSemanticColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = { Text(message, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = if (isDestructive) {
                    ButtonDefaults.buttonColors(containerColor = semantic.danger, contentColor = Color.White)
                } else {
                    ButtonDefaults.buttonColors()
                }
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Immutable
data class BarChartPoint(
    val label: String,
    val valuePaise: Long,
    val secondaryValuePaise: Long = 0L
)

@Composable
fun MonthlyBarChart(
    points: List<BarChartPoint>,
    currencySymbol: String,
    primaryColor: Color = MaterialTheme.colorScheme.primary,
    secondaryColor: Color? = null,
    primaryLegend: String = "Collected",
    secondaryLegend: String? = null,
    showSparkline: Boolean = secondaryColor == null,
    modifier: Modifier = Modifier
) {
    val maxVal = points.maxOfOrNull { maxOf(it.valuePaise, it.secondaryValuePaise) }?.coerceAtLeast(100L) ?: 100L
    val outlineColor = MaterialTheme.colorScheme.outline
    val surfaceColor = MaterialTheme.colorScheme.surface
    val animProgress = remember { Animatable(0f) }

    LaunchedEffect(points) {
        animProgress.snapTo(0f)
        animProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 560, easing = FastOutSlowInEasing)
        )
    }

    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f) }

    Column(modifier = modifier.fillMaxWidth()) {
        if (secondaryColor != null && secondaryLegend != null) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(bottom = 10.dp)
            ) {
                LegendDot(primaryColor, primaryLegend)
                LegendDot(secondaryColor, secondaryLegend)
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(172.dp)
        ) {
            val chartHeight = size.height - 16f
            val count = points.size.coerceAtLeast(1)
            val slotWidth = size.width / count
            val factor = animProgress.value

            // 3 subtle minimalist dashed horizontal gridlines
            for (i in 0..2) {
                val y = chartHeight * (i / 2f)
                drawLine(
                    color = outlineColor.copy(alpha = 0.55f),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.25f,
                    pathEffect = if (i < 2) dashEffect else null
                )
            }

            val sparkNodes = mutableListOf<Offset>()
            val barBrush = Brush.verticalGradient(
                colors = listOf(primaryColor, primaryColor.copy(alpha = 0.62f))
            )

            points.forEachIndexed { idx, pt ->
                val centerX = slotWidth * idx + slotWidth / 2f
                if (secondaryColor != null) {
                    val barW = (slotWidth * 0.28f).coerceIn(10f, 32f)
                    val gap = 4f
                    val h1 = ((pt.valuePaise.toFloat() / maxVal.toFloat()) * (chartHeight - 14f) * factor).coerceAtLeast(4f)
                    val h2 = ((pt.secondaryValuePaise.toFloat() / maxVal.toFloat()) * (chartHeight - 14f) * factor).coerceAtLeast(4f)
                    drawRoundRect(
                        color = primaryColor,
                        topLeft = Offset(centerX - barW - gap / 2f, chartHeight - h1),
                        size = Size(barW, h1),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                    drawRoundRect(
                        color = secondaryColor,
                        topLeft = Offset(centerX + gap / 2f, chartHeight - h2),
                        size = Size(barW, h2),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                } else {
                    val barW = (slotWidth * 0.44f).coerceIn(14f, 40f)
                    val rawH = (pt.valuePaise.toFloat() / maxVal.toFloat()) * (chartHeight - 18f) * factor
                    val h = rawH.coerceAtLeast(4f)
                    val topY = chartHeight - h
                    if (pt.valuePaise > 0L) {
                        drawRoundRect(
                            brush = barBrush,
                            topLeft = Offset(centerX - barW / 2f, topY),
                            size = Size(barW, h),
                            cornerRadius = CornerRadius(8f, 8f)
                        )
                    } else {
                        drawRoundRect(
                            color = outlineColor.copy(alpha = 0.45f),
                            topLeft = Offset(centerX - barW / 2f, topY),
                            size = Size(barW, h),
                            cornerRadius = CornerRadius(8f, 8f)
                        )
                    }
                    sparkNodes.add(Offset(centerX, (topY - 6f).coerceAtLeast(6f)))
                }
            }

            // Minimalist smooth trend sparkline overlay connecting monthly peaks
            if (showSparkline && sparkNodes.size >= 2 && points.any { it.valuePaise > 0L }) {
                val path = Path().apply {
                    moveTo(sparkNodes.first().x, sparkNodes.first().y)
                    for (i in 1 until sparkNodes.size) {
                        val prev = sparkNodes[i - 1]
                        val curr = sparkNodes[i]
                        val midX = (prev.x + curr.x) / 2f
                        cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                    }
                }
                drawPath(
                    path = path,
                    color = BrandAmberGlow.copy(alpha = 0.88f * factor),
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                )
                sparkNodes.forEach { node ->
                    drawCircle(color = surfaceColor, radius = 4.dp.toPx(), center = node)
                    drawCircle(
                        color = BrandAmberGlow.copy(alpha = factor),
                        radius = 2.5.dp.toPx(),
                        center = node
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            points.forEach { pt ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = pt.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Text(
                        text = MoneyUtils.formatPaiseCompact(pt.valuePaise, currencySymbol),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun StudentAvatar(
    name: String,
    isActive: Boolean = true,
    modifier: Modifier = Modifier
) {
    val initials = remember(name) {
        val sb = StringBuilder(2)
        var inWord = false
        for (ch in name) {
            if (ch.isWhitespace()) {
                inWord = false
            } else if (!inWord) {
                sb.append(ch.uppercaseChar())
                inWord = true
                if (sb.length == 2) break
            }
        }
        if (sb.isEmpty()) "?" else sb.toString()
    }

    Box(
        modifier = modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(
                if (isActive) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initials,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
