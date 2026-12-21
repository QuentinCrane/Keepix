package com.futureape.kanleme.ui.screens

import com.futureape.kanleme.ui.components.LocalMorphOwner
import com.futureape.kanleme.ui.components.LocalMorphRegistry
import com.futureape.kanleme.ui.components.MorphOverlay
import com.futureape.kanleme.ui.components.MorphOrigin
import com.futureape.kanleme.ui.components.morphAnchor

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.imageLoader
import com.futureape.kanleme.data.local.PhotoEntity
import com.futureape.kanleme.data.local.TrashItemEntity
import com.futureape.kanleme.data.local.TrashRetentionPolicy
import com.futureape.kanleme.data.repository.SwipeAction
import com.futureape.kanleme.data.settings.TodayInHistoryEntryMode
import com.futureape.kanleme.R
import com.futureape.kanleme.ui.util.formatDate
import com.futureape.kanleme.ui.util.formatDuration
import com.futureape.kanleme.ui.util.formatSize
import com.futureape.kanleme.ui.util.executeIfNotCached
import com.futureape.kanleme.ui.util.imagePrefetchPolicy
import com.futureape.kanleme.ui.util.isLowRamDevice
import com.futureape.kanleme.ui.util.openMediaInSystemGallery
import com.futureape.kanleme.ui.util.openPhotoInSystemGallery
import com.futureape.kanleme.ui.util.shareMedia
import com.futureape.kanleme.ui.util.trashImageRequest
import com.futureape.kanleme.ui.util.trashContentUri
import com.futureape.kanleme.ui.components.LongImageViewer
import com.futureape.kanleme.ui.components.isLongImageCandidate
import com.futureape.kanleme.ui.util.trashThumbnailImageRequest
import com.futureape.kanleme.ui.viewmodel.KanlemeViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TrashScreen(viewModel: KanlemeViewModel, onBack: () -> Unit, onToday: () -> Unit) {
    val trashItems by viewModel.trashItems.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val dayMemoryPhotos by viewModel.photoDayMemoryWindow.collectAsStateWithLifecycle()
    var previewItem by remember { mutableStateOf<TrashItemEntity?>(null) }
    var previewVisible by remember { mutableStateOf(false) }
    var selectedMediaType by remember { mutableStateOf("photo") }
    val photoTrashItems = trashItems.filter { it.mediaType != "video" }
    val videoTrashItems = trashItems.filter { it.mediaType == "video" }
    val visibleTrashItems = if (selectedMediaType == "video") videoTrashItems else photoTrashItems

    Box(Modifier.fillMaxSize()) {
        ProfileDarkPage {
            Column(Modifier.fillMaxSize().padding(top = 46.dp)) {
                ProfilePageHeader(
                    title = stringResource(
                        if (selectedMediaType == "video") R.string.trash_video_title else R.string.trash_photo_title,
                    ),
                    subtitle = stringResource(R.string.trash_review_subtitle),
                    onBack = onBack,
                    modifier = Modifier.padding(horizontal = 22.dp),
                )
                Spacer(Modifier.height(18.dp))
            if (trashItems.isEmpty()) {
                ProfileEmptyState(
                    stringResource(R.string.trash_empty_title),
                    stringResource(R.string.trash_empty_body),
                    stringResource(R.string.trash_back_to_clean),
                    onBack,
                    modifier = Modifier.padding(horizontal = 22.dp),
                )
            } else {
                TrashGalleryHeader(
                    items = trashItems,
                    selectedMediaType = selectedMediaType,
                    onTypeSelected = { selectedMediaType = it; previewItem = null },
                )
                AnimatedContent(
                    targetState = selectedMediaType,
                    modifier = Modifier.weight(1f),
                    transitionSpec = {
                        val forward = targetState == "video"
                        (
                            fadeIn(tween(150, easing = FastOutSlowInEasing)) +
                                slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { if (forward) it / 4 else -it / 4 }
                            ).togetherWith(
                            fadeOut(tween(120, easing = FastOutSlowInEasing)) +
                                slideOutHorizontally(tween(220, easing = FastOutSlowInEasing)) { if (forward) -it / 5 else it / 5 }
                        )
                    },
                    label = "trash_media_type",
                ) { type ->
                    val typedItems = if (type == "video") videoTrashItems else photoTrashItems
                    if (typedItems.isEmpty()) {
                        ProfileEmptyState(
                            stringResource(if (type == "video") R.string.trash_video_empty_title else R.string.trash_photo_empty_title),
                            stringResource(if (type == "video") R.string.trash_video_empty_body else R.string.trash_photo_empty_body),
                            stringResource(R.string.trash_switch_type),
                            { selectedMediaType = if (type == "video") "photo" else "video" },
                            modifier = Modifier.fillMaxSize().padding(18.dp),
                        )
                    } else {
                        TrashThumbnailPrefetch(items = typedItems)
                        LazyVerticalStaggeredGrid(
                            columns = StaggeredGridCells.Adaptive(118.dp),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 14.dp, bottom = 104.dp),
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalItemSpacing = 7.dp,
                        ) {
                            items(typedItems, key = { it.id }) { item ->
                                AnimatedVisibility(
                                        visible = true,
                                    enter = fadeIn(tween(90, easing = FastOutSlowInEasing)),
                                    exit = fadeOut(tween(160, easing = FastOutSlowInEasing)) +
                                        scaleOut(tween(240, easing = FastOutSlowInEasing), targetScale = 0.72f),
                                ) {
                                    TrashGridTile(
                                        item = item,
                                        onPreview = { previewItem = item; previewVisible = true },
                                        onDelete = { viewModel.requestPermanentDelete(listOf(item)) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
            }
        }

        AnimatedVisibility(
            visible = visibleTrashItems.isNotEmpty(),
            enter = fadeIn(tween(160, easing = FastOutSlowInEasing)) + slideInVertically(tween(240, easing = FastOutSlowInEasing)) { it / 3 },
            exit = fadeOut(tween(130, easing = FastOutSlowInEasing)) + slideOutVertically(tween(180, easing = FastOutSlowInEasing)) { it / 3 },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            TrashBottomBar(
                items = visibleTrashItems,
                onRestoreAll = { viewModel.restoreTrashItems(visibleTrashItems) },
                onDeleteAll = { viewModel.requestPermanentDelete(visibleTrashItems) },
            )
        }

        visibleTrashItems.firstOrNull { it.id == previewItem?.id }?.let { item ->
            MorphOverlay(visible = previewVisible, imageDestination = true, onDismiss = { previewVisible = false },
                onClosed = { previewItem = null }) {
            TrashPreviewOverlay(
                items = visibleTrashItems,
                initialItem = item,
                todayEntryMode = settings.todayInHistoryEntryMode,
                dayMemoryPhotos = dayMemoryPhotos,
                onClose = { previewVisible = false },
                onToday = onToday,
                onOpenDayMemory = { viewModel.loadPhotoDayMemoryWindow(it) },
                onClearDayMemory = { viewModel.clearPhotoDayMemoryWindow() },
                onDayMemoryDelete = { target -> viewModel.onPhotoAction(target, SwipeAction.Delete) },
                onDayMemoryUndo = { viewModel.undoLastAction("photo") },
                onDayMemoryApply = { onToday() },
                onRestore = { target ->
                    viewModel.restoreTrash(target.id)
                    previewVisible = false
                },
                onDelete = { target ->
                    viewModel.requestPermanentDelete(listOf(target))
                },
            )
            }
        }
    }
}

@Composable
private fun TrashGalleryHeader(
    items: List<TrashItemEntity>,
    selectedMediaType: String,
    onTypeSelected: (String) -> Unit,
) {
    val photoCount = items.count { it.mediaType != "video" }
    val videoCount = items.size - photoCount
    val selectedCount = if (selectedMediaType == "video") videoCount else photoCount
    val selectedItems = items.filter { (it.mediaType == "video") == (selectedMediaType == "video") }
    val selectedSize = selectedItems.sumOf { it.size }
    val includesSystemTrash = selectedItems.any { it.systemTrash }
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp),
        shape = RoundedCornerShape(30.dp),
        color = ProfileScreenSurface.copy(alpha = 0.92f),
        contentColor = Color.White,
        border = androidx.compose.foundation.BorderStroke(1.dp, ProfileScreenCardBorder),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(
                            when {
                                includesSystemTrash -> R.string.trash_retention_mixed
                                selectedMediaType == "video" -> R.string.trash_video_safe
                                else -> R.string.trash_photo_safe
                            },
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = ProfileScreenAccent,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        stringResource(R.string.trash_pending_count, selectedCount),
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Black,
                    )
                    Text(
                        stringResource(R.string.trash_releasable, formatSize(selectedSize)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.58f),
                    )
                }
                Surface(shape = RoundedCornerShape(999.dp), color = ProfileScreenAccent.copy(alpha = 0.16f), contentColor = ProfileScreenAccent) {
                    Text(
                        stringResource(if (includesSystemTrash) R.string.trash_retention_mixed_badge else R.string.trash_review_badge),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TrashFilterPill(stringResource(R.string.trash_photo_filter, photoCount), selected = selectedMediaType != "video", onClick = { onTypeSelected("photo") })
                TrashFilterPill(stringResource(R.string.trash_video_filter, videoCount), selected = selectedMediaType == "video", onClick = { onTypeSelected("video") })
            }
        }
    }
}

@Composable
private fun TrashFilterPill(text: String, selected: Boolean = false, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(999.dp),
        color = if (selected) ProfileScreenAccent else Color.White.copy(alpha = 0.08f),
        contentColor = if (selected) Color.White else Color.White.copy(alpha = 0.62f),
        border = androidx.compose.foundation.BorderStroke(1.dp, if (selected) ProfileScreenAccent.copy(alpha = 0.32f) else Color.White.copy(alpha = 0.10f)),
    ) {
        Text(text, modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp), style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun TrashGridTile(item: TrashItemEntity, onPreview: () -> Unit, onDelete: () -> Unit) {
    val context = LocalContext.current
    val thumbnailModel = remember(item.mediaType, item.mediaStoreId, item.trashedAt) {
        trashThumbnailImageRequest(context, item)
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(trashWallAspectRatio(item))
            .morphAnchor("trash:" + item.id, 16.dp, image = thumbnailModel,
                imageAspectRatio = (item.width.toFloat() / item.height.coerceAtLeast(1)).takeIf { it > 0f })
            .trashTileEnter(item.id)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .clickable(onClick = onPreview),
    ) {
        AsyncImage(
            model = thumbnailModel,
            contentDescription = item.displayName,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.22f), Color.Transparent, Color.Black.copy(alpha = 0.34f)))))
        Surface(
            modifier = Modifier.align(Alignment.TopStart).padding(6.dp),
            shape = RoundedCornerShape(999.dp),
            color = Color.Black.copy(alpha = 0.50f),
            contentColor = Color.White,
        ) {
            Text(
                text = trashRetentionLabel(item, compact = true),
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                style = MaterialTheme.typography.labelSmall,
            )
        }
        IconButton(
            onClick = onDelete,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp)
                .size(48.dp)
                .background(Color.Black.copy(alpha = 0.48f), CircleShape),
        ) {
            Icon(
                Icons.Rounded.DeleteForever,
                contentDescription = stringResource(R.string.trash_permanent_delete),
                tint = Color.White,
                modifier = Modifier.size(20.dp),
            )
        }
        Icon(
            if (item.mediaType == "video") Icons.Rounded.Movie else Icons.Rounded.Photo,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(6.dp)
                .background(Color.Black.copy(alpha = 0.42f), CircleShape)
                .padding(4.dp)
                .size(16.dp),
        )
    }
}

