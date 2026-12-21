package com.futureape.kanleme.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import com.futureape.kanleme.R
import com.futureape.kanleme.data.local.PhotoEntity
import com.futureape.kanleme.ui.components.MorphOrigin
import com.futureape.kanleme.ui.components.RetainedMorphOverlay
import com.futureape.kanleme.ui.components.morphAnchor
import com.futureape.kanleme.ui.util.photoThumbnailImageRequest

@Composable
internal fun SimilarGroupReview(
    groupId: String,
    visible: Boolean,
    photos: List<PhotoEntity>?,
    source: MorphOrigin?,
    editing: Boolean,
    onDismiss: () -> Unit,
    onClosed: () -> Unit,
    onOpenPhoto: (Long) -> Unit,
    onChooseKeeper: (Long) -> Unit,
    onTrash: (Long, Set<Long>) -> Unit,
) {
    var layoutReady by remember(groupId) { mutableStateOf(false) }
    RetainedMorphOverlay(
        visible = visible,
        source = source,
        gestureProgress = null,
        onDismiss = onDismiss,
        onClosed = onClosed,
        duration = 520,
        easing = LinearEasing,
        targetReady = layoutReady,
    ) { origin, progress ->
        SimilarGroupReviewContent(
            groupId, photos, editing, onDismiss, onOpenPhoto, onChooseKeeper, onTrash,
            origin = origin, progress = progress, onLayout = { layoutReady = true },
        )
    }
}

@Composable
internal fun SimilarGroupReviewContent(
    groupId: String,
    photos: List<PhotoEntity>?,
    editing: Boolean,
    onDismiss: () -> Unit,
    onOpenPhoto: (Long) -> Unit,
    onChooseKeeper: (Long) -> Unit,
    onTrash: (Long, Set<Long>) -> Unit,
    origin: MorphOrigin? = null,
    progress: () -> Float = { 1f },
    onLayout: () -> Unit = {},
) {
    val keeperId = photos?.firstOrNull()?.id
    val removableIds = remember(photos) { photos.orEmpty().drop(1).map { it.id }.toSet() }
    var marked by rememberSaveable(groupId) { mutableStateOf(LongArray(0)) }
    var confirmation by rememberSaveable(groupId) { mutableStateOf<LongArray?>(null) }
    val selected = remember(marked, removableIds) { marked.toSet().intersect(removableIds) }
    LaunchedEffect(removableIds, photos == null) {
        if (photos != null && marked.size != selected.size) marked = selected.toLongArray()
    }
    val settled by remember(progress) { derivedStateOf { progress() >= 0.98f } }
    val background = MaterialTheme.colorScheme.background

    Box(
        Modifier.fillMaxSize().zIndex(30f)
            .onGloballyPositioned { onLayout() }
            .drawBehind { drawRect(background.copy(alpha = progress())) }
            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } },
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            Modifier.safeDrawingPadding().widthIn(max = 780.dp).fillMaxSize(),
        ) {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp).graphicsLayer { alpha = progress() }) {
                ProfilePageHeader(
                    title = stringResource(R.string.similar_review_group_title),
                    subtitle = photos?.let { stringResource(R.string.similar_photo_count, it.size) },
                    onBack = onDismiss,
                    maxLines = 2,
                )
            }
            if (photos.isNullOrEmpty()) {
                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    if (photos == null) {
                        CircularProgressIndicator()
                    } else {
                        Text(stringResource(R.string.similar_group_changed), Modifier.padding(20.dp))
                    }
                }
            } else {
                val minWidth = 142.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.5f)
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minWidth),
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    itemsIndexed(photos, key = { _, photo -> photo.id }) { index, photo ->
                        DealtPhoto(index, origin, progress) { modifier ->
                            SimilarReviewTile(
                                photo = photo,
                                keeper = photo.id == keeperId,
                                selected = photo.id in selected,
                                enabled = settled && !editing,
                                onView = { onOpenPhoto(photo.id) },
                                onChoose = { onChooseKeeper(photo.id) },
                                onMark = { checked ->
                                    marked = (if (checked) selected + photo.id else selected - photo.id).toLongArray()
                                },
                                modifier = modifier,
                            )
                        }
                    }
                }
            }
            if (keeperId != null && removableIds.isNotEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth().graphicsLayer { alpha = progress() },
                    color = MaterialTheme.colorScheme.surface,
                ) {
                    Row(
                        Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            stringResource(R.string.similar_selected_for_trash, selected.size),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Button(
                            onClick = { confirmation = (listOf(keeperId) + selected).toLongArray() },
                            enabled = settled && selected.isNotEmpty() && !editing,
                        ) {
                            Text(stringResource(R.string.similar_move_selected))
                        }
                    }
                }
            }
        }
    }

    confirmation?.let { requested ->
        AlertDialog(
            onDismissRequest = { confirmation = null },
            title = { Text(stringResource(R.string.similar_confirm_trash_title)) },
            text = { Text(stringResource(R.string.similar_confirm_trash_body, requested.size - 1)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmation = null
                    onTrash(requested.first(), requested.drop(1).toSet())
                }, enabled = !editing) {
                    Text(stringResource(R.string.similar_move_selected))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmation = null }) { Text(stringResource(android.R.string.cancel)) }
            },
        )
    }
}

