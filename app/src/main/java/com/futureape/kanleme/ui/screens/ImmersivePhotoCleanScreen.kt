package com.futureape.kanleme.ui.screens

import com.futureape.kanleme.ui.components.MorphOrigin
import com.futureape.kanleme.ui.components.MorphMotion
import com.futureape.kanleme.ui.components.LocalMorphAnimationsEnabled
import com.futureape.kanleme.ui.components.RetainedMorphOverlay
import com.futureape.kanleme.ui.components.morphAnchor
import com.futureape.kanleme.ui.util.pinchMorph
import com.futureape.kanleme.ui.util.MediaDayKeyCache
import com.futureape.kanleme.ui.util.PINCH_COMMIT_PROGRESS

import android.os.SystemClock
import androidx.compose.animation.Crossfade
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.staggeredgrid.LazyHorizontalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.futureape.kanleme.ui.components.useSideControls
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import coil3.compose.rememberAsyncImagePainter
import com.futureape.kanleme.data.local.PhotoEntity
import com.futureape.kanleme.data.repository.SwipeAction
import com.futureape.kanleme.R
import com.futureape.kanleme.ui.util.photoBackdropImageRequest
import com.futureape.kanleme.ui.util.photoDisplayAspectRatio
import com.futureape.kanleme.ui.util.photoImageRequest
import com.futureape.kanleme.ui.util.photoThumbnailImageRequest
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

internal data class PhotoCleanPreviewActions(
    val onProgressClick: () -> Unit,
    val onFilterClick: () -> Unit,
    val onInfoClick: () -> Unit,
)

