package com.futureape.kanleme.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun AdaptiveCenter(
    modifier: Modifier = Modifier,
    maxWidth: Dp = 1180.dp,
    content: @Composable () -> Unit,
) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.widthIn(max = maxWidth).fillMaxWidth()) {
            content()
        }
    }
}

internal val PrimaryRailSpace = 92.dp

internal fun isTabletLayout(width: Dp, height: Dp): Boolean =
    width >= 600.dp && height >= 480.dp

// Only move the dock to the side in short windows where it competes with the photo.
internal fun usesNavigationRail(width: Dp, height: Dp): Boolean =
    width >= 840.dp && height >= 360.dp && height < 480.dp

@Composable
internal fun windowUsesTabletLayout(): Boolean {
    val window = LocalWindowInfo.current.containerSize
    return with(LocalDensity.current) { isTabletLayout(window.width.toDp(), window.height.toDp()) }
}

@Composable
internal fun windowUsesNavigationRail(): Boolean {
    val window = LocalWindowInfo.current.containerSize
    return with(LocalDensity.current) { usesNavigationRail(window.width.toDp(), window.height.toDp()) }
}

internal fun useSideControls(width: Dp, height: Dp): Boolean =
    width >= 560.dp && height < 420.dp

internal fun favoriteColumnOptions(contentWidth: Dp): Pair<Int, Int> {
    val dense = ((contentWidth + 10.dp) / 140.dp).toInt().coerceIn(3, 8)
    return (dense * 2 / 3) to dense
}

@Composable
fun AdaptiveWidthInfo(content: @Composable (isMediumOrExpanded: Boolean, isExpanded: Boolean) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        content(maxWidth >= 600.dp, maxWidth >= 840.dp)
    }
}