@Composable
private fun DealtPhoto(
    index: Int,
    origin: MorphOrigin?,
    progress: () -> Float,
    content: @Composable (Modifier) -> Unit,
) {
    var tileBounds by remember { mutableStateOf<Rect?>(null) }
    Box(Modifier.onGloballyPositioned { coordinates ->
        val bounds = coordinates.boundsInRoot()
        if (tileBounds != bounds) tileBounds = bounds
    }) {
        content(Modifier.graphicsLayer {
            val delay = index.coerceAtMost(7) * 0.075f
            val elapsed = ((progress() - delay) / (1f - delay)).coerceIn(0f, 1f)
            val fraction = FastOutSlowInEasing.transform(elapsed)
            val remaining = 1f - fraction
            val from = origin?.bounds
            val to = tileBounds
            alpha = (elapsed * 2.8f).coerceAtMost(1f)
            if (remaining > 0f && from != null && to != null && to.width > 0f && to.height > 0f) {
                translationX = (from.center.x - to.center.x) * remaining
                translationY = (from.center.y - to.center.y) * remaining
                val startScale = minOf(from.width / to.width, from.height / to.height).coerceIn(0.30f, 1f)
                scaleX = startScale + (1f - startScale) * fraction
                scaleY = scaleX
                rotationZ = (if (index % 2 == 0) -8f else 8f) * remaining
            } else {
                translationX = 0f
                translationY = -18.dp.toPx() * remaining
                scaleX = 1f
                scaleY = 1f
                rotationZ = 0f
            }
        })
    }
}

@Composable
private fun SimilarReviewTile(
    photo: PhotoEntity,
    keeper: Boolean,
    selected: Boolean,
    enabled: Boolean,
    onView: () -> Unit,
    onChoose: () -> Unit,
    onMark: (Boolean) -> Unit,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val model = remember(context, photo) { photoThumbnailImageRequest(context, photo) }
    val borderColor = when {
        keeper -> MaterialTheme.colorScheme.primary
        selected -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column {
            Surface(
                onClick = onView,
                enabled = enabled,
                modifier = Modifier.fillMaxWidth().aspectRatio(1f)
                    .morphAnchor("similar-photo:" + photo.id, 14.dp, image = model, imageAspectRatio = 1f),
                color = MaterialTheme.colorScheme.background,
            ) {
                AsyncImage(
                    model = model,
                    contentDescription = photo.displayName,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit,
                )
            }
            Column(Modifier.padding(start = 10.dp, end = 10.dp, top = 8.dp)) {
                Text(photo.displayName, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (photo.width > 0 && photo.height > 0) {
                    Text(
                        photo.width.toString() + " × " + photo.height,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (keeper) {
                Text(
                    stringResource(R.string.similar_keeper),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 13.dp),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                Row(
                    Modifier.fillMaxWidth().padding(start = 2.dp, end = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val keepLabel = stringResource(R.string.similar_choose_keeper_named, photo.displayName)
                    TextButton(
                        onClick = onChoose,
                        enabled = enabled,
                        modifier = Modifier.weight(1f).semantics { contentDescription = keepLabel },
                        contentPadding = PaddingValues(horizontal = 4.dp),
                    ) {
                        Text(stringResource(R.string.similar_choose_keeper), maxLines = 2)
                    }
                    val markLabel = stringResource(R.string.similar_mark_for_trash, photo.displayName)
                    IconToggleButton(
                        checked = selected,
                        onCheckedChange = onMark,
                        enabled = enabled,
                        modifier = Modifier.semantics { contentDescription = markLabel },
                    ) {
                        Icon(
                            if (selected) Icons.Rounded.Check else Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = if (selected) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
