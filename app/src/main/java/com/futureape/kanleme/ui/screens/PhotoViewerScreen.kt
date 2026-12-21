package com.futureape.kanleme.ui.screens

import android.net.Uri
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import com.futureape.kanleme.R
import com.futureape.kanleme.data.local.PhotoEntity
import com.futureape.kanleme.data.repository.SwipeAction
import com.futureape.kanleme.ui.components.LocalMorphAnimationsEnabled
import com.futureape.kanleme.ui.components.LocalMorphOwner
import com.futureape.kanleme.ui.components.LocalMorphRegistry
import com.futureape.kanleme.ui.components.LocalMovingMorphPhoto
import com.futureape.kanleme.ui.components.LongImageViewer
import com.futureape.kanleme.ui.components.MorphPanel
import com.futureape.kanleme.ui.components.MorphPhoto
import com.futureape.kanleme.ui.components.isLongImageCandidate
import com.futureape.kanleme.ui.navigation.Destinations
import com.futureape.kanleme.ui.util.MotionPhotoPlaybackSource
import com.futureape.kanleme.ui.util.openPhotoInSystemGallery
import com.futureape.kanleme.ui.util.photoContentUri
import com.futureape.kanleme.ui.util.photoImageRequest
import com.futureape.kanleme.ui.util.resolveMotionPhotoPlaybackSource
import com.futureape.kanleme.ui.util.shareMedia
import com.futureape.kanleme.ui.viewmodel.KanlemeViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private data class ViewerPhotoLookup(val photo: PhotoEntity?)

@Composable
fun PhotoViewerScreen(
    viewModel: KanlemeViewModel,
    initialPhotoId: Long,
    onBack: () -> Unit,
    source: String? = null,
    similarGroupId: String? = null,
) {
    val lookup by remember(viewModel, initialPhotoId) {
        viewModel.observeViewablePhoto(initialPhotoId).map(::ViewerPhotoLookup)
    }.collectAsStateWithLifecycle(initialValue = null)
    val contextPhotos by remember(viewModel, source, similarGroupId, initialPhotoId) {
        when (source) {
            Destinations.PHOTO -> combine(viewModel.photoDeck, viewModel.photoDayMemoryWindow) { deck, memory ->
                if (deck.any { it.id == initialPhotoId }) deck else memory
            }
            Destinations.TIMELINE -> viewModel.timelinePhotos
            Destinations.PHOTO_HISTORY -> viewModel.cleanedPhotoHistory
            Destinations.TODAY -> viewModel.todayInHistoryPhotos
            Destinations.SIMILAR -> similarGroupId?.let { viewModel.similarGroupPhotos(it) } ?: flowOf(emptyList())
            else -> flowOf(emptyList())
        }
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val selected = lookup?.photo
    val photos = remember(selected, contextPhotos) { photoViewerPages(selected, contextPhotos) }
    var movingPhoto by remember { mutableStateOf<PhotoEntity?>(null) }
    var moveVisible by remember { mutableStateOf(false) }
    var removalRequested by remember(initialPhotoId) { mutableStateOf(false) }
    LaunchedEffect(lookup, removalRequested) {
        if (removalRequested && lookup != null && selected == null) onBack()
    }

    if (photos.isEmpty()) {
        PhotoViewerUnavailable(loading = lookup == null, onBack = onBack)
        return
    }

    val context = LocalContext.current
    val galleryScope = rememberCoroutineScope()
    var galleryLaunch by remember { mutableStateOf<Job?>(null) }
    PhotoViewerContent(
        photos = photos,
        initialPhotoId = initialPhotoId,
        onBack = onBack,
        onFavorite = { viewModel.onPhotoAction(it, SwipeAction.Favorite) },
        onExcludeFolder = { path ->
            viewModel.addExcludedFolder(path)
            if (source == Destinations.PHOTO) onBack()
        },
        onShare = { shareMedia(context, photoContentUri(it), it.mimeType.ifBlank { "image/*" }, it.displayName) },
        onMove = {
            movingPhoto = it
            moveVisible = true
        },
        onDelete = {
            removalRequested = it.id == initialPhotoId
            viewModel.onPhotoAction(it, SwipeAction.Delete)
        },
        onGallery = { photo ->
            if (galleryLaunch?.isActive != true) {
                galleryLaunch = galleryScope.launch { openPhotoInSystemGallery(context, photo) }
            }
        },
    )

    movingPhoto?.let { photo ->
        val folders by viewModel.photoFolders.collectAsStateWithLifecycle(initialValue = emptyList())
        MoveFolderSheet(
            currentPhoto = photo,
            visible = moveVisible,
            knownFolders = folders,
            onDismiss = { moveVisible = false },
            onClosed = { movingPhoto = null },
            onMove = { path ->
                viewModel.movePhotoToFolder(photo, path)
                moveVisible = false
            },
        )
    }
}

internal fun photoViewerPages(selected: PhotoEntity?, contextPhotos: List<PhotoEntity>): List<PhotoEntity> {
    if (selected == null) return emptyList()
    val position = contextPhotos.indexOfFirst { it.id == selected.id }
    if (position < 0) return listOf(selected)
    if (contextPhotos[position] == selected) return contextPhotos
    return contextPhotos.toMutableList().apply { set(position, selected) }
}

@Composable
private fun PhotoViewerUnavailable(loading: Boolean, onBack: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color.Black).safeDrawingPadding()) {
        ViewerBackButton(onBack, Modifier.align(Alignment.TopStart).padding(6.dp))
        if (loading) {
            CircularProgressIndicator(Modifier.align(Alignment.Center).size(28.dp), color = Color.White, strokeWidth = 2.dp)
        } else {
            Text(
                stringResource(R.string.viewer_photo_unavailable),
                color = Color.White,
                modifier = Modifier.align(Alignment.Center).padding(24.dp),
            )
        }
    }
}

