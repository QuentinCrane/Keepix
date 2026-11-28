package com.futureape.kanleme.ui.components

import androidx.compose.animation.core.tween
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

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
    Surface(
        modifier = modifier,
        shape = shape,
        color = containerColor,
        shadowElevation = if (oledDark) 0.dp else 3.dp,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.72f)),
        contentColor = scheme.onSurface,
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
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        shadowElevation = 6.dp,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
        color = Color(0xF01B1E24),
        contentColor = Color.White,
    ) {
        Row(
            modifier = Modifier.selectableGroup().padding(5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            items.forEachIndexed { index, (label, icon) ->
                GlassTab(selectedIndex == index, label, icon, rail = false) { onSelected(index) }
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
) {
    Surface(
        modifier = modifier.width(80.dp),
        shape = RoundedCornerShape(32.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
        color = Color(0xF01B1E24),
    ) {
        Column(
            modifier = Modifier.selectableGroup().padding(5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items.forEachIndexed { index, (label, icon) ->
                GlassTab(selectedIndex == index, label, icon, rail = true) { onSelected(index) }
            }
        }
    }
}

@Composable
private fun GlassTab(selected: Boolean, label: String, icon: ImageVector, rail: Boolean, onClick: () -> Unit) {
    val fill by animateColorAsState(
        if (selected) Color(0xFF344256) else Color.Transparent,
        animationSpec = tween(160),
        label = "tab background",
    )
    val ink = if (selected) Color(0xFFD9EAFF) else Color(0xFFBBC2CC)
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = Modifier
            .widthIn(min = 60.dp, max = if (rail) 70.dp else 96.dp)
            .heightIn(min = 48.dp)
            .morphAnchor((if (rail) "rail:" else "nav:") + label, 24.dp, icon = icon, tint = ink)
            .clip(shape)
            .background(fill)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .semantics { contentDescription = label }
            .padding(horizontal = 6.dp, vertical = 5.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(21.dp))
        Text(
            label, color = ink,
            style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center,
        )
    }
}