// Keepix immersive photo cleaning visual path. Do not put legacy Liquid Glass UI in this file.
@Composable
internal fun ImmersivePhotoCleanContent(
    photos: List<PhotoEntity>,
    currentPhoto: PhotoEntity,
    settings: com.futureape.kanleme.data.settings.AppSettings,
    displayOptions: PhotoCleanDisplayOptions,
    mediaFilters: List<Pair<String, String>> = emptyList(),
    selectedMediaIndex: Int = 0,
    onMediaSelected: (Int) -> Unit = {},
    haptics: com.futureape.kanleme.ui.util.HapticKit,
    progressPercent: Int,
    remaining: Int,
    sessionActionCount: Int,
    undoAnimation: com.futureape.kanleme.ui.viewmodel.PhotoUndoAnimation?,
    onBack: () -> Unit,
    onOpenPhoto: (PhotoEntity) -> Unit,
    onSwipeFeedbackChanged: (PhotoSwipeFeedback) -> Unit,
    photoSwipeFeedback: () -> PhotoSwipeFeedback,
    onGuideTargetPositioned: (PhotoGuideTarget, Rect) -> Unit,
    onUndoAnimationConsumed: (Long) -> Unit,
    onActionCommitted: (SwipeAction) -> Unit = {},
    onAction: (PhotoEntity, SwipeAction, Float, Float) -> Boolean,
    onDeckExitFinished: () -> Unit,
    onShare: () -> Unit,
    onUndo: () -> Unit,
    onToggleFocus: () -> Unit,
    dateFilterLabel: String,
    onDateClick: () -> Unit,
    onFolderClick: () -> Unit,
    onExclude: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    previewActions: PhotoCleanPreviewActions? = null,
    contentPadding: PaddingValues? = null,
) {
    val focusMode = settings.photoFocusMode
    val runtimePolicy = settings.toPhotoCleanRuntimePolicy()
    val controlsAnimationMillis = if (runtimePolicy.animateEntry && LocalMorphAnimationsEnabled.current) 210 else 0
    Box(modifier.fillMaxSize().clipToBounds().background(Color.Black)) {
        if (runtimePolicy.showImmersiveBackground) {
            PhotoQueueBackdrop(currentPhoto)
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    listOf(
                        Color.Black.copy(alpha = 0.62f),
                        Color.Black.copy(alpha = 0.24f),
                        Color.Black.copy(alpha = 0.26f),
                        Color.Black.copy(alpha = 0.82f),
                    )
                )
            )
        )
        if (displayOptions.showGestureHint) {
            PhotoEdgeGlow(feedback = photoSwipeFeedback)
        }
        BoxWithConstraints(
            Modifier.fillMaxSize()
                .then(if (contentPadding != null) Modifier.padding(contentPadding) else Modifier.safeDrawingPadding())
                .padding(horizontal = 16.dp),
        ) {
            val compactHeight = maxHeight < 420.dp
            val showSideControls = useSideControls(maxWidth, maxHeight)
            val tablet = maxWidth >= 568.dp && !compactHeight
            val stageLimit = if (showSideControls || tablet) 1360.dp else 700.dp
            val decodeViewport = with(LocalDensity.current) {
                IntSize(minOf(maxWidth, stageLimit).roundToPx(), maxHeight.roundToPx())
            }
            val header: @Composable (Modifier) -> Unit = { widthModifier ->
                PhotoCleanHeader(
                    tablet = tablet,
                    displayOptions = displayOptions,
                    focusMode = focusMode,
                    progressPercent = progressPercent,
                    remaining = remaining,
                    mediaFilters = mediaFilters,
                    selectedMediaIndex = selectedMediaIndex,
                    dateFilterLabel = dateFilterLabel,
                    onBack = onBack,
                    onToggleFocus = onToggleFocus,
                    onMediaSelected = onMediaSelected,
                    onDateClick = onDateClick,
                    modifier = widthModifier.onGloballyPositioned {
                        onGuideTargetPositioned(PhotoGuideTarget.TopBar, it.boundsInRoot())
                    },
                    onProgressClick = previewActions?.onProgressClick,
                    onFilterClick = previewActions?.onFilterClick,
                    controlsAnimationMillis = controlsAnimationMillis,
                )
                if (runtimePolicy.showDiagnostics) {
                    PhotoDiagnosticHud(
                        previewCount = photos.size,
                        currentMediaId = currentPhoto.mediaStoreId,
                        remaining = remaining,
                        progressPercent = progressPercent,
                        modifier = widthModifier,
                    )
                }
            }
            val deck: @Composable (Modifier) -> Unit = { stageModifier ->
                PhotoDeckStage(
                    photos = photos,
                    settings = settings,
                    haptics = haptics,
                    modifier = stageModifier,
                    onOpen = onOpenPhoto,
                    onTopCardPositioned = { onGuideTargetPositioned(PhotoGuideTarget.PhotoCard, it) },
                    onSwipeFeedbackChanged = onSwipeFeedbackChanged,
                    undoAnimation = undoAnimation,
                    onUndoAnimationConsumed = onUndoAnimationConsumed,
                    onActionCommitted = onActionCommitted,
                    onExitFinished = onDeckExitFinished,
                    allowVerticalSwipes = previewActions == null,
                    decodeViewport = decodeViewport,
                    onAction = onAction,
                )
            }
            val currentDeck by rememberUpdatedState(deck)
            val movableDeck = remember { movableContentOf<Modifier> { currentDeck(it) } }
            val footer: @Composable (Modifier) -> Unit = { widthModifier ->
                AnimatedContent(
                    targetState = focusMode,
                    modifier = widthModifier,
                    transitionSpec = {
                        (fadeIn(tween(controlsAnimationMillis)) togetherWith fadeOut(tween(controlsAnimationMillis)))
                            .using(SizeTransform { _, _ -> tween(controlsAnimationMillis) })
                    },
                    label = "photo_clean_footer",
                ) { focused ->
                    PhotoCleanFooter(
                        photo = currentPhoto,
                        tablet = tablet,
                        onExclude = onExclude?.takeIf { focused == focusMode && currentPhoto.exclusionPath.isNotEmpty() },
                        displayOptions = displayOptions,
                        focusMode = focused,
                        inSidePanel = showSideControls,
                        swapShareAndUndo = settings.swapShareAndUndo,
                        undoEnabled = sessionActionCount > 0,
                        onShare = { if (focused == focusMode) onShare() },
                        onUndo = { if (focused == focusMode) onUndo() },
                        onFolderClick = { if (focused == focusMode) onFolderClick() },
                        onInfoPositioned = { bounds ->
                            if (focused == focusMode) {
                                onGuideTargetPositioned(PhotoGuideTarget.BottomInfo, bounds)
                                if (displayOptions.showFolderChips) {
                                    onGuideTargetPositioned(PhotoGuideTarget.AlbumButton, bounds)
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().then(
                            if (focused == focusMode) Modifier else Modifier.clearAndSetSemantics {},
                        ),
                        onInfoClick = previewActions?.onInfoClick?.takeIf { focused == focusMode },
                    )
                }
            }
            val verticalPadding = if (compactHeight) 6.dp else 10.dp
            if (tablet) {
                val edge = (maxWidth * 0.032f).coerceIn(10.dp, 48.dp)
                Column(
                    Modifier.align(Alignment.Center).widthIn(max = stageLimit).fillMaxSize()
                        .padding(top = 14.dp, bottom = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    header(Modifier.fillMaxWidth().padding(horizontal = edge).zIndex(1f))
                    movableDeck(Modifier.fillMaxWidth().weight(1f))
                    footer(Modifier.widthIn(max = 512.dp).fillMaxWidth().zIndex(1f))
                }
            } else if (showSideControls) {
                val fullSideWidth = (maxWidth * (if (compactHeight) 0.46f else 0.34f)).coerceIn(300.dp, 416.dp)
                val sideWidth by animateDpAsState(
                    targetValue = if (focusMode) 192.dp else fullSideWidth,
                    animationSpec = tween(controlsAnimationMillis),
                    label = "photo_clean_side_width",
                )
                Row(
                    Modifier.align(Alignment.Center).widthIn(max = stageLimit).fillMaxSize().padding(vertical = verticalPadding),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    movableDeck(Modifier.weight(1f).fillMaxHeight())
                    Column(
                        Modifier.width(sideWidth).zIndex(1f).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        header(Modifier.fillMaxWidth())
                        footer(Modifier.fillMaxWidth())
                    }
                }
            } else {
                val contentWidth = Modifier.widthIn(max = stageLimit).fillMaxWidth()
                Column(
                    Modifier.fillMaxSize().padding(vertical = verticalPadding),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    header(contentWidth.zIndex(1f))
                    movableDeck(contentWidth.weight(1f))
                    footer(contentWidth.zIndex(1f))
                }
            }
        }
    }
}

@Composable
internal fun PhotoQueueBackdrop(
    photo: PhotoEntity,
    blurRadius: Dp = 30.dp,
    zoom: Float = 1.10f,
    opacity: Float = 0.70f,
) {
    val context = LocalContext.current
    val downsample = 4f
    val radiusPx = with(LocalDensity.current) { blurRadius.toPx() / downsample }
    val blur = remember(radiusPx) { BlurEffect(radiusPx, radiusPx, TileMode.Clamp) }
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        // Apply blur to the smaller layer before scaling it to cover the window.
        Crossfade(
            targetState = photo,
            modifier = Modifier
                .size(maxWidth / downsample, maxHeight / downsample)
                .graphicsLayer {
                    scaleX = downsample * zoom
                    scaleY = scaleX
                    alpha = opacity
                    renderEffect = blur
                },
            animationSpec = tween(260, easing = FastOutSlowInEasing),
            label = "keepix_photo_background",
        ) { current ->
            val model = remember(current.id, current.updatedAt) { photoBackdropImageRequest(context, current) }
            AsyncImage(
                model = model,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

@Composable
private fun PhotoDiagnosticHud(
    previewCount: Int,
    currentMediaId: Long,
    remaining: Int,
    progressPercent: Int,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = Color.Black.copy(alpha = 0.56f),
        border = BorderStroke(1.dp, Color(0xFF8CB8FF).copy(alpha = 0.62f)),
    ) {
        Text(
            text = stringResource(
                R.string.photo_diagnostic_hud,
                previewCount,
                currentMediaId,
                remaining,
                progressPercent,
            ),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.90f),
            maxLines = 1,
        )
    }
}

@Composable
internal fun KeepixDayMemoryOverlay(
    visible: Boolean,
    currentPhoto: PhotoEntity,
    photos: List<PhotoEntity>,
    entryProgress: Float = 1f,
    entryActive: Boolean = false,
    morphSource: MorphOrigin? = null,
    onClosed: () -> Unit = {},
    onDismiss: () -> Unit,
    onOpen: (PhotoEntity) -> Unit,
    onDelete: (PhotoEntity) -> Unit,
    onUndo: () -> Unit,
    onApply: (String) -> Unit,
) {
    val context = LocalContext.current
    val photoWindow = remember(currentPhoto.id, photos) { buildMemoryPhotoWindow(currentPhoto, photos) }
    var editedPhotos by remember(currentPhoto.id) { mutableStateOf<List<PhotoEntity>?>(null) }
    val memoryPhotos = editedPhotos ?: photoWindow
    var lastDeletedMemory by remember(currentPhoto.id) { mutableStateOf<DeletedMemoryPhoto?>(null) }
    var restoringPhotoId by remember(currentPhoto.id) { mutableStateOf<Long?>(null) }
    var memoryPlacementSequence by remember(currentPhoto.id) { mutableStateOf(0L) }
    var requestedMemoryScrollIndex by remember(currentPhoto.id) { mutableStateOf<Int?>(null) }
    val suppressMemoryOpenUntil = remember(currentPhoto.id) { mutableLongStateOf(0L) }
    LaunchedEffect(visible, currentPhoto.id, photos) {
        if (visible) {
            suppressMemoryOpenUntil.longValue = SystemClock.uptimeMillis() + 120L
        }
    }
    LaunchedEffect(restoringPhotoId) {
        if (restoringPhotoId != null) {
            kotlinx.coroutines.delay(360)
            restoringPhotoId = null
        }
    }
    val initialPhotoIndex = remember(currentPhoto.id, memoryPhotos) {
        memoryPhotos.indexOfFirst { it.id == currentPhoto.id }.coerceAtLeast(0)
    }
    var denseGrid by remember(currentPhoto.id) { mutableStateOf(false) }
    var previewDenseGrid by remember(currentPhoto.id) { mutableStateOf<Boolean?>(null) }
    var returnMorphProgress by remember(currentPhoto.id) { mutableStateOf<Float?>(null) }
    val rowCount = if (!entryActive && (previewDenseGrid ?: denseGrid)) 3 else 2
    RetainedMorphOverlay(
        visible = visible,
        source = morphSource,
        gestureProgress = if (entryActive) entryProgress else returnMorphProgress,
        onDismiss = onDismiss,
        onClosed = {
            editedPhotos = null
            lastDeletedMemory = null
            restoringPhotoId = null
            requestedMemoryScrollIndex = null
            denseGrid = false
            previewDenseGrid = null
            returnMorphProgress = null
            onClosed()
        },
        duration = 560,
        easing = FastOutSlowInEasing,
    ) { origin, progress ->
        val memoryScope = rememberCoroutineScope()
        val memoryGridState = androidx.compose.runtime.key(currentPhoto.id) {
            rememberLazyStaggeredGridState(initialFirstVisibleItemIndex = initialPhotoIndex)
        }
        val memoryGridIsScrolling by remember(memoryGridState) {
            derivedStateOf { memoryGridState.isScrollInProgress }
        }
        var showingSourceDay by remember(currentPhoto.id) { mutableStateOf(true) }
        val memoryScroll = remember(currentPhoto.id) {
            object : NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    if (source == NestedScrollSource.UserInput && available.x != 0f) showingSourceDay = false
                    return Offset.Zero
                }
            }
        }
        val selectedPhotoIndex by remember(memoryGridState, memoryPhotos) {
            derivedStateOf {
                val visibleItems = memoryGridState.layoutInfo.visibleItemsInfo
                if (showingSourceDay || visibleItems.isEmpty()) {
                    initialPhotoIndex
                } else {
                    val viewportCenter = (memoryGridState.layoutInfo.viewportStartOffset + memoryGridState.layoutInfo.viewportEndOffset) / 2
                    visibleItems
                        .minByOrNull { item -> abs(item.offset.x + item.size.width / 2 - viewportCenter) }
                        ?.index
                        ?: initialPhotoIndex
                }.coerceIn(0, memoryPhotos.lastIndex.coerceAtLeast(0))
            }
        }
        val selectedPhoto = memoryPhotos.getOrNull(selectedPhotoIndex) ?: currentPhoto
        val memoryDayKeyById = remember(memoryPhotos) { memoryPhotos.associate { it.id to memoryDayKey(it) } }
        val selectedDayKey = memoryDayKeyById[selectedPhoto.id] ?: memoryDayKey(selectedPhoto)
        val memoryDayKeys = remember(memoryPhotos, memoryDayKeyById) {
            memoryPhotos.mapNotNull { memoryDayKeyById[it.id] }.distinct()
        }
        val memoryFirstIndexByDayKey = remember(memoryPhotos, memoryDayKeyById) {
            buildMap {
                memoryPhotos.forEachIndexed { index, photo ->
                    val key = memoryDayKeyById[photo.id] ?: return@forEachIndexed
                    if (!containsKey(key)) put(key, index)
                }
            }
        }
        val memoryDayRanges = remember(memoryPhotos, memoryDayKeys, memoryFirstIndexByDayKey) {
            memoryDayKeys.mapIndexedNotNull { index, key ->
                val startIndex = memoryFirstIndexByDayKey[key] ?: return@mapIndexedNotNull null
                val nextKey = memoryDayKeys.getOrNull(index + 1)
                val endExclusive = nextKey?.let(memoryFirstIndexByDayKey::get) ?: memoryPhotos.size
                MemoryDayRange(
                    startIndex = startIndex,
                    endExclusive = endExclusive.coerceAtLeast(startIndex + 1),
                )
            }
        }
        var lastDensityScrollIndex by remember(currentPhoto.id, memoryPhotos.size, rowCount) { mutableStateOf(-1) }
        val densityScrollJob = remember(currentPhoto.id) { arrayOf<Job?>(null) }
        LaunchedEffect(memoryGridState) {
            snapshotFlow { memoryGridState.isScrollInProgress }.collect { scrolling ->
                if (scrolling) {
                    suppressMemoryOpenUntil.longValue = SystemClock.uptimeMillis() + 120L
                }
            }
        }
        val scrollProgress = memoryProgressForIndex(selectedPhotoIndex, memoryDayRanges)
        var hostBounds by remember { mutableStateOf(Rect.Zero) }
        var gridBounds by remember { mutableStateOf(Rect.Zero) }
        var originTileBounds by remember(currentPhoto.id) { mutableStateOf(Rect.Zero) }
        val originTileOnScreen by remember(memoryGridState, currentPhoto.id) {
            derivedStateOf { memoryGridState.layoutInfo.visibleItemsInfo.any { it.key == currentPhoto.id } }
        }
        val source = origin?.takeIf { !it.bounds.isEmpty && it.bounds.overlaps(hostBounds) }
        val heroTarget = originTileBounds.takeIf {
            originTileOnScreen && !it.isEmpty && gridBounds.contains(it.center)
        }
        val interactive by remember(progress, visible) { derivedStateOf { visible && progress() >= 0.94f } }
        val chromeAlpha = { ((progress() - 0.32f) / 0.58f).coerceIn(0f, 1f) }
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(30f)
                .onGloballyPositioned { hostBounds = it.boundsInRoot() }
                .drawBehind { drawRect(Color.Black, alpha = progress()) }
                .statusBarsPadding()
                .padding(horizontal = 18.dp, vertical = 12.dp)
                .then(if (interactive) Modifier else Modifier.clearAndSetSemantics {})
                .pointerInput(interactive) {
                    if (!interactive) awaitPointerEventScope {
                        while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                    }
                }
                .pinchMorph(
                    key = currentPhoto.id to denseGrid,
                    enabled = visible && !entryActive,
                    opening = false,
                    onProgress = { pinchProgress, _ ->
                        if (denseGrid) previewDenseGrid = pinchProgress < PINCH_COMMIT_PROGRESS
                        else returnMorphProgress = 1f - pinchProgress
                    },
                    onFinish = { commit ->
                        previewDenseGrid = null
                        returnMorphProgress = null
                        if (commit) {
                            if (denseGrid) denseGrid = false else onDismiss()
                        }
                    },
                    onOppositeProgress = if (denseGrid) null else { pinchProgress ->
                        previewDenseGrid = pinchProgress >= PINCH_COMMIT_PROGRESS
                    },
                    onOppositeFinish = if (denseGrid) null else { commit ->
                        previewDenseGrid = null
                        if (commit) denseGrid = true
                    },
                ),
        ) {
            val compactHeight = maxHeight < 450.dp
            Row(
                modifier = Modifier.fillMaxWidth().zIndex(2f).graphicsLayer { alpha = chromeAlpha() },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                KeepixRoundButton(
                    icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = stringResource(R.string.a11y_back),
                    onClick = onDismiss,
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        stringResource(R.string.immersive_day_memory_return),
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White.copy(alpha = 0.72f),
                        fontWeight = FontWeight.Bold,
                    )
                    Text(selectedDayKey.replace("-", "/"), style = MaterialTheme.typography.headlineMedium, color = Color.White, fontWeight = FontWeight.Black)
                }
                KeepixRoundButton(
                    icon = Icons.Rounded.Check,
                    contentDescription = stringResource(R.string.a11y_apply_day_memory),
                    onClick = { onApply("d:" + selectedDayKey) },
                )
            }
            BoxWithConstraints(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxSize()
                    .padding(top = if (compactHeight) 54.dp else 84.dp, bottom = if (compactHeight) 74.dp else 122.dp)
                    .onGloballyPositioned { gridBounds = it.boundsInRoot() },
            ) {
                val density = LocalDensity.current
                val gap = 10.dp
                val rowHeight by animateDpAsState(
                    targetValue = ((maxHeight - gap * (rowCount - 1)) / rowCount).coerceAtLeast(1.dp),
                    animationSpec = tween(220, easing = FastOutSlowInEasing),
                    label = "day_memory_row_height",
                )
                LaunchedEffect(visible, currentPhoto.id, initialPhotoIndex, memoryPhotos.size) {
                    if (!visible || memoryPhotos.isEmpty() || editedPhotos != null) return@LaunchedEffect
                    memoryGridState.scrollToItem(initialPhotoIndex)
                    withFrameNanos { }
                    if (memoryGridState.isScrollInProgress) return@LaunchedEffect
                    val layoutInfo = memoryGridState.layoutInfo
                    val itemInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.index == initialPhotoIndex }
                    if (itemInfo != null) {
                        val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2f
                        val itemCenter = itemInfo.offset.x + itemInfo.size.width / 2f
                        val delta = itemCenter - viewportCenter
                        if (abs(delta) > with(density) { 2.dp.toPx() } && !memoryGridState.isScrollInProgress) {
                            memoryGridState.scrollBy(delta)
                        }
                    }
                }
                LaunchedEffect(requestedMemoryScrollIndex, rowCount, memoryPhotos.size) {
                    val requestedIndex = requestedMemoryScrollIndex ?: return@LaunchedEffect
                    if (memoryPhotos.isEmpty()) {
                        requestedMemoryScrollIndex = null
                        return@LaunchedEffect
                    }
                    suppressMemoryOpenUntil.longValue = SystemClock.uptimeMillis() + 120L
                    val targetIndex = requestedIndex.coerceIn(0, memoryPhotos.lastIndex)
                    val scrollIndex = (targetIndex - rowCount * 2).coerceAtLeast(0)
                    memoryGridState.animateScrollToItem(scrollIndex)
                    requestedMemoryScrollIndex = null
                }
                LazyHorizontalStaggeredGrid(
                    rows = StaggeredGridCells.Fixed(rowCount),
                    state = memoryGridState,
                    modifier = Modifier
                        .fillMaxSize()
                        .nestedScroll(memoryScroll),
                    contentPadding = PaddingValues(horizontal = maxWidth * 0.42f),
                    horizontalItemSpacing = gap,
                    verticalArrangement = Arrangement.spacedBy(gap),
                ) {
                    itemsIndexed(memoryPhotos, key = { _, photo -> photo.id }) { _, photo ->
                        val photoHeight = rowHeight
                        val photoWidth = photoHeight * memoryPhotoAspectRatio(photo)
                        KeepixMemoryGridPhoto(
                            context = context,
                            photo = photo,
                            restoring = restoringPhotoId == photo.id,
                            placementAnimationKey = memoryPlacementSequence,
                            placementAnimationsEnabled = memoryPlacementSequence > 0L && !memoryGridIsScrolling,
                            openSuppressedUntilMillis = suppressMemoryOpenUntil.longValue,
                            transitionProgress = progress,
                            transitionViewport = gridBounds,
                            transitionCenter = Offset(heroTarget?.center?.x ?: gridBounds.center.x, gridBounds.center.y),
                            isTransitionHero = photo.id == currentPhoto.id && source != null && heroTarget != null,
                            onPositioned = if (photo.id == currentPhoto.id) {
                                { originTileBounds = it }
                            } else null,
                            modifier = Modifier
                                .width(photoWidth)
                                .fillMaxHeight(),
                            onOpen = onOpen,
                            onDelete = { _ ->
                                val index = memoryPhotos.indexOfFirst { it.id == photo.id }
                                if (index >= 0) {
                                    lastDeletedMemory = DeletedMemoryPhoto(photo = photo, index = index)
                                    showingSourceDay = false
                                    memoryPlacementSequence += 1L
                                    editedPhotos = memoryPhotos.filterNot { it.id == photo.id }
                                    suppressMemoryOpenUntil.longValue = SystemClock.uptimeMillis() + 160L
                                }
                                onDelete(photo)
                            },
                        )
                    }
                }
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 14.dp)
                    .fillMaxWidth()
                    .graphicsLayer { alpha = chromeAlpha() },
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(999.dp),
                    color = Color.Transparent,
                    contentColor = Color.White,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        KeepixRoundButton(
                            icon = Icons.Rounded.Swipe,
                            contentDescription = stringResource(R.string.a11y_memory_jump),
                            onClick = {
                                showingSourceDay = lastDeletedMemory == null
                                requestedMemoryScrollIndex = lastDeletedMemory
                                    ?.index
                                    ?.coerceIn(0, memoryPhotos.lastIndex.coerceAtLeast(0))
                                    ?: initialPhotoIndex
                            },
                        )
                        Surface(
                            modifier = Modifier.weight(1f).height(54.dp),
                            shape = RoundedCornerShape(999.dp),
                            color = Color.White.copy(alpha = 0.10f),
                            contentColor = Color.White,
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                        ) {
                            KeepixMemoryDensityBar(
                                total = memoryPhotos.size.coerceIn(28, 180),
                                progress = scrollProgress,
                                onDragStateChange = { dragging ->
                                    if (dragging) {
                                        suppressMemoryOpenUntil.longValue = SystemClock.uptimeMillis() + 120L
                                    }
                                },
                                onSelect = { fraction ->
                                    showingSourceDay = false
                                    suppressMemoryOpenUntil.longValue = SystemClock.uptimeMillis() + 120L
                                    val targetIndex = memoryIndexForProgress(fraction, memoryDayRanges, initialPhotoIndex)
                                    val scrollIndex = (targetIndex - rowCount * 2).coerceAtLeast(0)
                                    if (scrollIndex != lastDensityScrollIndex) {
                                        lastDensityScrollIndex = scrollIndex
                                        densityScrollJob[0]?.cancel()
                                        densityScrollJob[0] = memoryScope.launch {
                                            memoryGridState.scrollToItem(scrollIndex)
                                        }
                                    }
                                },
                            )
                        }
                        KeepixRoundButton(
                            icon = Icons.AutoMirrored.Rounded.Undo,
                            contentDescription = stringResource(R.string.action_undo),
                            onClick = {
                                val deleted = lastDeletedMemory
                                if (deleted != null && memoryPhotos.none { it.id == deleted.photo.id }) {
                                    val insertAt = deleted.index.coerceIn(0, memoryPhotos.size)
                                    memoryPlacementSequence += 1L
                                    editedPhotos = memoryPhotos.toMutableList().apply { add(insertAt, deleted.photo) }
                                    restoringPhotoId = deleted.photo.id
                                    requestedMemoryScrollIndex = insertAt
                                    suppressMemoryOpenUntil.longValue = SystemClock.uptimeMillis() + 160L
                                    lastDeletedMemory = null
                                }
                                onUndo()
                            },
                        )
                    }
                }
            }
        }
        if (source != null) {
            DayMemoryHero(currentPhoto, source, heroTarget, hostBounds, progress, Modifier.fillMaxSize().zIndex(31f))
        }
    }
}

