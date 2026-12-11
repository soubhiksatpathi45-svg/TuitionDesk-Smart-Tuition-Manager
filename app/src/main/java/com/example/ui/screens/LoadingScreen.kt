package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.BrandAmberGlow
import com.example.ui.theme.BrandBlueDeep
import com.example.ui.theme.BrandCyanBright
import com.example.ui.theme.BrandLogoSlate
import com.example.ui.theme.BrandOrangeWarm
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * YouTube-inspired minimal launch loading screen for TuitionDesk.
 * Features a full-bleed dark slate stage matching the finalized TuitionDesk logo,
 * a signature sweeping top progress bar, crisp spring brand pop-in, minimal progress track,
 * and clean bottom wordmark placement.
 */
@Composable
fun LoadingScreen(
    onFinished: () -> Unit
) {
    val logoScale = remember { Animatable(0.84f) }
    val logoAlpha = remember { Animatable(0f) }
    val taglineAlpha = remember { Animatable(0f) }
    val taglineOffsetY = remember { Animatable(12f) }
    val progress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        // Stage 1: Crisp YouTube-style logo pop-in + fast initial progress surge
        launch {
            logoAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing)
            )
        }
        launch {
            logoScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
        launch {
            delay(180)
            launch {
                taglineAlpha.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing)
                )
            }
            taglineOffsetY.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing)
            )
        }

        // Signature YouTube 3-step loading bar cadence: fast surge -> steady glide -> snap to 100%
        progress.animateTo(
            targetValue = 0.74f,
            animationSpec = tween(durationMillis = 620, easing = FastOutSlowInEasing)
        )
        progress.animateTo(
            targetValue = 0.90f,
            animationSpec = tween(durationMillis = 260, easing = LinearEasing)
        )
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)
        )
        delay(110)
        onFinished()
    }

    val barBrush = remember {
        Brush.horizontalGradient(
            colors = listOf(
                BrandCyanBright,
                BrandBlueDeep,
                BrandOrangeWarm,
                BrandAmberGlow
            )
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BrandLogoSlate)
            .testTag("loading_screen")
    ) {
        // Signature YouTube-style thin sweeping progress bar pinned neatly below status bar
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(3.dp)
                .align(Alignment.TopCenter)
        ) {
            drawRect(
                color = Color.White.copy(alpha = 0.08f),
                size = size
            )
            val fillWidth = (size.width * progress.value).coerceIn(0f, size.width)
            if (fillWidth > 0f) {
                drawRect(
                    brush = barBrush,
                    size = Size(fillWidth, size.height)
                )
                // Crisp luminous leading edge
                drawCircle(
                    color = BrandAmberGlow.copy(alpha = 0.85f),
                    radius = size.height * 1.15f,
                    center = Offset(fillWidth, size.height / 2f)
                )
            }
        }

        // Centered iconic logo + minimal progress track + subtle tagline
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.tuitiondesk_brand_logo),
                contentDescription = stringResource(id = R.string.app_name),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth(0.76f)
                    .widthIn(min = 180.dp, max = 300.dp)
                    .heightIn(max = 150.dp)
                    .graphicsLayer {
                        scaleX = logoScale.value
                        scaleY = logoScale.value
                        alpha = logoAlpha.value
                    }
            )

            Spacer(modifier = Modifier.height(22.dp))

            // Minimal centered YouTube-style progress pill
            Canvas(
                modifier = Modifier
                    .width(140.dp)
                    .height(3.5.dp)
                    .clip(RoundedCornerShape(50))
                    .graphicsLayer { alpha = taglineAlpha.value }
            ) {
                val radius = CornerRadius(size.height / 2f, size.height / 2f)
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.14f),
                    cornerRadius = radius,
                    size = size
                )
                val fillW = (size.width * progress.value).coerceIn(0f, size.width)
                if (fillW > 0f) {
                    drawRoundRect(
                        brush = barBrush,
                        cornerRadius = radius,
                        size = Size(fillW, size.height)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = stringResource(id = R.string.app_tagline),
                style = MaterialTheme.typography.bodySmall.copy(
                    letterSpacing = 0.7.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = Color.White.copy(alpha = 0.68f),
                textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer {
                    alpha = taglineAlpha.value
                    translationY = taglineOffsetY.value
                }
            )
        }

        // Clean YouTube/Google-style bottom attribution wordmark above system navigation bar
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 28.dp)
                .graphicsLayer { alpha = taglineAlpha.value },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "TUITIONDESK",
                style = MaterialTheme.typography.labelSmall.copy(
                    letterSpacing = 2.6.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = Color.White.copy(alpha = 0.42f)
            )
        }
    }
}

/**
 * Sleek YouTube-inspired indeterminate top loading bar for in-app busy operations.
 */
@Composable
fun YouTubeTopProgressBar(
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "yt_top_progress")
    val headFraction by infiniteTransition.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1150, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "yt_bar_head"
    )

    val barBrush = remember {
        Brush.horizontalGradient(
            colors = listOf(
                BrandCyanBright,
                BrandBlueDeep,
                BrandOrangeWarm,
                BrandAmberGlow
            )
        )
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(3.dp)
    ) {
        drawRect(color = BrandBlueDeep.copy(alpha = 0.14f), size = size)
        val segmentWidth = size.width * 0.38f
        val startX = (size.width * headFraction) - segmentWidth / 2f
        val clampedStart = startX.coerceIn(0f, size.width)
        val clampedEnd = (startX + segmentWidth).coerceIn(0f, size.width)
        val drawW = (clampedEnd - clampedStart).coerceAtLeast(0f)
        if (drawW > 0f) {
            drawRect(
                brush = barBrush,
                topLeft = Offset(clampedStart, 0f),
                size = Size(drawW, size.height)
            )
        }
    }
}
