package com.futureape.kanleme.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

@Composable
fun LiquidBackground(
    modifier: Modifier = Modifier,
    backgroundColor: Color? = null,
    content: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val oledDark = scheme.background.luminance() < 0.03f
    val resolvedBackground = backgroundColor ?: if (oledDark) Color.Black else scheme.background
    CompositionLocalProvider(LocalContentColor provides scheme.onBackground) {
        Box(modifier = modifier.background(resolvedBackground)) {
            content()
        }
    }
}

@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(28.dp),
    tonalAlpha: Float = 0.70f,
    content: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val oledDark = scheme.background.luminance() < 0.03f
    val containerColor = if (oledDark) {
        Color(0xFF090909).copy(alpha = 0.94f)
    } else {
        scheme.surface.copy(alpha = tonalAlpha.coerceIn(0.58f, 0.96f))
    }
    val borderColor = if (oledDark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.82f)
    val outlineColor = if (oledDark) Color.White.copy(alpha = 0.08f) else scheme.outline.copy(alpha = 0.20f)
    Surface(
        modifier = modifier
            .shadow(if (oledDark) 0.dp else 14.dp, shape, clip = false, ambientColor = Color.Black.copy(alpha = if (oledDark) 0.00f else 0.045f), spotColor = Color.Black.copy(alpha = if (oledDark) 0.00f else 0.035f))
            .clip(shape)
            .background(containerColor, shape)
            .border(BorderStroke(1.dp, borderColor), shape)
            .border(BorderStroke(0.5.dp, outlineColor), shape),
        color = Color.Transparent,
        contentColor = scheme.onSurface,
        shape = shape,
    ) { content() }
}

@Composable
fun MetricPill(label: String, value: String, modifier: Modifier = Modifier) {
    GlassSurface(modifier = modifier, shape = RoundedCornerShape(22.dp), tonalAlpha = 0.62f) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(value, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun FloatingGlassNav(
    selectedIndex: Int,
    items: List<Pair<String, ImageVector>>,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tablet: Boolean = false,
) {
    val itemBounds = remember(items.size) { mutableStateMapOf<Int, Rect>() }
    Surface(
        modifier = modifier
            .shadow(24.dp, RoundedCornerShape(999.dp), ambientColor = Color.Black.copy(alpha = 0.24f), spotColor = Color.Black.copy(alpha = 0.30f))
            .clip(RoundedCornerShape(999.dp))
            .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.11f)), RoundedCornerShape(999.dp)),
        shape = RoundedCornerShape(999.dp),
        color = Color(0xFF171717).copy(alpha = 0.78f),
        contentColor = Color.White,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)
                .selectableGroup()
                .navIndicator(selectedIndex, items.size, itemBounds, Color.White.copy(alpha = 0.18f)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items.forEachIndexed { index, item ->
                NavBubble(
                    tablet = tablet,
                    selected = index == selectedIndex,
                    label = item.first,
                    icon = item.second,
                    enabled = enabled,
                    onClick = { onSelected(index) },
                    modifier = Modifier.onPlaced { itemBounds[index] = it.boundsInParent() },
                )
            }
        }
    }
}


