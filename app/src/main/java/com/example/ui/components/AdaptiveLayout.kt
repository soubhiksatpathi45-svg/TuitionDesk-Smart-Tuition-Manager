package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Window-width breakpoint classes for TuitionDesk across:
 * - COMPACT: Handheld phones (< 600dp)
 * - MEDIUM: Portrait tablets, foldables unfolded, split-screen windows (600dp..839dp)
 * - EXPANDED: Landscape tablets, large foldables, small desktop windows (840dp..1039dp)
 * - DESKTOP: Android laptops, Chromebooks, Samsung DeX, large tablets (>= 1040dp)
 */
enum class ScreenSizeClass {
    COMPACT,
    MEDIUM,
    EXPANDED,
    DESKTOP
}

@Immutable
data class AdaptiveLayoutInfo(
    val sizeClass: ScreenSizeClass = ScreenSizeClass.COMPACT,
    val widthDp: Dp = 400.dp,
    val heightDp: Dp = 800.dp
) {
    val isCompact: Boolean get() = sizeClass == ScreenSizeClass.COMPACT
    val isMediumOrLarger: Boolean get() = sizeClass != ScreenSizeClass.COMPACT
    val isExpandedOrLarger: Boolean get() = sizeClass == ScreenSizeClass.EXPANDED || sizeClass == ScreenSizeClass.DESKTOP
    val isDesktop: Boolean get() = sizeClass == ScreenSizeClass.DESKTOP
    val isShortHeight: Boolean get() = heightDp < 480.dp
    val supportsSplitPane: Boolean get() = isExpandedOrLarger && !isShortHeight

    val horizontalPadding: Dp
        get() = when (sizeClass) {
            ScreenSizeClass.COMPACT -> 16.dp
            ScreenSizeClass.MEDIUM -> 20.dp
            ScreenSizeClass.EXPANDED, ScreenSizeClass.DESKTOP -> 24.dp
        }

    val listColumns: Int
        get() = when {
            widthDp >= 1040.dp -> 2
            widthDp >= 680.dp -> 2
            else -> 1
        }

    val formMaxWidth: Dp get() = 760.dp
    val contentMaxWidth: Dp get() = 1140.dp

    companion object {
        fun fromDimensions(widthDp: Dp, heightDp: Dp): AdaptiveLayoutInfo {
            val sizeClass = when {
                widthDp >= 1040.dp -> ScreenSizeClass.DESKTOP
                widthDp >= 840.dp -> ScreenSizeClass.EXPANDED
                widthDp >= 600.dp -> ScreenSizeClass.MEDIUM
                else -> ScreenSizeClass.COMPACT
            }
            return AdaptiveLayoutInfo(
                sizeClass = sizeClass,
                widthDp = widthDp,
                heightDp = heightDp
            )
        }
    }
}

val LocalAdaptiveLayoutInfo = compositionLocalOf { AdaptiveLayoutInfo() }

/**
 * Centers content gracefully on Tablets, Foldables, and Android Laptops so forms, cards,
 * and sheets never stretch awkwardly edge-to-edge while remaining full-width on phones.
 */
@Composable
fun AdaptiveScreenContainer(
    modifier: Modifier = Modifier,
    maxWidth: Dp = 1040.dp,
    applyCutoutPadding: Boolean = false,
    content: @Composable () -> Unit
) {
    val outerModifier = if (applyCutoutPadding) {
        modifier.fillMaxWidth().displayCutoutPadding()
    } else {
        modifier.fillMaxWidth()
    }
    Box(
        modifier = outerModifier,
        contentAlignment = Alignment.TopCenter
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = maxWidth)
        ) {
            content()
        }
    }
}

/**
 * Renders a row of 1 or 2 cards cleanly inside a LazyColumn without nested scrolling issues.
 */
@Composable
fun <T> AdaptivePairRow(
    items: List<T>,
    spacing: Dp = 12.dp,
    modifier: Modifier = Modifier,
    itemContent: @Composable (T) -> Unit
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(spacing),
        verticalAlignment = Alignment.Top
    ) {
        Box(modifier = Modifier.weight(1f)) {
            itemContent(items[0])
        }
        if (items.size > 1) {
            Box(modifier = Modifier.weight(1f)) {
                itemContent(items[1])
            }
        } else {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}