@Composable
private fun TrashThumbnailPrefetch(items: List<TrashItemEntity>) {
    val context = LocalContext.current
    val imagePolicy = remember { imagePrefetchPolicy(context.isLowRamDevice()) }
    LaunchedEffect(items) {
        items
            .take(imagePolicy.initialGridCount)
            .chunked(12)
            .forEach { chunk ->
                chunk.forEach { item ->
                    context.imageLoader.executeIfNotCached(trashThumbnailImageRequest(context, item))
                }
                delay(45)
            }
    }
}

private fun trashWallAspectRatio(item: TrashItemEntity): Float {
    val raw = if (item.width > 0 && item.height > 0) {
        item.width.toFloat() / item.height.toFloat()
    } else if (item.mediaType == "video") {
        16f / 9f
    } else {
        0.76f
    }
    return raw.coerceIn(0.50f, 2.15f)
}

@Composable
private fun Modifier.trashTileEnter(key: Any): Modifier {
    var entered by remember(key) { mutableStateOf(false) }
    LaunchedEffect(key) { entered = true }
    val alpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(210, easing = FastOutSlowInEasing),
        label = "trash_tile_alpha",
    )
    val scale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.96f,
        animationSpec = tween(250, easing = FastOutSlowInEasing),
        label = "trash_tile_scale",
    )
    return this.graphicsLayer {
        this.alpha = alpha
        scaleX = scale
        scaleY = scale
    }
}