@Composable
private fun DayMemoryHero(
    photo: PhotoEntity,
    origin: MorphOrigin,
    tile: Rect?,
    host: Rect,
    progress: () -> Float,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val sharedPainter = origin.photo?.painter?.takeIf { origin.photo.photoId == photo.id }
    val painter = sharedPainter ?: rememberAsyncImagePainter(
        remember(context, photo.mediaStoreId, photo.updatedAt) {
            photoImageRequest(context, photo, "photo_fit", 1080, 1440)
        },
    )
    Box(modifier.drawWithCache {
        val available = origin.bounds.translate(-host.topLeft)
        val sourceAspect = origin.photo?.decodedSize?.let { it.width / it.height } ?: origin.imageAspectRatio
        val source = if (origin.imageAspectRatio != null && sourceAspect != null && sourceAspect > 0f) {
            val width = minOf(available.width, available.height * sourceAspect)
            val halfSize = Offset(width / 2f, width / sourceAspect / 2f)
            Rect(available.center - halfSize, available.center + halfSize)
        } else available
        val target = tile?.translate(-host.topLeft) ?: Rect(
            center = source.center,
            radius = minOf(source.width, source.height) * 0.24f,
        )
        val path = Path()
        onDrawBehind {
            val p = progress().coerceIn(0f, 1f)
            if (p >= 1f) return@onDrawBehind
            val alpha = if (tile == null) (1f - p / 0.82f).coerceIn(0f, 1f) else 1f
            val rect = MorphMotion.bounds(source, target, p)
            val radius = origin.cornerRadius.toPx() * (1f - p) + 14.dp.toPx() * p
            path.reset()
            path.addRoundRect(RoundRect(rect, CornerRadius(radius)))
            val intrinsic = painter.intrinsicSize
            val imageSize = if (intrinsic.isSpecified && intrinsic.width > 0f && intrinsic.height > 0f &&
                intrinsic.width.isFinite() && intrinsic.height.isFinite()
            ) {
                val scale = ContentScale.Crop.computeScaleFactor(intrinsic, rect.size)
                Size(intrinsic.width * scale.scaleX, intrinsic.height * scale.scaleY)
            } else rect.size
            rotate(origin.rotation * (1f - p), rect.center) {
                clipPath(path) {
                    drawRect(Color.Black, rect.topLeft, rect.size, alpha = alpha)
                    translate(rect.center.x - imageSize.width / 2f, rect.center.y - imageSize.height / 2f) {
                        with(painter) { draw(imageSize, alpha = alpha) }
                    }
                }
            }
        }
    })
}