@Composable
internal fun PhotoViewerContent(
    photos: List<PhotoEntity>,
    initialPhotoId: Long,
    onBack: () -> Unit,
    onFavorite: (PhotoEntity) -> Unit,
    onShare: (PhotoEntity) -> Unit,
    onMove: (PhotoEntity) -> Unit,
    onDelete: (PhotoEntity) -> Unit,
    onGallery: (PhotoEntity) -> Unit,
    onExcludeFolder: (String) -> Unit = {},
) {
    val startIndex = remember(initialPhotoId, photos) { photos.indexOfFirst { it.id == initialPhotoId }.coerceAtLeast(0) }
    val pager = rememberPagerState(initialPage = startIndex) { photos.size }
    val visibleId by remember(pager) {
        derivedStateOf {
            pager.layoutInfo.visiblePagesInfo.firstOrNull { it.index == pager.currentPage }?.key as? Long
        }
    }
    val currentPhoto = photos.getOrNull(pager.currentPage)?.takeIf { visibleId == null || it.id == visibleId }
        ?: photos.firstOrNull { it.id == visibleId }
    val toolbarPhoto = currentPhoto ?: photos[startIndex]
    val actionsEnabled = currentPhoto != null && !pager.isScrollInProgress

    var chromeVisible by rememberSaveable(initialPhotoId) { mutableStateOf(true) }
    var detailsPhoto by remember { mutableStateOf<PhotoEntity?>(null) }
    var excludePhoto by remember { mutableStateOf<PhotoEntity?>(null) }
    var zoomedPhotoId by remember { mutableStateOf<Long?>(null) }
    var headerHeight by remember { mutableIntStateOf(0) }
    var toolbarHeight by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val headerInset = if (chromeVisible) with(density) { headerHeight.toDp() } else 0.dp
    val toolbarInset = if (chromeVisible) with(density) { toolbarHeight.toDp() } else 0.dp
    val animations = LocalMorphAnimationsEnabled.current
    val registry = LocalMorphRegistry.current
    val owner = LocalMorphOwner.current
    val morphSource = registry?.originFor(owner)?.photo
    val returnOriginAvailable = currentPhoto?.id == initialPhotoId && zoomedPhotoId == null
    DisposableEffect(registry, owner, returnOriginAvailable) {
        registry?.setReturnOriginAvailable(owner, returnOriginAvailable)
        onDispose { registry?.setReturnOriginAvailable(owner, true) }
    }
    LaunchedEffect(currentPhoto?.id) {
        if (zoomedPhotoId != currentPhoto?.id) zoomedPhotoId = null
    }

    Box(Modifier.fillMaxSize().background(Color.Black).safeDrawingPadding()) {
        HorizontalPager(
            state = pager,
            key = { photos[it].id },
            userScrollEnabled = photos.size > 1 && zoomedPhotoId == null,
            modifier = Modifier.fillMaxSize().clipToBounds(),
        ) { page ->
            val photo = photos[page]
            ZoomableViewerPhoto(
                photo = photo,
                modifier = Modifier.fillMaxSize(),
                morphSource = morphSource?.takeIf { it.photoId == photo.id },
                showControls = chromeVisible,
                headerInset = headerInset,
                toolbarInset = toolbarInset,
                onPhotoTap = { chromeVisible = !chromeVisible },
                onExclude = { if (actionsEnabled && currentPhoto?.id == photo.id) excludePhoto = photo },
                onZoomChanged = { zoomed ->
                    if (page == pager.currentPage) zoomedPhotoId = photo.id.takeIf { zoomed }
                },
            )
        }

        androidx.compose.animation.AnimatedVisibility(
            visible = chromeVisible,
            modifier = Modifier.align(Alignment.TopCenter),
            enter = viewerChromeEnter(animations, Alignment.Top),
            exit = viewerChromeExit(animations, Alignment.Top),
        ) {
            PhotoViewerHeader(
                photo = toolbarPhoto,
                position = pager.currentPage.coerceIn(0, photos.lastIndex) + 1,
                total = photos.size,
                actionsEnabled = actionsEnabled,
                onBack = onBack,
                onMove = { currentPhoto?.let(onMove) },
                onExclude = { excludePhoto = currentPhoto },
                onDelete = { currentPhoto?.let(onDelete) },
                modifier = Modifier.onSizeChanged { headerHeight = it.height },
            )
        }

        androidx.compose.animation.AnimatedVisibility(
            visible = chromeVisible,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = viewerChromeEnter(animations, Alignment.Bottom),
            exit = viewerChromeExit(animations, Alignment.Bottom),
        ) {
            PhotoViewerToolbar(
                photo = toolbarPhoto,
                enabled = actionsEnabled,
                onFavorite = { currentPhoto?.let(onFavorite) },
                onShare = { currentPhoto?.let(onShare) },
                onDetails = { detailsPhoto = currentPhoto },
                onGallery = { currentPhoto?.let(onGallery) },
                modifier = Modifier.onSizeChanged { toolbarHeight = it.height },
            )
        }
    }

    detailsPhoto?.let { PhotoViewerDetails(it, onDismiss = { detailsPhoto = null }) }
    excludePhoto?.let {
        ExcludePhotoFolderDialog(it, onConfirm = { path ->
            excludePhoto = null
            onExcludeFolder(path)
        }, onDismiss = { excludePhoto = null })
    }
}

