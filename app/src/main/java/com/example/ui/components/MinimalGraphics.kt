package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.BrandAmberGlow
import com.example.ui.theme.BrandCyanBright

/**
 * Crisp tactile spring press-scale micro-interaction (YouTube / Material 3 cadence).
 */
fun Modifier.pressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.972f
): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "press_scale"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Subtle minimalist geometric corner arcs & micro-dot accent drawn behind cards.
 */
fun Modifier.minimalCardAccent(
    accentColor: Color,
    secondaryAccent: Color = BrandAmberGlow
): Modifier = this.drawBehind {
    val strokeW = 1.25.dp.toPx()
    val anchor = Offset(size.width * 0.96f, size.height * 0.14f)
    val r1 = size.minDimension * 0.42f
    val r2 = size.minDimension * 0.66f

    drawCircle(
        color = accentColor.copy(alpha = 0.10f),
        radius = r1,
        center = anchor,
        style = Stroke(width = strokeW)
    )
    drawCircle(
        color = secondaryAccent.copy(alpha = 0.07f),
        radius = r2,
        center = anchor,
        style = Stroke(width = strokeW)
    )
    // Minimal intersecting accent dot
    drawCircle(
        color = accentColor.copy(alpha = 0.24f),
        radius = 2.5.dp.toPx(),
        center = Offset(anchor.x - r1 * 0.72f, anchor.y + r1 * 0.68f)
    )
}

/**
 * Minimalist animated circular progress ring for attendance & collection ratios.
 */
@Composable
fun AnimatedProgressRing(
    progress: Float,
    accentColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    strokeWidth: Dp = 4.dp,
    centerLabel: String? = null
) {
    val clamped = progress.coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = clamped,
        animationSpec = tween(durationMillis = 620, easing = FastOutSlowInEasing),
        label = "ring_progress"
    )
    val trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.42f)

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            val topLeft = Offset(inset, inset)

            // Subtle track
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            // Animated sweep
            if (animatedProgress > 0.005f) {
                drawArc(
                    color = accentColor,
                    startAngle = -90f,
                    sweepAngle = animatedProgress * 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }
        if (centerLabel != null) {
            Text(
                text = centerLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

/**
 * Compact minimalist animated sparkline graphic for trend cards.
 */
@Composable
fun MinimalSparkline(
    values: List<Float>,
    lineColor: Color = BrandCyanBright,
    modifier: Modifier = Modifier
) {
    val reveal = remember { Animatable(0f) }
    LaunchedEffect(values) {
        reveal.snapTo(0f)
        reveal.animateTo(1f, animationSpec = tween(durationMillis = 580, easing = FastOutSlowInEasing))
    }

    Canvas(modifier = modifier) {
        if (values.size < 2) return@Canvas
        val maxV = values.maxOrNull()?.coerceAtLeast(1f) ?: 1f
        val minV = values.minOrNull() ?: 0f
        val range = (maxV - minV).coerceAtLeast(1f)
        val stepX = size.width / (values.size - 1).coerceAtLeast(1)
        val padY = 4.dp.toPx()
        val usableH = (size.height - padY * 2f).coerceAtLeast(4f)

        val coords = values.mapIndexed { idx, v ->
            val norm = if (maxV == minV && maxV > 0f) 0.55f else ((v - minV) / range).coerceIn(0f, 1f)
            Offset(idx * stepX, size.height - padY - norm * usableH * reveal.value)
        }

        val linePath = Path().apply {
            moveTo(coords.first().x, coords.first().y)
            for (i in 1 until coords.size) {
                val prev = coords[i - 1]
                val curr = coords[i]
                val midX = (prev.x + curr.x) / 2f
                cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
            }
        }

        val fillPath = Path().apply {
            addPath(linePath)
            lineTo(coords.last().x, size.height)
            lineTo(coords.first().x, size.height)
            close()
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.24f), Color.Transparent)
            )
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )
        // Terminal luminous node
        val tip = coords.last()
        drawCircle(color = lineColor.copy(alpha = 0.25f), radius = 5.dp.toPx(), center = tip)
        drawCircle(color = lineColor, radius = 2.6.dp.toPx(), center = tip)
    }
}

/**
 * Minimalist vector empty-state illustration: architectural concentric rings, subtle accent arcs,
 * floating geometric dots, and a crisp centered icon — adapts seamlessly to Dark & Light themes.
 */
@Composable
fun MinimalEmptyIllustration(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    accentColor: Color = MaterialTheme.colorScheme.primary
) {
    val secondaryAccent = BrandAmberGlow
    val containerTint = MaterialTheme.colorScheme.primaryContainer
    val outlineColor = MaterialTheme.colorScheme.outline

    val scale = remember { Animatable(0.88f) }
    val alpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        scale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }
    LaunchedEffect(Unit) {
        alpha.animateTo(1f, animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing))
    }

    Box(
        modifier = modifier
            .size(116.dp)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                this.alpha = alpha.value
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(116.dp)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val outerR = size.minDimension * 0.45f
            val midR = size.minDimension * 0.34f
            val innerR = size.minDimension * 0.24f

            // Outer minimalist broken architectural ring
            drawArc(
                color = outlineColor.copy(alpha = 0.55f),
                startAngle = -35f,
                sweepAngle = 210f,
                useCenter = false,
                topLeft = Offset(center.x - outerR, center.y - outerR),
                size = Size(outerR * 2f, outerR * 2f),
                style = Stroke(width = 1.25.dp.toPx(), cap = StrokeCap.Round)
            )
            drawArc(
                color = accentColor.copy(alpha = 0.42f),
                startAngle = 195f,
                sweepAngle = 105f,
                useCenter = false,
                topLeft = Offset(center.x - outerR, center.y - outerR),
                size = Size(outerR * 2f, outerR * 2f),
                style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
            )

            // Mid-ring accent
            drawCircle(
                color = accentColor.copy(alpha = 0.10f),
                radius = midR,
                center = center
            )
            drawArc(
                color = secondaryAccent.copy(alpha = 0.58f),
                startAngle = 22f,
                sweepAngle = 72f,
                useCenter = false,
                topLeft = Offset(center.x - midR, center.y - midR),
                size = Size(midR * 2f, midR * 2f),
                style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
            )

            // Crisp icon backing circle
            drawCircle(
                color = containerTint,
                radius = innerR,
                center = center
            )

            // Minimalist geometric floating dots & cross-hair line
            drawCircle(
                color = accentColor.copy(alpha = 0.72f),
                radius = 3.2.dp.toPx(),
                center = Offset(center.x - outerR * 0.80f, center.y - outerR * 0.56f)
            )
            drawCircle(
                color = secondaryAccent.copy(alpha = 0.82f),
                radius = 2.6.dp.toPx(),
                center = Offset(center.x + outerR * 0.84f, center.y + outerR * 0.48f)
            )
            drawCircle(
                color = outlineColor.copy(alpha = 0.65f),
                radius = 2.dp.toPx(),
                center = Offset(center.x + outerR * 0.72f, center.y - outerR * 0.72f)
            )
        }

        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(28.dp)
        )
    }
}