@Composable
private fun KeepixMemoryGridPhoto(
    context: android.content.Context,
    photo: PhotoEntity,
    restoring: Boolean,
    placementAnimationKey: Long,
    placementAnimationsEnabled: Boolean,
    openSuppressedUntilMillis: Long,
    transitionProgress: () -> Float,
    transitionViewport: Rect,
    transitionCenter: Offset,
    isTransitionHero: Boolean,
    onPositioned: ((Rect) -> Unit)?,
    modifier: Modifier,
    onOpen: (PhotoEntity) -> Unit,
    onDelete: (PhotoEntity) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var dragY by remember(photo.id) { mutableStateOf(0f) }
    var dismissed by remember(photo.id) { mutableStateOf(false) }
    var deleteDispatched by remember(photo.id) { mutableStateOf(false) }
    var lastPosition by remember(photo.id) { mutableStateOf<Offset?>(null) }
    var lastPlacementAnimationKey by remember(photo.id) { mutableStateOf(placementAnimationKey) }
    val placementX = remember(photo.id) { Animatable(0f) }
    val placementY = remember(photo.id) { Animatable(0f) }
    val restoreY = remember(photo.id) { Animatable(0f) }
    val restoreAlpha = remember(photo.id) { Animatable(1f) }
    val latestOpenDeadline by rememberUpdatedState(openSuppressedUntilMillis)
    LaunchedEffect(restoring, photo.id) {
        if (restoring) {
            restoreY.snapTo(-640f)
            restoreAlpha.snapTo(0f)
            launch { restoreY.animateTo(0f, animationSpec = tween(280, easing = FastOutSlowInEasing)) }
            launch { restoreAlpha.animateTo(1f, animationSpec = tween(220, easing = FastOutSlowInEasing)) }
        }
    }
    val animatedY by animateFloatAsState(
        targetValue = if (dismissed) -920f else dragY,
        animationSpec = if (dismissed || dragY == 0f) tween(240, easing = FastOutSlowInEasing) else tween(0),
        label = "day_memory_photo_y",
    )
    val animatedAlpha by animateFloatAsState(
        targetValue = if (dismissed) 0f else 1f,
        animationSpec = tween(210, easing = FastOutSlowInEasing),
        label = "day_memory_photo_alpha",
    )
    val scale = 1f - abs(animatedY / 900f).coerceIn(0f, 0.055f)
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .onGloballyPositioned { coordinates ->
                val next = coordinates.positionInRoot()
                onPositioned?.invoke(Rect(next, Size(coordinates.size.width.toFloat(), coordinates.size.height.toFloat())))
                val previous = lastPosition
                if (previous != null && !dismissed && lastPlacementAnimationKey != placementAnimationKey) {
                    if (placementAnimationsEnabled) {
                        val dx = previous.x - next.x
                        val dy = previous.y - next.y
                        if (abs(dx) > 0.5f || abs(dy) > 0.5f) {
                            scope.launch {
                                placementX.snapTo(dx)
                                placementX.animateTo(0f, animationSpec = tween(260, easing = FastOutSlowInEasing))
                            }
                            scope.launch {
                                placementY.snapTo(dy)
                                placementY.animateTo(0f, animationSpec = tween(260, easing = FastOutSlowInEasing))
                            }
                        }
                    } else {
                        scope.launch {
                            placementX.snapTo(0f)
                            placementY.snapTo(0f)
                        }
                    }
                    lastPlacementAnimationKey = placementAnimationKey
                }
                lastPosition = next
            }
            .graphicsLayer {
                val progress = transitionProgress()
                val remaining = 1f - progress
                val scatter = if (isTransitionHero || remaining <= 0f) Offset.Zero else {
                    val tileCenter = (lastPosition ?: transitionCenter) + Offset(size.width / 2f, size.height / 2f)
                    val direction = tileCenter - transitionCenter
                    val unit = direction / direction.getDistance().coerceAtLeast(1f)
                    Offset(unit.x * transitionViewport.width * 0.65f, unit.y * transitionViewport.height * 0.73f) * remaining
                }
                translationX = placementX.value + scatter.x
                translationY = animatedY + placementY.value + restoreY.value + scatter.y
                val transitionAlpha = if (isTransitionHero) {
                    if (progress >= 0.96f) 1f else 0f
                } else (progress / 0.70f).coerceIn(0f, 1f)
                alpha = animatedAlpha * restoreAlpha.value * transitionAlpha
                scaleX = if (isTransitionHero) scale else scale * (1f - remaining * 0.19f)
                scaleY = scaleX
            }
            .clip(shape)
                .morphAnchor("memory-photo:" + photo.id, image = photo.uri)
                .pointerInput(photo.id) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val gestureStartedSuppressed = SystemClock.uptimeMillis() < latestOpenDeadline
                    var totalX = 0f
                    var totalY = 0f
                    var deleting = false
                    var cancelledTap = gestureStartedSuppressed
                    var consumedByParent = false
                    val slop = viewConfiguration.touchSlop
                    val openSlop = (slop * 0.72f).coerceAtLeast(10f)
                    val deleteThreshold = maxOf(260f, size.height * 0.36f)
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.changes.count { it.pressed } > 1) {
                            cancelledTap = true
                            break
                        }
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (change.changedToUpIgnoreConsumed()) break
                        if (change.isConsumed) {
                            consumedByParent = true
                            cancelledTap = true
                        }
                        val delta = change.positionChange()
                        totalX += delta.x
                        totalY += delta.y
                        if (!deleting) {
                            if (maxOf(abs(totalX), abs(totalY)) > openSlop) {
                                cancelledTap = true
                            }
                            if (abs(totalX) > slop * 0.82f && abs(totalX) > abs(totalY) * 1.05f) {
                                cancelledTap = true
                                break
                            }
                            deleting = totalY < -slop * 1.10f && abs(totalY) > abs(totalX) * 1.45f
                        }
                        if (deleting) {
                            change.consume()
                            dragY = (dragY + delta.y).coerceAtMost(0f)
                        }
                    }
                    if (deleting && dragY < -deleteThreshold && !deleteDispatched) {
                        deleteDispatched = true
                        dismissed = true
                        scope.launch {
                            kotlinx.coroutines.delay(230)
                            onDelete(photo)
                        }
                    } else if (
                        !cancelledTap &&
                        !consumedByParent &&
                        maxOf(abs(totalX), abs(totalY)) <= openSlop &&
                        SystemClock.uptimeMillis() >= latestOpenDeadline
                    ) {
                        onOpen(photo)
                    } else {
                        dragY = 0f
                    }
                }
            }
    ) {
        val thumbnailModel = remember(photo.mediaStoreId, photo.updatedAt) {
            photoThumbnailImageRequest(context, photo)
        }
        AsyncImage(
            model = thumbnailModel,
            contentDescription = photo.displayName,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
    }
}