@Composable
private fun TrashBottomBar(
    items: List<TrashItemEntity>,
    onRestoreAll: () -> Unit,
    onDeleteAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth().navigationBarsPadding().padding(14.dp),
        shape = RoundedCornerShape(30.dp),
        color = Color.Black.copy(alpha = 0.84f),
        contentColor = Color.White,
        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
    ) {
        Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            TrashBottomAction(
                text = stringResource(R.string.trash_restore_all),
                icon = Icons.Rounded.Restore,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
                onClick = onRestoreAll,
            )
            TrashBottomAction(
                text = stringResource(R.string.trash_permanent_delete),
                icon = Icons.Rounded.DeleteForever,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.weight(1f),
                onClick = onDeleteAll,
            )
        }
    }
}

@Composable
private fun TrashBottomAction(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier.height(54.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = color.copy(alpha = 0.12f),
        contentColor = color,
    ) {
        Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TrashPreviewOverlay(
    items: List<TrashItemEntity>,
    initialItem: TrashItemEntity,
    todayEntryMode: TodayInHistoryEntryMode,
    dayMemoryPhotos: List<PhotoEntity>,
    onClose: () -> Unit,
    onToday: () -> Unit,
    onOpenDayMemory: (PhotoEntity) -> Unit,
    onClearDayMemory: () -> Unit,
    onDayMemoryDelete: (PhotoEntity) -> Unit,
    onDayMemoryUndo: () -> Unit,
    onDayMemoryApply: (String) -> Unit,
    onRestore: (TrashItemEntity) -> Unit,
    onDelete: (TrashItemEntity) -> Unit,
) {
    if (items.isEmpty()) return
    val context = LocalContext.current
    val galleryScope = rememberCoroutineScope()
    val startIndex = items.indexOfFirst { it.id == initialItem.id }.takeIf { it >= 0 } ?: 0
    val pagerState = rememberPagerState(initialPage = startIndex) { items.size }
    val currentItem = items.getOrNull(pagerState.currentPage) ?: initialItem
    var horizontallyPannedItemId by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(pagerState.currentPage) { horizontallyPannedItemId = null }
    var dayMemoryAnchor by remember(initialItem.id) { mutableStateOf<PhotoEntity?>(null) }
    var dayMemoryVisible by remember(initialItem.id) { mutableStateOf(false) }
    var dayMemorySource by remember(initialItem.id) { mutableStateOf<MorphOrigin?>(null) }
    val morphOwner = LocalMorphOwner.current
    val morphRegistry = LocalMorphRegistry.current

    fun closeDayMemory() {
        dayMemoryVisible = false
    }

    BackHandler(enabled = dayMemoryAnchor != null, onBack = ::closeDayMemory)
    BackHandler(enabled = dayMemoryAnchor == null, onBack = onClose)

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        HorizontalPager(
            state = pagerState,
            key = { page -> items.getOrNull(page)?.id ?: page },
            userScrollEnabled = horizontallyPannedItemId == null,
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            val item = items.getOrNull(page) ?: return@HorizontalPager
            val existingPreview: @Composable () -> Unit = {
                ZoomableTrashMedia(item = item, modifier = Modifier.fillMaxSize())
            }
            if (item.mediaType != "video" && isLongImageCandidate(item.width, item.height, item.mimeType)) {
                LongImageViewer(
                    uri = trashContentUri(item),
                    description = item.displayName,
                    modifier = Modifier.fillMaxSize(),
                    mimeType = item.mimeType,
                    topInset = 64.dp,
                    bottomInset = 210.dp,
                    onHorizontalPanChanged = { canPan ->
                        if (page == pagerState.currentPage) {
                            horizontallyPannedItemId = if (canPan) item.id else null
                        }
                    },
                    fallback = existingPreview,
                )
            } else {
                existingPreview()
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(92.dp)
                .background(Color.Black.copy(alpha = 0.46f))
                .statusBarsPadding()
                .padding(horizontal = 12.dp),
        ) {
            IconButton(onClick = onClose, modifier = Modifier.align(Alignment.CenterStart)) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.a11y_close_preview), tint = Color.White, modifier = Modifier.size(32.dp))
            }
            Text(
                (pagerState.currentPage + 1).toString() + " / " + items.size.toString(),
                color = Color.White,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.Center),
            )
            Surface(
                modifier = Modifier.align(Alignment.CenterEnd).clickable {
                    openMediaInSystemGallery(
                        context = context,
                        uri = Uri.parse(currentItem.uri),
                        mimeType = currentItem.mimeType,
                        title = currentItem.displayName,
                    )
                },
                shape = RoundedCornerShape(999.dp),
                color = Color.White.copy(alpha = 0.10f),
                contentColor = Color.White,
                border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(stringResource(R.string.trash_view_in_gallery), style = MaterialTheme.typography.titleMedium, maxLines = 1)
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.68f),
                            Color.Black.copy(alpha = 0.95f),
                        )
                    )
                )
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 96.dp, bottom = 18.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth()) {
                Text(
                    formatDate(currentItem.dateTaken),
                    color = Color.White,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
                Text(
                    trashPreviewSubtitle(currentItem),
                    color = Color.White.copy(alpha = 0.72f),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                )
                Text(
                    text = trashRetentionLabel(currentItem, compact = false),
                    color = Color.White.copy(alpha = 0.62f),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                )
                TrashPreviewWideAction(
                    text = stringResource(R.string.trash_today),
                    icon = Icons.Rounded.CalendarToday,
                    color = Color.White,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        if (todayEntryMode == TodayInHistoryEntryMode.PINCH_MEMORY && currentItem.mediaType != "video") {
                            val anchor = currentItem.toMemoryPhoto()
                            dayMemoryAnchor = anchor
                            dayMemorySource = morphRegistry?.anchors?.get("$morphOwner/trash-preview:" + currentItem.id)
                            dayMemoryVisible = true
                            onOpenDayMemory(anchor)
                        } else {
                            onToday()
                        }
                    },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    TrashPreviewWideAction(
                        text = stringResource(R.string.trash_share),
                        icon = Icons.Rounded.Share,
                        color = Color.White,
                        modifier = Modifier.weight(1f),
                        onClick = { shareMedia(context, Uri.parse(currentItem.uri), currentItem.mimeType, currentItem.displayName) },
                    )
                    TrashPreviewWideAction(
                        text = stringResource(R.string.trash_restore),
                        icon = Icons.Rounded.Restore,
                        color = Color.White,
                        modifier = Modifier.weight(1f),
                        onClick = { onRestore(currentItem) },
                    )
                    TrashPreviewWideAction(
                        text = stringResource(R.string.trash_permanent_delete),
                        icon = Icons.Rounded.DeleteForever,
                        color = Color(0xFFC7332F),
                        filled = true,
                        modifier = Modifier.weight(1f),
                        onClick = { onDelete(currentItem) },
                    )
                }
            }
        }

        dayMemoryAnchor?.let { anchor ->
            KeepixDayMemoryOverlay(
                visible = dayMemoryVisible,
                currentPhoto = anchor,
                photos = dayMemoryPhotos.ifEmpty { listOf(anchor) },
                entryProgress = 1f,
                entryActive = false,
                morphSource = dayMemorySource,
                onDismiss = ::closeDayMemory,
                onClosed = {
                    dayMemoryAnchor = null
                    dayMemorySource = null
                    onClearDayMemory()
                },
                onOpen = { target ->
                    closeDayMemory()
                    galleryScope.launch { openPhotoInSystemGallery(context, target) }
                },
                onDelete = onDayMemoryDelete,
                onUndo = onDayMemoryUndo,
                onApply = { mode ->
                    closeDayMemory()
                    onDayMemoryApply(mode)
                },
            )
        }
    }
}