private fun viewerChromeEnter(animated: Boolean, edge: Alignment.Vertical): EnterTransition =
    if (animated) fadeIn(tween(180)) + slideInVertically(tween(210)) { if (edge == Alignment.Top) -it / 3 else it / 3 }
    else EnterTransition.None

private fun viewerChromeExit(animated: Boolean, edge: Alignment.Vertical): ExitTransition =
    if (animated) fadeOut(tween(150)) + slideOutVertically(tween(180)) { if (edge == Alignment.Top) -it / 3 else it / 3 }
    else ExitTransition.None

@Composable
private fun ZoomableViewerPhoto(
    photo: PhotoEntity,
    modifier: Modifier = Modifier,
    morphSource: MorphPhoto?,
    showControls: Boolean,
    headerInset: Dp,
    toolbarInset: Dp,
    onPhotoTap: () -> Unit,
    onExclude: () -> Unit,
    onZoomChanged: (Boolean) -> Unit,
) {
    var scale by remember(photo.id) { mutableStateOf(1f) }
    var offset by remember(photo.id) { mutableStateOf(Offset.Zero) }
    var containerSize by remember(photo.id) { mutableStateOf(IntSize.Zero) }
    var decodedSize by remember(photo.id, photo.uri) { mutableStateOf(IntSize(photo.width, photo.height)) }
    var loading by remember(photo.id, photo.uri) { mutableStateOf(true) }
    var attempt by remember(photo.id, photo.uri) { mutableIntStateOf(0) }
    val load = rememberPhotoLoad(photo, attempt)
    var zoomAnimation by remember(photo.id) { mutableStateOf<Job?>(null) }
    var motionSource by remember(photo.id) { mutableStateOf<MotionPhotoPlaybackSource.Ready?>(null) }
    var motionLoading by remember(photo.id) { mutableStateOf(false) }
    var motionError by remember(photo.id) { mutableStateOf<String?>(null) }
    var longPreviewFailed by remember(photo.id, photo.uri) { mutableStateOf(false) }
    var longPreviewZoomed by remember(photo.id, photo.uri) { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tap by rememberUpdatedState(onPhotoTap)
    val animations = LocalMorphAnimationsEnabled.current
    val toggleControlsLabel = stringResource(if (showControls) R.string.viewer_hide_controls else R.string.viewer_show_controls)
    val movingPhoto = LocalMovingMorphPhoto.current?.takeIf { it.photoId == photo.id }
    val canPlayMotion = (photo.isMotionPhoto || photo.motionPhotoNeedsDetection || photo.isSeparateVideo || !photo.motionVideoUri.isNullOrBlank()) && !photo.isGif
    val useLongPreview = !longPreviewFailed && !photo.isGif &&
        (morphSource?.usesRegionViewer ?: isLongImageCandidate(photo.width, photo.height, photo.mimeType))

    fun playMotion() {
        if (!canPlayMotion || motionLoading) return
        motionLoading = true
        motionError = null
        scope.launch {
            when (val source = resolveMotionPhotoPlaybackSource(context, photo)) {
                is MotionPhotoPlaybackSource.Ready -> motionSource = source
                is MotionPhotoPlaybackSource.Unavailable -> motionError = source.reason
            }
            motionLoading = false
        }
    }

    fun clampOffset(value: Offset, targetScale: Float): Offset {
        if (targetScale <= 1.01f || containerSize.width <= 0 || containerSize.height <= 0) return Offset.Zero
        val width = decodedSize.width.takeIf { it > 0 } ?: containerSize.width
        val height = decodedSize.height.takeIf { it > 0 } ?: containerSize.height
        val fit = minOf(containerSize.width.toFloat() / width, containerSize.height.toFloat() / height)
        val maxX = (width * fit * targetScale - containerSize.width).coerceAtLeast(0f) / 2f
        val maxY = (height * fit * targetScale - containerSize.height).coerceAtLeast(0f) / 2f
        return Offset(
            x = value.x.coerceIn(-maxX, maxX),
            y = value.y.coerceIn(-maxY, maxY),
        )
    }

    fun offsetAt(targetScale: Float, anchor: Offset, pan: Offset = Offset.Zero): Offset {
        val center = Offset(containerSize.width / 2f, containerSize.height / 2f)
        val pivot = if (anchor.isSpecified) anchor - center else Offset.Zero
        val ratio = targetScale / scale
        return clampOffset((offset - pivot) * ratio + pivot + pan, targetScale)
    }

    fun doubleTap(anchor: Offset) {
        zoomAnimation?.cancel()
        val target = if (scale > 1.01f) 1f else 2.5f
        val targetOffset = offsetAt(target, anchor)
        if (!animations) {
            scale = target
            offset = targetOffset
            return
        }
        val startScale = scale
        val startOffset = offset
        zoomAnimation = scope.launch {
            animate(0f, 1f, animationSpec = tween(210)) { fraction, _ ->
                scale = startScale + (target - startScale) * fraction
                offset = clampOffset(startOffset + (targetOffset - startOffset) * fraction, scale)
            }
        }
    }

    LaunchedEffect(containerSize, decodedSize) {
        offset = clampOffset(offset, scale)
    }

    LaunchedEffect(scale, motionSource, useLongPreview) {
        if (motionSource != null || !useLongPreview) {
            onZoomChanged(scale > 1.01f || motionSource != null)
        }
    }

    Box(
        modifier = modifier
            .onSizeChanged { containerSize = it }
            .semantics {
                if (motionSource == null) onClick(label = toggleControlsLabel) {
                    tap()
                    true
                }
            }
            .pointerInput(photo.id, motionSource, useLongPreview, canPlayMotion, animations) {
                if (motionSource == null && !useLongPreview) {
                    detectTapGestures(
                        onTap = { tap() },
                        onLongPress = if (canPlayMotion) ({ playMotion() }) else null,
                        onDoubleTap = { doubleTap(it) },
                    )
                }
            }
            .pointerInput(photo.id, motionSource, useLongPreview) {
                if (motionSource == null && !useLongPreview) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        var dragging = false
                        var pendingPan = Offset.Zero
                        do {
                            val event = awaitPointerEvent()
                            val pinch = event.changes.count { it.pressed } > 1
                            if (pinch || scale > 1.01f || dragging) {
                                val pan = event.calculatePan()
                                if (!dragging) pendingPan += pan
                                dragging = dragging || pinch || pendingPan.getDistance() > viewConfiguration.touchSlop
                                if (dragging && event.changes.any { it.positionChanged() }) {
                                    zoomAnimation?.cancel()
                                    val next = (scale * event.calculateZoom()).coerceIn(1f, 5f)
                                    offset = offsetAt(next, event.calculateCentroid(useCurrent = false), pan)
                                    scale = next
                                    event.changes.filter { it.positionChanged() }.forEach { it.consume() }
                                }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        val motion = motionSource
        if (motion != null) {
            MotionPhotoVideoPlayer(
                uri = motion.uri,
                modifier = Modifier.fillMaxSize(),
                headerInset = headerInset,
                onClose = { motionSource = null },
            )
        } else {
            if (useLongPreview) {
                LongImageViewer(
                    uri = photoContentUri(photo),
                    description = photo.displayName,
                    modifier = Modifier.fillMaxSize(),
                    mimeType = photo.mimeType,
                    topInset = 0.dp,
                    bottomInset = 0.dp,
                    onHorizontalPanChanged = { zoomed ->
                        longPreviewZoomed = zoomed
                        onZoomChanged(zoomed)
                    },
                    onLongPress = ::playMotion,
                    onTap = { tap() },
                    fallback = { LaunchedEffect(photo.id) { longPreviewFailed = true } },
                )
            } else {
                val request = remember(context, photo) { photoImageRequest(context, photo, "viewer_photo", 1440, 1920) }
                key(attempt) {
                    AsyncImage(
                        model = load.request(request),
                        contentDescription = photo.displayName,
                        placeholder = morphSource?.painter,
                        onLoading = { loading = true },
                        onSuccess = { state ->
                            loading = false
                            load.succeeded()
                            decodedSize = IntSize(state.result.image.width, state.result.image.height)
                        },
                        onError = {
                            load.failed(it.result.throwable)
                            loading = load.failure == null
                        },
                        modifier = Modifier.fillMaxSize().graphicsLayer {
                            alpha = if (movingPhoto?.isMoving?.invoke() == true) 0f else 1f
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        },
                        contentScale = ContentScale.Fit,
                    )
                }
                if (loading && morphSource?.painter == null) {
                    CircularProgressIndicator(Modifier.size(28.dp), color = Color.White, strokeWidth = 2.dp)
                }
                if (load.failure != null || load.thumbnailOnly) {
                    Column(
                        Modifier.align(if (load.thumbnailOnly) Alignment.BottomCenter else Alignment.Center)
                            .padding(top = headerInset, bottom = toolbarInset).padding(horizontal = 20.dp)
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (load.thumbnailOnly) {
                            ThumbnailNotice()
                        } else {
                            Text(stringResource(R.string.viewer_photo_unavailable), color = Color.White, style = MaterialTheme.typography.titleLarge)
                            Text(photo.displayName, color = Color.White)
                            Text(photo.exclusionPath.ifEmpty { stringResource(R.string.photo_unknown_path) }, color = Color.LightGray)
                            load.failure?.let { Text(stringResource(it), color = Color.LightGray) }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { attempt += 1 }) { Text(stringResource(R.string.viewer_retry_photo)) }
                            if (photo.exclusionPath.isNotEmpty()) {
                                TextButton(onClick = onExclude) { Text(stringResource(R.string.photo_exclude_folder)) }
                            }
                        }
                    }
                }
            }

            if (showControls && load.failure == null && !load.thumbnailOnly && canPlayMotion && scale <= 1.01f && (!useLongPreview || !longPreviewZoomed)) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = toolbarInset + 12.dp, start = 18.dp, end = 18.dp),
                    shape = RoundedCornerShape(999.dp),
                    color = Color.Black.copy(alpha = 0.78f),
                    contentColor = Color.White,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (motionLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text(stringResource(R.string.motion_preparing), style = MaterialTheme.typography.labelMedium)
                        } else {
                            FilledTonalIconButton(
                                onClick = ::playMotion,
                                modifier = Modifier.size(40.dp),
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = stringResource(R.string.a11y_play_motion))
                            }
                            Text(stringResource(R.string.motion_play_hint), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            motionError?.let { message ->
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = headerInset + 12.dp, start = 18.dp, end = 18.dp),
                    shape = RoundedCornerShape(22.dp),
                    color = Color.Black.copy(alpha = 0.78f),
                    contentColor = Color.White,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                ) {
                    Text(
                        text = message,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White,
                    )
                }
            }
        }
    }
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
private fun MotionPhotoVideoPlayer(
    uri: Uri,
    modifier: Modifier = Modifier,
    headerInset: Dp,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val player = remember(uri) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_OFF
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                true,
            )
            setHandleAudioBecomingNoisy(true)
            volume = 1f
            setMediaItem(MediaItem.fromUri(uri))
            prepare()
        }
    }
    val currentOnClose by rememberUpdatedState(onClose)
    DisposableEffect(player, lifecycle) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) currentOnClose()
            }
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> player.play()
                Lifecycle.Event.ON_PAUSE -> player.pause()
                else -> Unit
            }
        }
        player.addListener(listener)
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            player.removeListener(listener)
            player.release()
        }
    }

    Box(modifier.background(Color.Black)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    this.player = player
                }
            },
            update = { view -> view.player = player },
        )
        FilledTonalIconButton(
            onClick = onClose,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = headerInset + 8.dp, end = 12.dp)
                .size(48.dp),
        ) {
            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.a11y_close_motion))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MoveFolderSheet(
    currentPhoto: PhotoEntity,
    visible: Boolean,
    knownFolders: List<String>,
    onDismiss: () -> Unit,
    onClosed: () -> Unit,
    onMove: (String) -> Unit,
) {
    val presets = listOf(
        "Pictures/Kanleme/Favorites/",
        "Pictures/Kanleme/ToReview/",
        "DCIM/Kanleme/",
    )
    val options = (presets + knownFolders).distinct().filter { it.isNotBlank() }.take(12)
    var customPath by remember(currentPhoto.id) { mutableStateOf(currentPhoto.relativePath ?: "Pictures/Kanleme/Favorites/") }

    MorphPanel(visible = visible, background = MaterialTheme.colorScheme.surface, onDismiss = onDismiss, onClosed = onClosed,
        alignment = Alignment.BottomCenter, modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(stringResource(R.string.move_folder_title), style = MaterialTheme.typography.headlineSmall)
            Text(
                stringResource(R.string.move_folder_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            options.forEach { path ->
                TextButton(onClick = { onMove(path) }, modifier = Modifier.fillMaxWidth()) {
                    Text(path)
                }
            }
            OutlinedTextField(
                value = customPath,
                onValueChange = { customPath = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.move_folder_custom_path)) },
                singleLine = true,
            )
            Button(
                onClick = { onMove(customPath) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.move_folder_action))
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