private const val MEMORY_PHOTO_WINDOW_DAY_COUNT = 7

private data class DeletedMemoryPhoto(
    val photo: PhotoEntity,
    val index: Int,
)

private data class MemoryDayRange(
    val startIndex: Int,
    val endExclusive: Int,
)

private fun buildMemoryPhotoWindow(currentPhoto: PhotoEntity, photos: List<PhotoEntity>): List<PhotoEntity> {
    val sorted = (photos + currentPhoto)
        .distinctBy { it.id }
        .sortedBy { memoryItemMillis(it) }
    if (sorted.isEmpty()) return listOf(currentPhoto)
    val dayKeys = sorted.map(::memoryDayKey).distinct()
    val currentDayKey = memoryDayKey(currentPhoto)
    val currentDayIndex = dayKeys.indexOf(currentDayKey)
        .takeIf { it >= 0 }
        ?: dayKeys.indexOfFirst { it >= currentDayKey }.takeIf { it >= 0 }
        ?: 0
    val halfWindow = MEMORY_PHOTO_WINDOW_DAY_COUNT / 2
    val firstStart = (currentDayIndex - halfWindow).coerceAtLeast(0)
    val firstEnd = (firstStart + MEMORY_PHOTO_WINDOW_DAY_COUNT).coerceAtMost(dayKeys.size)
    val start = (firstEnd - MEMORY_PHOTO_WINDOW_DAY_COUNT).coerceAtLeast(0)
    val selectedDayKeys = dayKeys.subList(start, firstEnd).toSet()
    return sorted.filter { memoryDayKey(it) in selectedDayKeys }.ifEmpty { listOf(currentPhoto) }
}