@Composable
private fun ZoomableTrashMedia(item: TrashItemEntity, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var scale by remember(item.id) { mutableStateOf(1f) }
    var offset by remember(item.id) { mutableStateOf(Offset.Zero) }
    var containerSize by remember(item.id) { mutableStateOf(IntSize.Zero) }

    fun clampOffset(value: Offset, targetScale: Float): Offset {
        if (targetScale <= 1.01f || containerSize.width <= 0 || containerSize.height <= 0) return Offset.Zero
        val maxX = containerSize.width * (targetScale - 1f) / 2f
        val maxY = containerSize.height * (targetScale - 1f) / 2f
        return Offset(value.x.coerceIn(-maxX, maxX), value.y.coerceIn(-maxY, maxY))
    }

    Box(
        modifier = modifier
            .onSizeChanged { containerSize = it }
            .pointerInput(item.id) {
                detectTapGestures(
                    onDoubleTap = {
                        if (scale > 1.01f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.5f
                            offset = Offset.Zero
                        }
                    },
                )
            }
            .pointerInput(item.id, containerSize) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val pressedPointers = event.changes.count { it.pressed }
                        val shouldHandleInImage = pressedPointers > 1 || scale > 1.01f
                        if (shouldHandleInImage) {
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val nextScale = (scale * zoomChange).coerceIn(1f, 5f)
                            val nextOffset = if (nextScale <= 1.01f) Offset.Zero else clampOffset(offset + panChange, nextScale)
                            scale = nextScale
                            offset = nextOffset
                            event.changes.forEach { it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = trashImageRequest(context, item, "trash_preview", 1440, 1920),
            contentDescription = item.displayName,
            modifier = Modifier.fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                }
                .morphAnchor(
                    id = "trash-preview:" + item.id,
                    cornerRadius = 0.dp,
                    image = item.uri,
                    imageAspectRatio = item.width.toFloat() / item.height.coerceAtLeast(1),
                ),
            contentScale = ContentScale.Fit,
        )
    }
}