@Composable
fun FloatingGlassRail(
    selectedIndex: Int,
    items: List<Pair<String, ImageVector>>,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val itemBounds = remember(items.size) { mutableStateMapOf<Int, Rect>() }
    Surface(
        modifier = modifier
            .width(72.dp)
            .fillMaxHeight()
            .clip(RoundedCornerShape(36.dp))
            .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)), RoundedCornerShape(36.dp)),
        shape = RoundedCornerShape(36.dp),
        color = Color(0xFF141414).copy(alpha = 0.82f),
        contentColor = Color.White,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 18.dp)
                .selectableGroup()
                .navIndicator(selectedIndex, items.size, itemBounds, Color.White.copy(alpha = 0.14f)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            items.forEachIndexed { index, item ->
                RailBubble(
                    selected = index == selectedIndex,
                    label = item.first,
                    icon = item.second,
                    enabled = enabled,
                    onClick = { onSelected(index) },
                    modifier = Modifier.onPlaced { itemBounds[index] = it.boundsInParent() },
                )
                if (index != items.lastIndex) Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun Modifier.navIndicator(
    selectedIndex: Int,
    itemCount: Int,
    itemBounds: Map<Int, Rect>,
    color: Color,
): Modifier {
    val animationsEnabled = LocalMorphAnimationsEnabled.current
    val position by animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = if (animationsEnabled) spring(dampingRatio = 0.9f, stiffness = 550f) else snap(),
        label = "nav_indicator_position",
    )
    return drawBehind {
        if (selectedIndex !in 0 until itemCount) return@drawBehind
        val index = position.coerceIn(0f, (itemCount - 1).toFloat())
        val before = index.toInt()
        val after = (before + 1).coerceAtMost(itemCount - 1)
        val start = itemBounds[before] ?: return@drawBehind
        val end = itemBounds[after] ?: start
        val bounds = MorphMotion.bounds(start, end, index - before)
        drawRoundRect(color, bounds.topLeft, bounds.size, CornerRadius(minOf(bounds.width, bounds.height) / 2f))
    }
}

@Composable
private fun RailBubble(
    selected: Boolean, label: String, icon: ImageVector, enabled: Boolean, onClick: () -> Unit, modifier: Modifier,
) {
    val animationsEnabled = LocalMorphAnimationsEnabled.current
    val height by animateDpAsState(
        targetValue = if (selected) 82.dp else 56.dp,
        animationSpec = if (animationsEnabled) spring(dampingRatio = 0.9f, stiffness = 550f) else snap(),
        label = "rail_height",
    )
    val content by animateColorAsState(
        targetValue = if (selected) Color(0xFFAFC5FF) else Color.White.copy(alpha = 0.72f),
        animationSpec = tween(if (animationsEnabled) MorphMotion.PeerMillis else 0),
        label = "rail_icon_tint",
    )
    val visibilityMillis = if (animationsEnabled) MorphMotion.PeerMillis else 0
    Surface(
        modifier = modifier
            .width(56.dp)
            .height(height)
            .clip(RoundedCornerShape(28.dp))
            .selectable(
                selected = selected,
                enabled = enabled,
                interactionSource = null,
                indication = ripple(),
                role = Role.Tab,
                onClick = onClick,
            ),
        shape = RoundedCornerShape(28.dp),
        color = Color.Transparent,
        contentColor = content,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(23.dp))
            AnimatedVisibility(
                visible = selected,
                enter = fadeIn(tween(visibilityMillis)) + expandVertically(tween(visibilityMillis), expandFrom = Alignment.Top),
                exit = fadeOut(tween(visibilityMillis)) + shrinkVertically(tween(visibilityMillis), shrinkTowards = Alignment.Top),
            ) {
                Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
        }
    }
}

@Composable
private fun NavBubble(
    tablet: Boolean,
    selected: Boolean, label: String, icon: ImageVector, enabled: Boolean, onClick: () -> Unit, modifier: Modifier,
) {
    val animationsEnabled = LocalMorphAnimationsEnabled.current
    val width by animateDpAsState(
        targetValue = if (tablet) 126.dp else if (selected) 118.dp else 58.dp,
        animationSpec = if (animationsEnabled) spring(dampingRatio = 0.9f, stiffness = 550f) else snap(),
        label = "nav_width",
    )
    val content by animateColorAsState(
        targetValue = if (selected) Color(0xFF8FA8FF) else Color.White.copy(alpha = 0.68f),
        animationSpec = tween(if (animationsEnabled) MorphMotion.PeerMillis else 0),
        label = "nav_icon_tint",
    )
    val visibilityMillis = if (animationsEnabled) MorphMotion.PeerMillis else 0
    Surface(
        modifier = modifier
            .height(if (tablet) 54.dp else 50.dp)
            .width(width)
            .clip(RoundedCornerShape(999.dp))
            .selectable(
                selected = selected,
                enabled = enabled,
                interactionSource = null,
                indication = ripple(),
                role = Role.Tab,
                onClick = onClick,
            ),
        shape = RoundedCornerShape(999.dp),
        color = Color.Transparent,
        contentColor = content,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(if (selected) 23.dp else 22.dp))
            AnimatedVisibility(
                visible = tablet || selected,
                enter = fadeIn(tween(visibilityMillis)) + expandHorizontally(tween(visibilityMillis), expandFrom = Alignment.Start),
                exit = fadeOut(tween(visibilityMillis)) + shrinkHorizontally(tween(visibilityMillis), shrinkTowards = Alignment.Start),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.width(8.dp))
                    Text(label, style = MaterialTheme.typography.labelLarge, color = content)
                }
            }
        }
    }
}