private fun memoryProgressForIndex(index: Int, ranges: List<MemoryDayRange>): Float {
    if (ranges.isEmpty()) return 0.5f
    val rangeIndex = ranges.indexOfLast { index >= it.startIndex }
        .coerceIn(0, ranges.lastIndex)
    val range = ranges[rangeIndex]
    val span = (range.endExclusive - range.startIndex).coerceAtLeast(1)
    val intraDay = if (span <= 1) {
        0.5f
    } else {
        ((index - range.startIndex).toFloat() / (span - 1).toFloat()).coerceIn(0f, 1f)
    }
    return ((rangeIndex.toFloat() + intraDay) / ranges.size.toFloat()).coerceIn(0f, 1f)
}

private fun memoryIndexForProgress(progress: Float, ranges: List<MemoryDayRange>, fallbackIndex: Int): Int {
    if (ranges.isEmpty()) return fallbackIndex
    val scaled = progress.coerceIn(0f, 1f) * ranges.size.toFloat()
    val rangeIndex = floor(scaled).toInt().coerceIn(0, ranges.lastIndex)
    val range = ranges[rangeIndex]
    val span = (range.endExclusive - range.startIndex).coerceAtLeast(1)
    if (span <= 1) return range.startIndex
    val intraDay = if (progress >= 1f && rangeIndex == ranges.lastIndex) {
        1f
    } else {
        (scaled - rangeIndex.toFloat()).coerceIn(0f, 0.999f)
    }
    return (range.startIndex + ((span - 1).toFloat() * intraDay).roundToInt())
        .coerceIn(range.startIndex, range.endExclusive - 1)
}

