package com.futureape.kanleme.ui.screens

import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.futureape.kanleme.R
import com.futureape.kanleme.data.local.PhotoEntity
import com.futureape.kanleme.ui.components.morphAnchor

private val PhotoButtonSize = 48.dp
private val PhotoControlGap = 8.dp
private val PhotoPanelShape = RoundedCornerShape(18.dp)
private val PhotoPanelColor = Color(0xFF171717)
private val PhotoPanelBorder = BorderStroke(1.dp, Color.White.copy(alpha = 0.15f))
private val PhotoFilterCorner = 19.dp

@Composable
internal fun PhotoCleanHeader(
    displayOptions: PhotoCleanDisplayOptions,
    focusMode: Boolean,
    progressPercent: Int,
    remaining: Int,
    mediaFilters: List<Pair<String, String>>,
    selectedMediaIndex: Int,
    dateFilterLabel: String,
    onBack: () -> Unit,
    onToggleFocus: () -> Unit,
    onMediaSelected: (Int) -> Unit,
    onDateClick: () -> Unit,
    modifier: Modifier = Modifier,
    onProgressClick: (() -> Unit)? = null,
    onFilterClick: (() -> Unit)? = null,
    controlsAnimationMillis: Int = 210,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(PhotoControlGap)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(PhotoControlGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            KeepixRoundButton(
                Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                stringResource(R.string.a11y_back),
                buttonSize = PhotoButtonSize,
                onClick = onBack,
            )
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                if (displayOptions.showTopBar) {
                    Column(
                        Modifier.widthIn(max = 220.dp).fillMaxWidth()
                            .then(if (onProgressClick != null) Modifier.clickable(onClick = onProgressClick) else Modifier),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Text(
                            stringResource(R.string.immersive_progress_target, progressPercent),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                        )
                        Box(Modifier.fillMaxWidth().height(4.dp).background(Color.White.copy(alpha = 0.20f), CircleShape)) {
                            Box(
                                Modifier.fillMaxWidth((progressPercent / 100f).coerceIn(0f, 1f)).fillMaxHeight()
                                    .background(Color.White.copy(alpha = 0.90f), CircleShape),
                            )
                        }
                    }
                }
            }
            KeepixRoundButton(
                if (focusMode) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                stringResource(if (focusMode) R.string.photo_show_controls else R.string.photo_hide_controls),
                buttonSize = PhotoButtonSize,
                onClick = onToggleFocus,
            )
        }
        androidx.compose.animation.AnimatedVisibility(
            visible = !focusMode && displayOptions.showFilterChips,
            enter = fadeIn(tween(controlsAnimationMillis)) + expandVertically(tween(controlsAnimationMillis), expandFrom = Alignment.Top),
            exit = fadeOut(tween(controlsAnimationMillis)) + shrinkVertically(tween(controlsAnimationMillis), shrinkTowards = Alignment.Top),
        ) {
            PhotoFilterControls(mediaFilters, selectedMediaIndex, dateFilterLabel, remaining, onMediaSelected, onDateClick, onFilterClick)
        }
    }
}