private fun trashPreviewSubtitle(item: TrashItemEntity): String {
    val sizePart = formatSize(item.size)
    val dimensionPart = if (item.width > 0 && item.height > 0) item.width.toString() + " x " + item.height.toString() else null
    val durationPart = item.duration?.takeIf { it > 0L }?.let { formatDuration(it) }
    return listOfNotNull(item.displayName, dimensionPart, durationPart, sizePart)
        .joinToString("  ·  ")
}

private fun TrashItemEntity.toMemoryPhoto(): PhotoEntity = PhotoEntity(
    id = mediaId,
    mediaStoreId = mediaStoreId,
    uri = uri,
    displayName = displayName,
    size = size,
    dateTaken = dateTaken,
    dateAdded = 0L,
    dateModified = dateTaken / 1000L,
    folderPath = folderPath,
    folderName = folderName,
    mimeType = mimeType,
    width = width,
    height = height,
    isGif = mimeType.contains("gif", ignoreCase = true),
)

@Composable
private fun TrashPreviewWideAction(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier.height(58.dp).morphAnchor("trash-action:" + text, 16.dp,
            color = if (filled) color else Color.Transparent, icon = icon, tint = if (filled) Color.White else color)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = if (filled) color else Color.Transparent,
        contentColor = if (filled) Color.White else color,
        border = if (filled) null else androidx.compose.foundation.BorderStroke(1.dp, color.copy(alpha = 0.46f)),
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(19.dp))
            Spacer(Modifier.size(7.dp))
            Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable
private fun trashRetentionLabel(item: TrashItemEntity, compact: Boolean): String {
    val now = System.currentTimeMillis()
    if (item.systemTrash) {
        val expiresAt = item.systemExpiresAt
        return when {
            expiresAt == null -> stringResource(
                if (compact) R.string.trash_system_label else R.string.trash_system_retention_unknown,
            )
            expiresAt <= now -> stringResource(R.string.trash_system_expiry_due)
            compact -> stringResource(R.string.trash_system_expires_in, TrashRetentionPolicy.daysUntilReview(expiresAt, now))
            else -> stringResource(R.string.trash_system_expires_on, formatDate(expiresAt))
        }
    }
    val days = TrashRetentionPolicy.daysUntilReview(item.reviewDueAt, now)
    return when {
        days <= 0 -> stringResource(if (compact) R.string.trash_review_due else R.string.trash_review_overdue)
        compact -> stringResource(R.string.trash_review_days_left, days)
        else -> stringResource(R.string.trash_review_due_on, formatDate(item.reviewDueAt))
    }
}