private fun memoryPhotoAspectRatio(photo: PhotoEntity): Float {
    return photoDisplayAspectRatio(photo, minRatio = 0.30f, maxRatio = 4.80f)
}

@Composable
private fun KeepixMemoryDensityBar(
    total: Int,
    progress: Float,
    onDragStateChange: (Boolean) -> Unit = {},
    onSelect: (Float) -> Unit,
) {
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentOnDragStateChange by rememberUpdatedState(onDragStateChange)
    var dragProgress by remember { mutableFloatStateOf(Float.NaN) }
    val visualProgress = if (dragProgress.isNaN()) progress else dragProgress
    val itemCount = total.coerceAtLeast(1)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .pointerInput(itemCount) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var lastDispatchedBucket = -1
                    fun selectFromX(x: Float) {
                        val width = size.width.toFloat().coerceAtLeast(1f)
                        val next = (x / width).coerceIn(0f, 1f)
                        val bucket = (next * (itemCount - 1).coerceAtLeast(0)).roundToInt()
                        dragProgress = next
                        if (bucket != lastDispatchedBucket) {
                            lastDispatchedBucket = bucket
                            currentOnSelect(next)
                        }
                    }
                    try {
                        currentOnDragStateChange(true)
                        selectFromX(down.position.x)
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.pressed } ?: event.changes.firstOrNull() ?: break
                            if (change.changedToUpIgnoreConsumed()) break
                            selectFromX(change.position.x)
                            change.consume()
                        }
                    } finally {
                        currentOnDragStateChange(false)
                        dragProgress = Float.NaN
                    }
                }
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val tickCount = 28
            val centerY = size.height / 2f
            val left = 0f
            val right = size.width.coerceAtLeast(1f)
            val progressX = left + (right - left) * visualProgress.coerceIn(0f, 1f)
            repeat(tickCount) { index ->
                val normalized = if (tickCount <= 1) 0f else index.toFloat() / (tickCount - 1).toFloat()
                val distance = abs(normalized - visualProgress.coerceIn(0f, 1f))
                val emphasis = (1f - (distance * 18f).coerceIn(0f, 1f))
                val tickWidth = 2.dp.toPx() + emphasis * 1.2.dp.toPx()
                val tickHeight = 20.dp.toPx() + emphasis * 8.dp.toPx()
                val tickX = left + (right - left) * normalized
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.22f + emphasis * 0.38f),
                    topLeft = Offset(tickX - tickWidth / 2f, centerY - tickHeight / 2f),
                    size = Size(tickWidth, tickHeight),
                    cornerRadius = CornerRadius(tickWidth, tickWidth),
                )
            }
            val thumbWidth = 5.dp.toPx()
            val thumbHeight = 30.dp.toPx()
            drawRoundRect(
                color = Color.White.copy(alpha = 0.88f),
                topLeft = Offset(progressX - thumbWidth / 2f, centerY - thumbHeight / 2f),
                size = Size(thumbWidth, thumbHeight),
                cornerRadius = CornerRadius(thumbWidth, thumbWidth),
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.18f),
                topLeft = Offset(progressX - 10.dp.toPx(), centerY - 18.dp.toPx()),
                size = Size(20.dp.toPx(), 36.dp.toPx()),
                cornerRadius = CornerRadius(999.dp.toPx(), 999.dp.toPx()),
                style = Stroke(width = 1.dp.toPx()),
            )
        }
    }
}

