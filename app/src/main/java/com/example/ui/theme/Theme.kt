package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

data class SemanticColors(
    val navy: Color,
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val subtleText: Color,
    val cardBorder: Color
)

val LocalSemanticColors = staticCompositionLocalOf {
    SemanticColors(
        navy = BrandLogoSlate,
        success = SuccessGreenDark,
        successContainer = Color(0xFF133326),
        warning = WarningAmberDark,
        warningContainer = Color(0xFF3A2A14),
        danger = DangerRedDark,
        dangerContainer = Color(0xFF3B1920),
        subtleText = SecondaryTextDark,
        cardBorder = DarkOutline
    )
}

private val LightColors = lightColorScheme(
    primary = PrimaryBlue,
    onPrimary = Color.White,
    primaryContainer = PrimaryBlueSoft,
    onPrimaryContainer = PrimaryNavy,
    secondary = PrimaryNavy,
    onSecondary = Color.White,
    secondaryContainer = LightSurfaceVariant,
    onSecondaryContainer = PrimaryNavy,
    tertiary = SuccessGreen,
    onTertiary = Color.White,
    background = LightBackground,
    onBackground = PrimaryTextLight,
    surface = LightSurface,
    onSurface = PrimaryTextLight,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = SecondaryTextLight,
    outline = LightOutline,
    outlineVariant = LightOutline,
    error = DangerRed,
    onError = Color.White,
    errorContainer = DangerRedSoft,
    onErrorContainer = DangerRed
)

private val DarkColors = darkColorScheme(
    primary = PrimaryBlueDark,
    onPrimary = Color(0xFF0A1926),
    primaryContainer = PrimaryBlueContainerDark,
    onPrimaryContainer = Color(0xFFE0F2FE),
    secondary = BrandAmberGlow,
    onSecondary = Color(0xFF1F1605),
    secondaryContainer = DarkSurfaceVariant,
    onSecondaryContainer = PrimaryTextDark,
    tertiary = SuccessGreenDark,
    onTertiary = Color(0xFF0A2014),
    background = DarkBackground,
    onBackground = PrimaryTextDark,
    surface = DarkSurface,
    onSurface = PrimaryTextDark,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = SecondaryTextDark,
    outline = DarkOutline,
    outlineVariant = DarkOutline,
    error = DangerRedDark,
    onError = Color(0xFF2B0B0E),
    errorContainer = Color(0xFF3B1920),
    onErrorContainer = Color(0xFFFECACA)
)

val TuitionShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun TuitionDeskTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val targetScheme = if (darkTheme) DarkColors else LightColors
    val colorSpec = tween<Color>(durationMillis = 260, easing = FastOutSlowInEasing)

    // Smooth crossfade on primary structural surfaces when toggling Dark/Light theme
    val animatedBackground by animateColorAsState(targetScheme.background, colorSpec, label = "bg_color")
    val animatedSurface by animateColorAsState(targetScheme.surface, colorSpec, label = "surface_color")
    val animatedSurfaceVariant by animateColorAsState(targetScheme.surfaceVariant, colorSpec, label = "surface_var_color")
    val animatedOnBackground by animateColorAsState(targetScheme.onBackground, colorSpec, label = "on_bg_color")
    val animatedOnSurface by animateColorAsState(targetScheme.onSurface, colorSpec, label = "on_surface_color")
    val animatedOutline by animateColorAsState(targetScheme.outline, colorSpec, label = "outline_color")

    val colorScheme = targetScheme.copy(
        background = animatedBackground,
        surface = animatedSurface,
        surfaceVariant = animatedSurfaceVariant,
        onBackground = animatedOnBackground,
        onSurface = animatedOnSurface,
        outline = animatedOutline,
        outlineVariant = animatedOutline
    )

    val semanticColors = if (darkTheme) {
        SemanticColors(
            navy = BrandLogoSlate,
            success = SuccessGreenDark,
            successContainer = Color(0xFF133326),
            warning = WarningAmberDark,
            warningContainer = Color(0xFF3A2A14),
            danger = DangerRedDark,
            dangerContainer = Color(0xFF3B1920),
            subtleText = SecondaryTextDark,
            cardBorder = animatedOutline
        )
    } else {
        SemanticColors(
            navy = PrimaryNavy,
            success = SuccessGreen,
            successContainer = SuccessGreenSoft,
            warning = WarningAmber,
            warningContainer = WarningAmberSoft,
            danger = DangerRed,
            dangerContainer = DangerRedSoft,
            subtleText = SecondaryTextLight,
            cardBorder = animatedOutline
        )
    }

    CompositionLocalProvider(LocalSemanticColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = TuitionTypography,
            shapes = TuitionShapes,
            content = content
        )
    }
}
