package com.futureape.kanleme.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.futureape.kanleme.R
import com.futureape.kanleme.data.local.PhotoEntity
import com.futureape.kanleme.ui.components.LocalMorphOwner
import com.futureape.kanleme.ui.components.LocalMorphRegistry
import com.futureape.kanleme.ui.components.MorphOrigin
import com.futureape.kanleme.ui.components.morphAnchor
import com.futureape.kanleme.ui.i18n.asString
import com.futureape.kanleme.ui.util.photoThumbnailImageRequest
import com.futureape.kanleme.ui.viewmodel.KanlemeViewModel
import com.futureape.kanleme.ui.viewmodel.SimilarDetectionUiState

@Composable
fun SimilarPhotosScreen(viewModel: KanlemeViewModel, onBack: () -> Unit, onOpenPhoto: (String, Long) -> Unit = { _, _ -> }) {
    val state by viewModel.similarPhotosUiState.collectAsStateWithLifecycle()
    val registry = LocalMorphRegistry.current
    val owner = LocalMorphOwner.current
    var openGroupId by rememberSaveable { mutableStateOf<String?>(null) }
    var retainedGroupId by remember { mutableStateOf(openGroupId) }
    var source by remember { mutableStateOf<MorphOrigin?>(null) }
    var transitionPhotos by remember { mutableStateOf<List<PhotoEntity>>(emptyList()) }

    AdvancedProfileTheme {
        Box(Modifier.fillMaxSize()) {
            Box(if (retainedGroupId != null) Modifier.clearAndSetSemantics {} else Modifier) {
                AdvancedPage(title = stringResource(R.string.similar_review_title), onBack = onBack) {
                    LazyColumn(
                        Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item {
                            SimilarDetectionPanel(state.detection) {
                                if (state.detection.progress > 0f) viewModel.continueSimilarDetection()
                                else viewModel.seedSimilarGroups()
                            }
                        }
                        if (state.groups.isEmpty() && !state.detection.running) {
                            item {
                                ProfilePanel {
                                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(stringResource(R.string.similar_empty_title), style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            stringResource(R.string.similar_review_empty_body),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        } else if (state.groups.isNotEmpty()) {
                            item {
                                AdvancedSectionHeading(stringResource(R.string.similar_review_group_count, state.groups.size))
                            }
                        }
                        items(state.groups, key = { it.id }) { group ->
                            val covers by remember(group.id, viewModel) { viewModel.similarGroupPhotos(group.id, limit = 3) }
                                .collectAsStateWithLifecycle(initialValue = emptyList())
                            val anchor = "similar-stack:" + group.id
                            SimilarPhotoStack(
                                photos = covers,
                                title = when (group.type) {
                                    "duplicate" -> stringResource(R.string.similar_group_duplicate)
                                    "similar_screenshot" -> stringResource(R.string.similar_group_screenshot)
                                    "similar_burst" -> stringResource(R.string.similar_group_burst)
                                    else -> stringResource(R.string.similar_group_similar)
                                },
                                anchor = anchor,
                                onClick = {
                                    source = registry?.anchors?.get("$owner/$anchor")
                                    transitionPhotos = covers
                                    retainedGroupId = group.id
                                    openGroupId = group.id
                                },
                            )
                        }
                    }
                }
            }
            retainedGroupId?.let { id ->
                val photos by remember(id, viewModel) { viewModel.similarGroupPhotos(id) }
                    .collectAsStateWithLifecycle(initialValue = null)
                val editing by viewModel.editingSimilarGroup.collectAsStateWithLifecycle()
                SimilarGroupReview(
                    groupId = id,
                    visible = openGroupId == id,
                    photos = photos ?: transitionPhotos.takeIf { it.isNotEmpty() },
                    source = source,
                    editing = editing || photos == null,
                    onDismiss = { openGroupId = null },
                    onClosed = {
                        retainedGroupId = null
                        source = null
                        transitionPhotos = emptyList()
                    },
                    onOpenPhoto = { photoId -> onOpenPhoto(id, photoId) },
                    onChooseKeeper = { viewModel.chooseSimilarGroupKeeper(id, it) },
                    onTrash = { keeper, selected -> viewModel.trashSimilarGroupPhotos(id, keeper, selected) },
                )
            }
        }
    }
}

@Composable
private fun SimilarPhotoStack(
    photos: List<PhotoEntity>,
    title: String,
    anchor: String,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(12.dp)
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = ProfileScreenSurface,
        border = BorderStroke(1.dp, ProfileScreenCardBorder),
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.width(126.dp).height(102.dp), contentAlignment = Alignment.Center) {
                if (photos.isEmpty()) {
                    Icon(Icons.Rounded.Collections, contentDescription = null, tint = ProfileScreenAccent)
                }
                photos.indices.reversed().forEach { depth ->
                    val photo = photos[depth]
                    val model = remember(context, photo) { photoThumbnailImageRequest(context, photo) }
                    Surface(
                        modifier = Modifier.offset(
                            x = when (depth) {
                                1 -> (-11).dp
                                2 -> 11.dp
                                else -> 0.dp
                            },
                            y = (depth * 4).dp,
                        ).size(98.dp, 78.dp).graphicsLayer {
                            rotationZ = when (depth) {
                                1 -> -9f
                                2 -> 8f
                                else -> 0f
                            }
                        }.then(if (depth == 0) Modifier.morphAnchor(anchor, 12.dp, image = model, imageAspectRatio = 98f / 78f) else Modifier),
                        shape = shape,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Box {
                            AsyncImage(
                                model = model,
                                contentDescription = photo.displayName.takeIf { depth == 0 },
                                modifier = Modifier.fillMaxSize().clip(shape),
                                contentScale = ContentScale.Crop,
                            )
                            if (depth == 0) {
                                Surface(
                                    modifier = Modifier.align(Alignment.BottomStart).padding(4.dp),
                                    shape = RoundedCornerShape(7.dp),
                                    color = ProfileScreenSurface,
                                ) {
                                    Text(
                                        stringResource(R.string.a11y_keep),
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ProfileScreenAccent,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.similar_expand_group),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = ProfileScreenAccent)
        }
    }
}

@Composable
private fun SimilarDetectionPanel(detection: SimilarDetectionUiState, onScan: () -> Unit) {
    ProfilePanel {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    detection.stage.asString(),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Button(onClick = onScan, enabled = !detection.running) {
                    Text(stringResource(when {
                        detection.running -> R.string.similar_action_running
                        detection.progress >= 1f -> R.string.similar_redetect
                        detection.progress > 0f -> R.string.similar_action_continue
                        else -> R.string.similar_action_start
                    }))
                }
            }
            if (detection.running) {
                if (detection.totalHint > 0) {
                    LinearProgressIndicator(
                        progress = { detection.progress.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        stringResource(R.string.similar_progress_items, detection.processedHint, detection.totalHint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}