private fun memoryDayKey(photo: PhotoEntity): String {
    return MediaDayKeyCache.dayKey(memoryItemMillis(photo))
}

private fun memoryItemMillis(photo: PhotoEntity): Long {
    return listOf(photo.dateTaken, photo.dateModified, photo.dateAdded)
        .firstOrNull { it > 0L }
        ?.let(::normalizeMediaMillis)
        ?: System.currentTimeMillis()
}

private fun normalizeMediaMillis(value: Long): Long {
    return if (value in 1L..10_000_000_000L) value * 1000L else value
}

@Composable
internal fun KeepixRoundButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = Color.White,
    enabled: Boolean = true,
    buttonSize: Dp = 60.dp,
    onClick: () -> Unit,
) {
    val alpha = if (enabled) 1f else 0.42f
    Surface(
        onClick = onClick,
        modifier = modifier.size(buttonSize).morphAnchor("round:" + (contentDescription ?: icon.name), buttonSize / 2,
            color = Color(0xFF212121), icon = icon, tint = tint),
        enabled = enabled,
        shape = CircleShape,
        color = Color.White.copy(alpha = 0.13f * alpha),
        contentColor = tint.copy(alpha = alpha),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f * alpha)),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = contentDescription, modifier = Modifier.size(buttonSize / 2), tint = tint.copy(alpha = alpha))
        }
    }
}

@Composable
internal fun keepixRelativeDateLabel(timeMillis: Long): String {
    if (timeMillis <= 0L) return stringResource(R.string.value_unknown)
    val days = ((System.currentTimeMillis() - timeMillis).coerceAtLeast(0L) / 86_400_000L).toInt()
    return when {
        days == 0 -> stringResource(R.string.video_age_today)
        days == 1 -> stringResource(R.string.immersive_yesterday)
        days < 30 -> stringResource(R.string.video_age_days_ago, days)
        days < 365 -> stringResource(R.string.video_age_months_ago, (days / 30).coerceAtLeast(1))
        else -> stringResource(R.string.video_age_years_ago, (days / 365).coerceAtLeast(1))
    }
}