@Composable
private fun PhotoFilterControls(
    filters: List<Pair<String, String>>,
    selectedIndex: Int,
    dateFilterLabel: String,
    remaining: Int,
    onMediaSelected: (Int) -> Unit,
    onDateClick: () -> Unit,
    onFilterClick: (() -> Unit)?,
) {
    val selected = filters.getOrNull(selectedIndex) ?: filters.firstOrNull()
    var expanded by remember { mutableStateOf(false) }
    val controls: @Composable (Modifier) -> Unit = { controlModifier ->
        if (selected != null) {
            Box(controlModifier) {
                PhotoFilterControl(
                    id = "photo-type-filter",
                    title = stringResource(R.string.photo_filter_title),
                    value = selected.first,
                    count = selected.second,
                    icon = Icons.Rounded.FilterAlt,
                    onClick = onFilterClick ?: { expanded = true },
                )
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    filters.forEachIndexed { index, filter ->
                        DropdownMenuItem(
                            text = { Text(filter.first) },
                            trailingIcon = { Text(filter.second) },
                            onClick = {
                                expanded = false
                                onMediaSelected(index)
                            },
                        )
                    }
                }
            }
        }
        PhotoFilterControl(
            id = "photo-date-filter",
            title = stringResource(R.string.photo_date_filter),
            value = dateFilterLabel,
            count = remaining.toString(),
            icon = Icons.Rounded.CalendarMonth,
            onClick = onDateClick,
            modifier = controlModifier,
        )
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val minTwoColumnWidth = 272.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
        if (selected != null && maxWidth >= minTwoColumnWidth) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(PhotoControlGap, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                controls(Modifier.weight(1f, fill = false))
            }
        } else {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(PhotoControlGap)) {
                controls(Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun PhotoFilterControl(
    id: String,
    title: String,
    value: String,
    count: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.morphAnchor(id, PhotoFilterCorner, color = Color(0xFF212121), icon = icon),
        shape = RoundedCornerShape(PhotoFilterCorner),
        color = Color.White.copy(alpha = 0.13f),
        contentColor = Color.White,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
    ) {
        Row(
            Modifier.heightIn(min = PhotoButtonSize).padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Icon(icon, contentDescription = title, Modifier.size(17.dp))
            Text(
                value,
                modifier = Modifier.weight(1f, fill = false),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            Surface(
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.22f),
                contentColor = Color.White,
            ) {
                Text(count, Modifier.padding(horizontal = 7.dp, vertical = 3.dp), style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
        }
    }
}

@Composable
internal fun PhotoCleanFooter(
    photo: PhotoEntity,
    displayOptions: PhotoCleanDisplayOptions,
    focusMode: Boolean,
    inSidePanel: Boolean,
    swapShareAndUndo: Boolean,
    undoEnabled: Boolean,
    onShare: () -> Unit,
    onUndo: () -> Unit,
    onFolderClick: () -> Unit,
    onInfoPositioned: (Rect) -> Unit,
    modifier: Modifier = Modifier,
    onInfoClick: (() -> Unit)? = null,
) {
    val shareButton: @Composable () -> Unit = {
        KeepixRoundButton(Icons.Rounded.Share, stringResource(R.string.a11y_share), buttonSize = PhotoButtonSize, onClick = onShare)
    }
    val undoButton: @Composable () -> Unit = {
        KeepixRoundButton(Icons.AutoMirrored.Rounded.Undo, stringResource(R.string.action_undo),
            buttonSize = PhotoButtonSize, enabled = undoEnabled, onClick = onUndo)
    }
    if (focusMode) {
        Box(modifier, contentAlignment = Alignment.CenterEnd) { undoButton() }
        return
    }

    val info: @Composable (Modifier) -> Unit = { infoModifier ->
        PhotoCleanInfo(
            photo = photo,
            showFolder = displayOptions.showFolderChips,
            onFolderClick = onFolderClick,
            onInfoClick = onInfoClick,
            modifier = infoModifier.onGloballyPositioned { onInfoPositioned(it.boundsInRoot()) },
        )
    }
    BoxWithConstraints(modifier) {
        val inlineWidth = if (inSidePanel) 220.dp else 310.dp
        val preferredInlineWidth = inlineWidth * LocalDensity.current.fontScale.coerceAtLeast(1f)
        val stackInfo = displayOptions.showInfoBar && maxWidth < preferredInlineWidth
        Column(verticalArrangement = Arrangement.spacedBy(PhotoControlGap)) {
            if (stackInfo) info(Modifier.fillMaxWidth())
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(PhotoControlGap, Alignment.CenterHorizontally),
            ) {
                if (displayOptions.showActionRail) {
                    photoBottomActionOrder(swapShareAndUndo).forEach { action ->
                        when (action) {
                            PhotoBottomAction.SHARE -> shareButton()
                            PhotoBottomAction.UNDO -> undoButton()
                            PhotoBottomAction.INFO -> if (displayOptions.showInfoBar && !stackInfo) info(Modifier.weight(1f))
                        }
                    }
                } else {
                    if (displayOptions.showInfoBar && !stackInfo) info(Modifier.weight(1f))
                    else Spacer(Modifier.weight(1f))
                    PhotoOverflowActionMenu(undoEnabled, onShare, onUndo)
                }
            }
        }
    }
}

@Composable
private fun PhotoCleanInfo(
    photo: PhotoEntity,
    showFolder: Boolean,
    onFolderClick: () -> Unit,
    onInfoClick: (() -> Unit)?,
    modifier: Modifier,
) {
    val place = photo.locationName?.takeIf { it.isNotBlank() }
        ?: photo.folderName.ifBlank { stringResource(R.string.video_local_album) }
    val archiveLabel = stringResource(R.string.photo_archive_current_title)
    val infoAction = if (onInfoClick != null) {
        Modifier.clickable(role = Role.Button, onClick = onInfoClick)
    } else if (showFolder) {
        Modifier.morphAnchor("photo-folder:" + photo.id, 18.dp, color = PhotoPanelColor, icon = Icons.Rounded.Folder)
            .clickable(role = Role.Button, onClickLabel = archiveLabel, onClick = onFolderClick)
    } else Modifier
    Surface(
        modifier = modifier.then(infoAction),
        shape = PhotoPanelShape,
        color = PhotoPanelColor.copy(alpha = 0.86f),
        contentColor = Color.White,
        border = PhotoPanelBorder,
    ) {
        Row(
            Modifier.heightIn(min = PhotoButtonSize).padding(horizontal = 13.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(PhotoControlGap),
        ) {
            Column(Modifier.weight(1f)) {
                Text(keepixRelativeDateLabel(photo.dateTaken), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                if (showFolder) {
                    Text(place, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.74f),
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            if (showFolder) {
                val folderAction = if (onInfoClick != null) {
                    Modifier.clickable(role = Role.Button, onClickLabel = archiveLabel, onClick = onFolderClick)
                } else Modifier
                Icon(Icons.Rounded.Folder, contentDescription = if (onInfoClick != null) archiveLabel else null,
                    modifier = folderAction.size(18.dp))
            }
        }
    }
}

@Composable
private fun PhotoOverflowActionMenu(undoEnabled: Boolean, onShare: () -> Unit, onUndo: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        KeepixRoundButton(Icons.Rounded.MoreHoriz, stringResource(R.string.a11y_more_actions), buttonSize = PhotoButtonSize,
            onClick = { expanded = true })
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.a11y_share)) },
                leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
                onClick = {
                    expanded = false
                    onShare()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_undo)) },
                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null) },
                enabled = undoEnabled,
                onClick = {
                    expanded = false
                    onUndo()
                },
            )
        }
    }
}
