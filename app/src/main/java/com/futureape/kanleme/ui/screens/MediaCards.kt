package com.futureape.kanleme.ui.screens

import com.futureape.kanleme.ui.components.morphAnchor
import com.futureape.kanleme.ui.components.MorphPhoto
import com.futureape.kanleme.ui.components.isLongImageCandidate

import android.net.Uri
import android.os.SystemClock
import android.view.LayoutInflater
import androidx.core.view.doOnLayout
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import coil3.imageLoader
import coil3.request.ImageRequest
import com.futureape.kanleme.data.local.PhotoEntity
import com.futureape.kanleme.data.local.VideoEntity
import com.futureape.kanleme.data.repository.SwipeAction
import com.futureape.kanleme.data.settings.AppSettings
import com.futureape.kanleme.data.settings.GestureDirection
import com.futureape.kanleme.data.settings.PhotoCleanMode
import com.futureape.kanleme.R
import com.futureape.kanleme.ui.theme.MediaDeckCornerRadius
import com.futureape.kanleme.ui.theme.MediaDeckShape
import com.futureape.kanleme.ui.util.HapticKit
import com.futureape.kanleme.ui.util.executeIfNotCached
import com.futureape.kanleme.ui.util.formatDate
import com.futureape.kanleme.ui.util.formatDuration
import com.futureape.kanleme.ui.util.formatSize
import com.futureape.kanleme.ui.util.imagePrefetchPolicy
import com.futureape.kanleme.ui.util.isLowRamDevice
import com.futureape.kanleme.ui.util.photoDeckDecodeSize
import com.futureape.kanleme.ui.util.photoImageRequest
import com.futureape.kanleme.ui.util.photoMediaBadges
import com.futureape.kanleme.ui.util.photoThumbnailImageRequest
import com.futureape.kanleme.ui.util.photoDisplayAspectRatio as correctedPhotoAspectRatio
import com.futureape.kanleme.ui.util.MotionPhotoPlaybackSource
import com.futureape.kanleme.ui.util.resolveMotionPhotoPlaybackSource
import com.futureape.kanleme.ui.util.videoContentUri
import com.futureape.kanleme.ui.components.GlassSurface
import com.futureape.kanleme.ui.components.LocalMorphAnimationsEnabled
import com.futureape.kanleme.ui.viewmodel.PhotoUndoAnimation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import java.util.concurrent.atomic.AtomicBoolean
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

@Composable
fun ScreenHeader(title: String, subtitle: String? = null, onBack: (() -> Unit)? = null) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = stringResource(R.string.a11y_back)) }
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineMedium)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun OrganizerTopBar(
    current: Int,
    total: Int,
    deletedCount: Int,
    modifier: Modifier = Modifier,
    lightContent: Boolean = false,
) {
    val contentColor = if (lightContent) Color.White else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        GlassPill(text = stringResource(R.string.organizer_date_all), icon = Icons.Rounded.CalendarToday, contentColor = contentColor)
        GlassCircleIcon(Icons.Rounded.Folder, contentColor = contentColor)
        GlassPill(text = stringResource(R.string.photo_shuffle_disabled), icon = Icons.Rounded.Swipe, contentColor = contentColor)
        GlassPill(text = deletedCount.toString(), icon = Icons.Rounded.Delete, contentColor = contentColor)
        GlassPill(text = "$current/$total", minWidth = 118.dp, contentColor = contentColor, emphasized = true)
    }
}

@Composable
fun ShuffleSessionButton(
    label: String? = null,
    modifier: Modifier = Modifier,
    lightContent: Boolean = false,
    onClick: () -> Unit,
) {
    val contentColor = if (lightContent) Color.White else MaterialTheme.colorScheme.primary
    val resolvedLabel = label ?: stringResource(R.string.photo_shuffle_title)
    Surface(
        modifier = modifier.height(44.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(999.dp),
        color = if (lightContent) Color.White.copy(alpha = 0.16f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
        contentColor = contentColor,
        border = androidx.compose.foundation.BorderStroke(1.dp, if (lightContent) Color.White.copy(alpha = 0.24f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Icon(Icons.Rounded.Swipe, contentDescription = null, modifier = Modifier.size(18.dp), tint = contentColor)
            Text(resolvedLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

@Composable
fun FilterChipRail(
    modifier: Modifier = Modifier,
    selectedIndex: Int = 0,
    chips: List<Pair<String, String>>? = null,
    onSelected: (Int) -> Unit = {},
) {
    val resolvedChips = chips ?: listOf(
        stringResource(R.string.photo_filter_all) to "20807",
        stringResource(R.string.photo_filter_normal) to "17246",
        stringResource(R.string.photo_filter_screenshot) to "3230",
        stringResource(R.string.photo_filter_long_image) to "401",
    )
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        resolvedChips.forEachIndexed { index, chip ->
            Surface(
                modifier = Modifier.height(44.dp).clickable { onSelected(index) },
                shape = RoundedCornerShape(999.dp),
                color = if (index == selectedIndex) MaterialTheme.colorScheme.primary else adaptiveWhiteSurface(0.34f),
                contentColor = if (index == selectedIndex) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                border = androidx.compose.foundation.BorderStroke(1.dp, adaptiveWhiteBorder(0.45f)),
            ) {
                Row(
                    Modifier.padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(chip.first, style = MaterialTheme.typography.titleMedium)
                    Text(chip.second, style = MaterialTheme.typography.titleMedium, color = if (index == selectedIndex) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun GlassPill(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    trailing: String? = null,
    minWidth: androidx.compose.ui.unit.Dp = 0.dp,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    emphasized: Boolean = false,
) {
    Surface(
        modifier = modifier.height(46.dp).then(if (minWidth > 0.dp) Modifier.width(minWidth) else Modifier),
        shape = RoundedCornerShape(999.dp),
        color = adaptiveWhiteSurface(if (emphasized) 0.18f else 0.13f),
        contentColor = contentColor,
        border = androidx.compose.foundation.BorderStroke(1.dp, adaptiveWhiteBorder(0.22f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = contentColor.copy(alpha = 0.78f))
                Spacer(Modifier.width(7.dp))
            }
            Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
            if (trailing != null) {
                Spacer(Modifier.width(8.dp))
                Text(trailing, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun GlassCircleIcon(icon: ImageVector, contentColor: Color = MaterialTheme.colorScheme.onSurface, onClick: (() -> Unit)? = null) {
    Surface(
        modifier = Modifier.size(46.dp).clip(CircleShape).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = CircleShape,
        color = adaptiveWhiteSurface(0.13f),
        contentColor = contentColor,
        border = androidx.compose.foundation.BorderStroke(1.dp, adaptiveWhiteBorder(0.22f)),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = contentColor.copy(alpha = 0.78f))
        }
    }
}

@Stable
private class PhotoDeckMotionPreview {
    var source by mutableStateOf<MotionPhotoPlaybackSource.Ready?>(null)
    var firstFrameRendered by mutableStateOf(false)
    var loading by mutableStateOf(false)
    var unavailable by mutableStateOf(false)
}

data class PhotoSwipeFeedback(
    val action: SwipeAction? = null,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val intensity: Float = 0f,
)

private data class ExitingPhotoCard(
    val photo: PhotoEntity,
    val nextPhotoId: Long?,
    val start: Offset,
    val target: Offset,
    val velocity: Offset,
    val depth: Float,
    val nextDepth: Float,
)

private val PhotoCardReturnSpring = spring(
    dampingRatio = 0.86f,
    stiffness = 550f,
    visibilityThreshold = Offset(0.5f, 0.5f),
)
private fun deckReveal(offset: Offset, travel: Float): Float {
    val progress = (max(abs(offset.x), abs(offset.y)) / travel).coerceIn(0f, 1f)
    return 0.48f * progress * progress * (3f - 2f * progress)
}

private fun deckRotation(depth: Int): Float = when (depth) {
    0 -> 0f
    1 -> -5f
    2 -> 5.5f
    else -> -2.6f
}

private fun GraphicsLayerScope.positionPhotoCard(depth: Float, stackStep: Float, offset: Offset = Offset.Zero) {
    val backScale = lerp(1f, 0.86f, depth.coerceAtMost(1f))
    val scale = backScale - (depth - 1f).coerceAtLeast(0f) * 0.08f
    val dragScale = 1f - (abs(offset.x) + abs(offset.y)).coerceAtMost(520f) / 520f * 0.035f
    val slot = depth.toInt()
    translationX = offset.x
    translationY = offset.y + depth * stackStep
    rotationZ = lerp(deckRotation(slot), deckRotation(slot + 1), depth - slot) +
        (offset.x / 34f).coerceIn(-16f, 16f)
    scaleX = scale * dragScale
    scaleY = scaleX
    alpha = (1f - (depth - 1f).coerceAtLeast(0f) * 0.10f).coerceAtLeast(0.70f)
}

@Composable
fun PhotoDeckStage(
    photos: List<PhotoEntity>,
    settings: AppSettings,
    haptics: HapticKit,
    modifier: Modifier = Modifier,
    onOpen: (PhotoEntity) -> Unit = {},
    onTopCardPositioned: (Rect) -> Unit = {},
    onSwipeFeedbackChanged: (PhotoSwipeFeedback) -> Unit = {},
    undoAnimation: PhotoUndoAnimation? = null,
    onUndoAnimationConsumed: (Long) -> Unit = {},
    onActionCommitted: (SwipeAction) -> Unit = {},
    onExitFinished: () -> Unit = {},
    allowVerticalSwipes: Boolean = true,
    decodeViewport: IntSize = IntSize(1080, 1440),
    onAction: (PhotoEntity, SwipeAction, Float, Float) -> Boolean,
) {
    val top = photos.firstOrNull()
    val motionPreview = if (
        top != null && !top.isGif &&
        (top.isMotionPhoto || top.motionPhotoNeedsDetection || top.isSeparateVideo || !top.motionVideoUri.isNullOrBlank())
    ) {
        remember(top.id, top.uri, top.updatedAt) { PhotoDeckMotionPreview() }
    } else null
    val offset = remember(top?.id) { mutableStateOf(Offset.Zero) }
    val animationsEnabled = settings.photoCleanMode != PhotoCleanMode.PERFORMANCE && LocalMorphAnimationsEnabled.current
    val density = LocalDensity.current
    val revealTravel = with(density) { 190.dp.toPx() }
    val maxStackStep = with(density) { 29.dp.toPx() }
    val stackStep = remember { mutableFloatStateOf(0f) }
    var exitingPhotoCard by remember { mutableStateOf<ExitingPhotoCard?>(null) }
    val exitProgress = remember(exitingPhotoCard) { Animatable(0f) }
    val promotionProgress = remember(exitingPhotoCard) { Animatable(0f) }
    val latestExitFinished by rememberUpdatedState(onExitFinished)
    LaunchedEffect(exitingPhotoCard, animationsEnabled) {
        val card = exitingPhotoCard ?: return@LaunchedEffect
        if (animationsEnabled) {
            val travel = card.target - card.start
            val speed = (card.velocity.x * travel.x + card.velocity.y * travel.y) /
                travel.getDistanceSquared().coerceAtLeast(1f)
            kotlinx.coroutines.coroutineScope {
                launch {
                    exitProgress.animateTo(
                        1f,
                        spring(dampingRatio = 1f, stiffness = 550f, visibilityThreshold = 0.003f),
                        initialVelocity = speed.coerceIn(0f, 8f),
                    )
                }
                promotionProgress.animateTo(1f, tween(360, easing = FastOutSlowInEasing))
            }
        }
        if (exitingPhotoCard == card) {
            exitingPhotoCard = null
            latestExitFinished()
        }
    }
    val handoff = exitingPhotoCard?.takeIf { animationsEnabled && it.nextPhotoId == top?.id }
    fun topDepth() = (handoff?.nextDepth ?: 0f) * (1f - promotionProgress.value)
    fun reveal() = if (animationsEnabled) deckReveal(offset.value, revealTravel) else 0f

    fun advance(photo: PhotoEntity, action: SwipeAction, start: Offset, target: Offset, velocity: Offset): Boolean {
        val depth = topDepth()
        // The promotion starts at the exact depth the next card reached during the drag.
        val nextDepth = depth + 1f - reveal()
        if (!onAction(photo, action, target.x, target.y)) return false
        onActionCommitted(action)
        if (animationsEnabled) {
            exitingPhotoCard = ExitingPhotoCard(photo, photos.getOrNull(1)?.id, start, target, velocity, depth, nextDepth)
        } else {
            latestExitFinished()
        }
        return true
    }

    val keepLabel = stringResource(R.string.a11y_keep)
    val favoriteLabel = stringResource(R.string.a11y_favorite)
    val deleteLabel = stringResource(R.string.a11y_delete)
    val exit = exitingPhotoCard?.takeIf { animationsEnabled && photos.none { photo -> photo.id == it.photo.id } }
    val cards = photos.take(4) + listOfNotNull(exit?.photo)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.weight(1f).fillMaxWidth().onSizeChanged {
                stackStep.floatValue = minOf(maxStackStep, it.height * 0.055f)
            },
            contentAlignment = Alignment.Center,
        ) {
            cards.forEachIndexed { index, photo ->
                key(photo.id) {
                    val photoRatio = photoDisplayAspectRatio(photo)
                    // Reserve a stable decode budget even while the deck is changing its layout.
                    val decodeWidth = minOf(decodeViewport.width.toFloat(), decodeViewport.height * photoRatio)
                    val decodeSize = photoDeckDecodeSize(decodeWidth.roundToInt(), (decodeWidth / photoRatio).roundToInt())
                    val leaving = exit?.takeIf { it.photo.id == photo.id }
                    val isTop = leaving == null && index == 0
                    fun accessibleAdvance(action: SwipeAction): Boolean {
                        val vertical = if (settings.gestureDirection == GestureDirection.DEFAULT) 1260f else -1260f
                        val target = when (action) {
                            SwipeAction.Keep -> Offset(1120f, 0f)
                            SwipeAction.Favorite -> Offset(0f, vertical)
                            SwipeAction.Delete -> Offset(0f, -vertical)
                        }
                        return advance(photo, action, offset.value, target, Offset.Zero)
                    }
                    SwipePhotoCard(
                        photo = photo,
                        photoRatio = photoRatio,
                        decodeSize = decodeSize,
                        isTop = isTop,
                        motionPreview = if (isTop) motionPreview else null,
                        allowVerticalSwipes = allowVerticalSwipes,
                        settings = settings,
                        haptics = haptics,
                        onOpen = { onOpen(photo) },
                        onImagePositioned = onTopCardPositioned,
                        onSwipeFeedbackChanged = onSwipeFeedbackChanged,
                        undoAnimation = undoAnimation?.takeIf { isTop && it.mediaStoreId == photo.mediaStoreId },
                        onUndoAnimationConsumed = onUndoAnimationConsumed,
                        offset = offset,
                        onAction = { action, start, target, velocity -> advance(photo, action, start, target, velocity) },
                        modifier = Modifier
                            .layout { measurable, constraints ->
                                val height = constraints.maxHeight - minOf(38.dp.toPx(), constraints.maxHeight * 0.16f)
                                val width = minOf(constraints.maxWidth * 0.99f, height * photoRatio).roundToInt()
                                val card = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
                                layout(card.width, card.height) { card.place(0, 0) }
                            }
                            .zIndex(if (leaving != null) 1f else -index.toFloat())
                            .graphicsLayer {
                                val spacing = stackStep.floatValue
                                when {
                                    leaving != null -> {
                                        val p = exitProgress.value.coerceIn(0f, 1f)
                                        positionPhotoCard(
                                            leaving.depth * (1f - p),
                                            spacing,
                                            leaving.start + (leaving.target - leaving.start) * p,
                                        )
                                    }
                                    isTop -> positionPhotoCard(topDepth(), spacing, offset.value)
                                    else -> positionPhotoCard(index + topDepth() - reveal(), spacing)
                                }
                            }
                            .then(if (isTop) Modifier
                                .semantics(mergeDescendants = true) {
                                    role = Role.Button
                                    onClick { onOpen(photo); true }
                                    customActions = listOf(
                                        CustomAccessibilityAction(keepLabel) { accessibleAdvance(SwipeAction.Keep) },
                                        CustomAccessibilityAction(favoriteLabel) { accessibleAdvance(SwipeAction.Favorite) },
                                        CustomAccessibilityAction(deleteLabel) { accessibleAdvance(SwipeAction.Delete) },
                                    )
                                } else Modifier.clearAndSetSemantics {}),
                    )
                }
            }
        }
        Box(Modifier.zIndex(1f).animateContentSize(tween(if (animationsEnabled) 180 else 0))) {
            if (motionPreview != null) {
                val loading = motionPreview.loading || (motionPreview.source != null && !motionPreview.firstFrameRendered)
                if (loading || motionPreview.unavailable || motionPreview.firstFrameRendered) {
                    InlineMotionStatusPill(
                        isLoading = loading,
                        isUnavailable = motionPreview.unavailable,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                } else {
                    MotionPhotoTinyIcon(Modifier.padding(top = 4.dp))
                }
            }
        }
    }
}

@Composable
private fun SwipePhotoCard(
    photo: PhotoEntity,
    photoRatio: Float,
    decodeSize: IntSize,
    isTop: Boolean,
    motionPreview: PhotoDeckMotionPreview?,
    allowVerticalSwipes: Boolean,
    settings: AppSettings,
    haptics: HapticKit,
    onOpen: () -> Unit = {},
    onImagePositioned: (Rect) -> Unit,
    onSwipeFeedbackChanged: (PhotoSwipeFeedback) -> Unit = {},
    undoAnimation: PhotoUndoAnimation? = null,
    onUndoAnimationConsumed: (Long) -> Unit = {},
    offset: MutableState<Offset>,
    onAction: (SwipeAction, Offset, Offset, Offset) -> Boolean,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var displayedPhoto by remember(photo.uri, photo.updatedAt) { mutableStateOf<Painter?>(null) }
    val canInlinePlayMotion = motionPreview != null
    var settleJob by remember(photo.id) { mutableStateOf<Job?>(null) }
    var actionCommitted by remember(isTop) { mutableStateOf(false) }
    val latestOpen by rememberUpdatedState(onOpen)
    val latestAction by rememberUpdatedState(onAction)
    val latestFeedback by rememberUpdatedState(onSwipeFeedbackChanged)

    fun settleCard(velocity: Offset = Offset.Zero) {
        settleJob?.cancel()
        if (settings.photoCleanMode == PhotoCleanMode.PERFORMANCE) {
            offset.value = Offset.Zero
            return
        }
        settleJob = scope.launch {
            val settle = Animatable(offset.value, Offset.VectorConverter)
            settle.animateTo(Offset.Zero, PhotoCardReturnSpring, initialVelocity = velocity) {
                offset.value = value
            }
        }
    }
    // 手势判定改为“防误删优先”：
    // 1) 进入拖拽需要更明确的主方向位移；
    // 2) 待删属于破坏性动作，需要更高纵向阈值；
    // 3) 纵向/横向必须有明显主轴优势，避免斜向滑动误判。
    val safeVerticalScale = settings.photoThreshold.coerceAtLeast(1f)
    val deleteVerticalThreshold = 280f * safeVerticalScale
    val favoriteVerticalThreshold = 220f * settings.photoThreshold
    val horizontalThreshold = 230f * settings.photoThreshold
    val verticalDominanceRatio = 1.38f
    val horizontalDominanceRatio = 1.22f

    suspend fun startInlineMotionPreview() {
        if (motionPreview == null || motionPreview.loading || motionPreview.source != null) return
        motionPreview.loading = true
        motionPreview.firstFrameRendered = false
        motionPreview.unavailable = false
        try {
            when (val source = resolveMotionPhotoPlaybackSource(context, photo)) {
                is MotionPhotoPlaybackSource.Ready -> motionPreview.source = source
                is MotionPhotoPlaybackSource.Unavailable -> motionPreview.unavailable = true
            }
        } finally {
            motionPreview.loading = false
        }
    }

    LaunchedEffect(undoAnimation?.sequence, photo.id) {
        val motion = undoAnimation ?: return@LaunchedEffect
        if (motion.mediaStoreId != photo.mediaStoreId) return@LaunchedEffect
        actionCommitted = false
        offset.value = Offset(motion.fromX, motion.fromY)
        latestFeedback(PhotoSwipeFeedback())
        settleCard()
        onUndoAnimationConsumed(motion.sequence)
    }

    fun verticalAction(y: Float): SwipeAction {
        val defaultAction = if (y < 0f) SwipeAction.Delete else SwipeAction.Favorite
        return if (settings.gestureDirection == GestureDirection.DEFAULT) defaultAction else {
            if (defaultAction == SwipeAction.Delete) SwipeAction.Favorite else SwipeAction.Delete
        }
    }

    fun classify(x: Float, y: Float): SwipeAction? {
        val absX = abs(x)
        val absY = abs(y)
        val verticalDominant = absY >= absX * verticalDominanceRatio
        val horizontalDominant = absX >= absY * horizontalDominanceRatio
        if (verticalDominant) {
            val action = verticalAction(y)
            val needed = if (action == SwipeAction.Delete) deleteVerticalThreshold else favoriteVerticalThreshold
            if (absY > needed) return action
        }
        if (horizontalDominant && absX > horizontalThreshold) return SwipeAction.Keep
        return null
    }

    fun classifyWithVelocity(x: Float, y: Float, velocityX: Float, velocityY: Float): SwipeAction? {
        classify(x, y)?.let { return it }
        val absX = abs(x)
        val absY = abs(y)
        val absVelocityX = abs(velocityX)
        val absVelocityY = abs(velocityY)
        if (absVelocityY > 1350f && absVelocityY > absVelocityX * 1.25f && absY > 76f && velocityY * y > 0f) {
            return verticalAction(y)
        }
        if (absVelocityX > 1450f && absVelocityX > absVelocityY * 1.18f && absX > 70f && velocityX * x > 0f) {
            return SwipeAction.Keep
        }
        return null
    }

    fun visualFeedback(x: Float, y: Float): PhotoSwipeFeedback {
        val absX = abs(x)
        val absY = abs(y)
        val verticalDominant = absY >= absX * verticalDominanceRatio
        val horizontalDominant = absX >= absY * horizontalDominanceRatio
        if (verticalDominant) {
            val action = verticalAction(y)
            val needed = if (action == SwipeAction.Delete) deleteVerticalThreshold else favoriteVerticalThreshold
            val progress = (absY / needed).coerceIn(0f, 1f)
            return PhotoSwipeFeedback(action = action, offsetX = x, offsetY = y, intensity = progress)
        }
        if (horizontalDominant) {
            val progress = (absX / horizontalThreshold).coerceIn(0f, 1f)
            return PhotoSwipeFeedback(action = SwipeAction.Keep, offsetX = x, offsetY = y, intensity = progress)
        }
        return PhotoSwipeFeedback()
    }

    Box(
        modifier = modifier
            .then(
                if (!isTop || actionCommitted) {
                    Modifier
                } else {
                    Modifier.pointerInput(photo.id, settings, allowVerticalSwipes, motionPreview) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val velocityTracker = VelocityTracker()
                            velocityTracker.addPosition(down.uptimeMillis, down.position)
                            var totalX = 0f
                            var totalY = 0f
                            var dragging = false
                            var singlePointerCancelled = false
                            var horizontalDrag = false
                            var lastZone: SwipeAction? = null
                            var dragStartX = 0f
                            var dragStartY = 0f
                            var gestureBase = Offset.Zero
                            val slop = viewConfiguration.touchSlop
                            val dragStartSlop = slop
                            val tapSlop = slop * 1.10f
                            val fastLongPressTimeout = 300L
                            var longPressHandled = false
                            val longPressStartMillis = SystemClock.uptimeMillis()
                            val longPressJob = scope.launch {
                                kotlinx.coroutines.delay(fastLongPressTimeout)
                                if (canInlinePlayMotion && !dragging && !longPressHandled && max(abs(totalX), abs(totalY)) <= tapSlop) {
                                    longPressHandled = true
                                    haptics.threshold()
                                    scope.launch { startInlineMotionPreview() }
                                }
                            }
                            var gestureFinished = false
                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val pressed = event.changes.filter { it.pressed }
                                    if (pressed.size >= 2) {
                                        singlePointerCancelled = true
                                        longPressHandled = true
                                        longPressJob.cancel()
                                        break
                                    }
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (change.isConsumed) {
                                        singlePointerCancelled = true
                                        longPressHandled = true
                                        dragging = false
                                        break
                                    }
                                    if (change.changedToUpIgnoreConsumed()) break
                                    val delta = change.positionChange()
                                    if (delta.x != 0f || delta.y != 0f) {
                                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                                        totalX += delta.x
                                        totalY += delta.y
                                        if (canInlinePlayMotion && !dragging && !longPressHandled && max(abs(totalX), abs(totalY)) <= tapSlop && SystemClock.uptimeMillis() - longPressStartMillis >= fastLongPressTimeout) {
                                            longPressHandled = true
                                            longPressJob.cancel()
                                            haptics.threshold()
                                            scope.launch { startInlineMotionPreview() }
                                        }
                                        val axisClear = abs(totalX) > abs(totalY) * 1.18f || abs(totalY) > abs(totalX) * 1.18f
                                        if (!dragging && axisClear && max(abs(totalX), abs(totalY)) > dragStartSlop) {
                                            horizontalDrag = abs(totalX) > abs(totalY)
                                            if (!horizontalDrag && !allowVerticalSwipes) {
                                                singlePointerCancelled = true
                                                break
                                            }
                                            dragging = true
                                            settleJob?.cancel()
                                            gestureBase = offset.value
                                            val dragDistance = sqrt(totalX * totalX + totalY * totalY).coerceAtLeast(1f)
                                            dragStartX = totalX / dragDistance * dragStartSlop
                                            dragStartY = totalY / dragDistance * dragStartSlop
                                            longPressJob.cancel()
                                            haptics.tick()
                                        }
                                        if (dragging) {
                                            change.consume()
                                            val nextX = gestureBase.x + (totalX - dragStartX) * if (horizontalDrag) 1f else 0.20f
                                            val nextY = gestureBase.y + (totalY - dragStartY) * if (horizontalDrag) 0.20f else 1f
                                            offset.value = Offset(nextX, nextY)
                                            val zoneAction = classify(nextX, nextY)
                                            latestFeedback(visualFeedback(nextX, nextY))
                                            if (zoneAction != null && zoneAction != lastZone) haptics.threshold()
                                            lastZone = zoneAction
                                        }
                                    }
                                }
                                gestureFinished = true

                            } finally {
                                longPressJob.cancel()
                                if (!gestureFinished && dragging) {
                                    latestFeedback(PhotoSwipeFeedback())
                                    settleCard()
                                }
                            }

                            if (!singlePointerCancelled && !dragging && !longPressHandled && max(abs(totalX), abs(totalY)) <= tapSlop) {
                                haptics.tick()
                                latestOpen()
                            } else {
                                val velocity = velocityTracker.calculateVelocity()
                                val release = offset.value
                                val releaseVelocity = if (dragging && !singlePointerCancelled) {
                                    Offset(
                                        velocity.x * if (horizontalDrag) 1f else 0.20f,
                                        velocity.y * if (horizontalDrag) 0.20f else 1f,
                                    )
                                } else Offset.Zero
                                val action = if (dragging && !singlePointerCancelled) {
                                    classifyWithVelocity(release.x, release.y, releaseVelocity.x, releaseVelocity.y)
                                } else null
                                latestFeedback(PhotoSwipeFeedback())
                                if (action == null) {
                                    settleCard(releaseVelocity)
                                } else {
                                    val flingX = (velocity.x * 0.14f).coerceIn(-520f, 520f)
                                    val flingY = (velocity.y * 0.14f).coerceIn(-520f, 520f)
                                    val flyOutX = (size.width.toFloat() + 560f + abs(flingX) * 0.35f).coerceAtLeast(1120f)
                                    val flyOutY = (size.height.toFloat() + 560f + abs(flingY) * 0.35f).coerceAtLeast(1280f)
                                    val targetX = when (action) {
                                        SwipeAction.Keep -> if (release.x < 0) -flyOutX else flyOutX
                                        else -> (release.x + flingX).coerceIn(-520f, 520f)
                                    }
                                    val targetY = when (action) {
                                        SwipeAction.Delete -> if (settings.gestureDirection == GestureDirection.DEFAULT) -flyOutY else flyOutY
                                        SwipeAction.Favorite -> if (settings.gestureDirection == GestureDirection.DEFAULT) flyOutY else -flyOutY
                                        SwipeAction.Keep -> release.y
                                    }
                                    actionCommitted = latestAction(action, release, Offset(targetX, targetY), releaseVelocity)
                                    if (!actionCommitted) settleCard()
                                }
                            }
                        }
                    }
                }
            )
    ) {
        val intrinsic = displayedPhoto?.intrinsicSize
            ?.takeIf { it.isSpecified && it.width.isFinite() && it.height.isFinite() && it.width > 0f && it.height > 0f }
        val imageRatio = intrinsic?.let { it.width / it.height }
            ?: correctedPhotoAspectRatio(photo, minRatio = 0f, maxRatio = Float.MAX_VALUE)
        // Keep the swipe area usable even when the visible photo is unusually narrow or short.
        Box(Modifier.fillMaxWidth().aspectRatio(photoRatio), contentAlignment = Alignment.Center) {
            Box(Modifier.aspectRatio(imageRatio).clip(MediaDeckShape)) {
                val motion = motionPreview?.source
                val imageAnchor = if (isTop) {
                    Modifier
                        .onGloballyPositioned { onImagePositioned(it.boundsInRoot()) }
                        .morphAnchor(
                            id = "photo:" + photo.id,
                            cornerRadius = MediaDeckCornerRadius,
                            color = Color.Black,
                            photo = MorphPhoto(
                                photoId = photo.id,
                                version = photo.updatedAt,
                                painter = displayedPhoto.takeUnless { photo.isGif || motionPreview?.firstFrameRendered == true },
                                regionViewerCandidate = !photo.isGif && isLongImageCandidate(photo.width, photo.height, photo.mimeType),
                            ),
                        )
                } else Modifier
                val model = remember(photo.id, photo.updatedAt, decodeSize) {
                    photoImageRequest(context, photo, "photo_fit", decodeSize.width, decodeSize.height)
                }
                val load = rememberPhotoLoad(photo)
                AsyncImage(
                    model = load.request(model),
                    contentDescription = photo.displayName.takeIf { isTop },
                    modifier = Modifier.fillMaxSize().then(imageAnchor),
                    placeholder = displayedPhoto,
                    contentScale = ContentScale.Fit,
                    onSuccess = { load.succeeded(); displayedPhoto = it.painter },
                    onError = { load.failed(it.result.throwable) },
                )
                PhotoLoadNotice(load, photo, tapForDetails = isTop)
                if (motion != null) {
                    InlineMotionPhotoPlayer(
                        uri = motion.uri,
                        modifier = Modifier.fillMaxSize().graphicsLayer {
                            alpha = if (motionPreview.firstFrameRendered) 1f else 0f
                        },
                        playOnce = true,
                        onFirstFrame = { motionPreview.firstFrameRendered = true },
                        onEnded = {
                            motionPreview.source = null
                            motionPreview.firstFrameRendered = false
                        },
                        onPlaybackError = {
                            motionPreview.source = null
                            motionPreview.firstFrameRendered = false
                            motionPreview.unavailable = true
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun PhotoCardMetaOverlay(
    photo: PhotoEntity,
    modifier: Modifier = Modifier,
) {
    val location = photo.locationName?.takeIf { it.isNotBlank() }
    val dateLabel = remember(photo.dateTaken) { formatDate(photo.dateTaken) }
    val sizeLabel = remember(photo.size) { formatSize(photo.size) }
    val badges = photoMediaBadges(photo)
    val detailLabel = remember(dateLabel, badges, location, sizeLabel) {
        listOfNotNull(
            dateLabel,
            badges.take(2).joinToString(" · ").ifBlank { null },
            location,
            sizeLabel,
        ).joinToString(" · ")
    }
    Surface(
        modifier = modifier.fillMaxWidth(0.88f),
        shape = RoundedCornerShape(24.dp),
        color = Color.Black.copy(alpha = 0.42f),
        contentColor = Color.White,
        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 11.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                photo.folderName.ifBlank { "Camera" },
                style = MaterialTheme.typography.labelLarge,
                color = Color.White.copy(alpha = 0.90f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                detailLabel,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
fun InlineMotionPhotoPlayer(
    uri: Uri,
    modifier: Modifier = Modifier,
    playOnce: Boolean = true,
    onEnded: () -> Unit = {},
    onFirstFrame: () -> Unit = {},
    onPlaybackError: () -> Unit = {},
) {
    val context = LocalContext.current
    val player = remember(uri, playOnce) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = if (playOnce) Player.REPEAT_MODE_OFF else Player.REPEAT_MODE_ONE
            // Start only after AndroidView has attached and laid out the video surface.
            playWhenReady = false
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
    val startPlaybackOnce = remember(player) { AtomicBoolean(false) }
    val currentOnEnded by rememberUpdatedState(onEnded)
    val currentOnFirstFrame by rememberUpdatedState(onFirstFrame)
    val currentOnPlaybackError by rememberUpdatedState(onPlaybackError)
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playOnce && playbackState == Player.STATE_ENDED) currentOnEnded()
            }

            override fun onRenderedFirstFrame() {
                currentOnFirstFrame()
            }

            override fun onPlayerError(error: PlaybackException) {
                currentOnPlaybackError()
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    AndroidView(
        modifier = modifier.background(Color.Black),
        factory = { ctx ->
            LayoutInflater.from(ctx).inflate(R.layout.inline_motion_photo_player, null, false) as PlayerView
        },
        update = { view ->
            if (view.player !== player) view.player = player
            view.useController = false
            view.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
            if (startPlaybackOnce.compareAndSet(false, true)) {
                view.doOnLayout {
                    view.post {
                        if (view.isAttachedToWindow && view.player === player && player.playbackState != Player.STATE_ENDED) {
                            player.playWhenReady = true
                        } else if (view.player !== player) {
                            startPlaybackOnce.set(false)
                        }
                    }
                }
            }
        },
    )
}

@Composable
private fun InlineMotionStatusPill(
    isLoading: Boolean,
    isUnavailable: Boolean,
    modifier: Modifier = Modifier,
) {
    val text = stringResource(
        when {
            isLoading -> R.string.motion_status_preparing
            isUnavailable -> R.string.motion_status_system_viewer
            else -> R.string.motion_status_playing_once
        },
    )
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = Color.Black.copy(alpha = 0.34f),
        contentColor = Color.White,
        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(12.dp),
                    strokeWidth = 1.8.dp,
                    color = Color.White,
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .background(if (isUnavailable) Color.White.copy(alpha = 0.70f) else Color(0xFF76E0A2), CircleShape),
                )
            }
            Text(text, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

@Composable
private fun EdgeSwipeHint(action: SwipeAction?) {
    val (label, tint) = when (action) {
        SwipeAction.Delete -> stringResource(R.string.swipe_release_delete) to Color(0xFFE66A6A)
        SwipeAction.Favorite -> stringResource(R.string.swipe_release_favorite) to Color(0xFFE6A63E)
        SwipeAction.Keep -> stringResource(R.string.swipe_release_keep) to Color(0xFF68A7D8)
        null -> "" to MaterialTheme.colorScheme.primary
    }
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = tint.copy(alpha = 0.96f),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
        shadowElevation = 0.dp,
    ) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 28.dp, vertical = 13.dp),
            style = MaterialTheme.typography.headlineSmall,
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
fun FolderChipRail(
    folders: List<String>,
    selected: String,
    onSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            modifier = Modifier.size(width = 58.dp, height = 44.dp),
            shape = RoundedCornerShape(999.dp),
            color = adaptiveWhiteSurface(0.26f),
            border = androidx.compose.foundation.BorderStroke(1.dp, adaptiveWhiteBorder(0.32f)),
        ) { Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.a11y_add_folder)) } }
        folders.forEach { folder ->
            val isSelected = folder == selected
            Surface(
                modifier = Modifier.height(44.dp).clickable { onSelected(folder) },
                shape = RoundedCornerShape(999.dp),
                color = if (isSelected) adaptiveWhiteSurface(0.42f) else adaptiveWhiteSurface(0.20f),
                border = androidx.compose.foundation.BorderStroke(1.dp, adaptiveWhiteBorder(0.34f)),
            ) {
                Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (isSelected) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(folder.take(18), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@Composable
fun BottomPhotoInfoBar(
    index: Int,
    photo: PhotoEntity,
    onShare: () -> Unit,
    onOpen: () -> Unit = {},
    modifier: Modifier = Modifier,
    shareLeft: Boolean = false,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (shareLeft) ShareCircle(onShare)
        Surface(
            modifier = Modifier.size(64.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.34f),
            border = androidx.compose.foundation.BorderStroke(1.dp, adaptiveWhiteBorder(0.38f)),
        ) { Box(contentAlignment = Alignment.Center) { Text(index.toString(), style = MaterialTheme.typography.headlineSmall, color = Color.White) } }
        Surface(
            modifier = Modifier.weight(1f).height(70.dp).clip(RoundedCornerShape(28.dp)).clickable(onClick = onOpen),
            shape = RoundedCornerShape(28.dp),
            color = adaptiveWhiteSurface(0.26f),
            border = androidx.compose.foundation.BorderStroke(1.dp, adaptiveWhiteBorder(0.34f)),
        ) {
            Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.Center) {
                Text(formatDate(photo.dateTaken), style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(stringResource(R.string.photo_info_details, photo.folderName, formatSize(photo.size), stringResource(R.string.photo_view_hint)), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (!shareLeft) ShareCircle(onShare)
    }
}

@Composable
private fun ShareCircle(onShare: () -> Unit) {
    Surface(
        modifier = Modifier.size(64.dp).clickable(onClick = onShare),
        shape = CircleShape,
        color = adaptiveWhiteSurface(0.26f),
        border = androidx.compose.foundation.BorderStroke(1.dp, adaptiveWhiteBorder(0.34f)),
    ) { Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Share, contentDescription = stringResource(R.string.a11y_share)) } }
}


@Composable
fun PhotoActionMiniRail(
    onKeep: () -> Unit,
    onFavorite: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.width(76.dp),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.58f),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
    ) {
        Column(
            modifier = Modifier.fillMaxHeight().padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceEvenly,
        ) {
            RailIconCompact(Icons.Rounded.Close, stringResource(R.string.swipe_action_keep), Color(0xFF68A7D8), onKeep)
            RailIconCompact(Icons.Rounded.FavoriteBorder, stringResource(R.string.swipe_action_favorite), Color(0xFFE6A63E), onFavorite)
            RailIconCompact(Icons.Rounded.Delete, stringResource(R.string.swipe_action_delete), Color(0xFFE66A6A), onDelete)
        }
    }
}

@Composable
private fun RailIconCompact(icon: ImageVector, description: String, color: Color, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Surface(
            modifier = Modifier.size(42.dp).clickable(onClick = onClick).focusable(),
            shape = CircleShape,
            color = color.copy(alpha = 0.18f),
            border = androidx.compose.foundation.BorderStroke(1.dp, color.copy(alpha = 0.32f)),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = description, tint = color, modifier = Modifier.size(22.dp))
            }
        }
        Text(description, style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun MediaActionRail(
    onKeep: () -> Unit,
    onFavorite: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    deletedCount: Int = 0,
) {
    Surface(
        modifier = modifier.width(72.dp),
        shape = RoundedCornerShape(34.dp),
        color = Color.Black.copy(alpha = 0.10f),
        border = androidx.compose.foundation.BorderStroke(1.dp, adaptiveWhiteBorder(0.18f)),
    ) {
        Column(
            modifier = Modifier.fillMaxHeight().padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceEvenly,
        ) {
            ProgressBubble(deletedCount)
            RailIcon(Icons.Rounded.FavoriteBorder, stringResource(R.string.swipe_action_favorite), onFavorite)
            RailIcon(Icons.Rounded.Delete, stringResource(R.string.swipe_action_delete), onDelete)
            RailIcon(Icons.Rounded.Share, stringResource(R.string.swipe_action_keep), onKeep)
        }
    }
}

@Composable
private fun ProgressBubble(value: Int) {
    Box(
        modifier = Modifier.size(54.dp).drawBehind {
            drawCircle(color = Color.White.copy(alpha = 0.12f))
            drawArc(
                color = Color.White.copy(alpha = 0.72f),
                startAngle = -90f,
                sweepAngle = (value.coerceAtLeast(1) % 10) * 36f,
                useCenter = false,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 4.dp.toPx()),
            )
        },
        contentAlignment = Alignment.Center,
    ) {
        Text(value.toString(), style = MaterialTheme.typography.titleMedium, color = Color.White)
    }
}

@Composable
private fun RailIcon(icon: ImageVector, description: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(54.dp)) {
        Icon(icon, contentDescription = description, tint = Color.White, modifier = Modifier.size(28.dp))
    }
}

@Composable
fun MediaActionRow(onKeep: () -> Unit, onFavorite: () -> Unit, onDelete: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ActionBubble(Icons.Rounded.Close, stringResource(R.string.swipe_action_keep), onKeep)
        ActionBubble(Icons.Rounded.FavoriteBorder, stringResource(R.string.swipe_action_favorite), onFavorite, large = true)
        ActionBubble(Icons.Rounded.Delete, stringResource(R.string.swipe_action_delete), onDelete)
    }
}

@Composable
private fun ActionBubble(icon: ImageVector, label: String, onClick: () -> Unit, large: Boolean = false) {
    Surface(
        modifier = Modifier.size(if (large) 68.dp else 58.dp).clip(CircleShape).clickable(onClick = onClick).focusable(),
        shape = CircleShape,
        color = adaptiveWhiteSurface(0.32f),
        border = androidx.compose.foundation.BorderStroke(1.dp, adaptiveWhiteBorder(0.38f)),
    ) {
        Box(contentAlignment = Alignment.Center) { Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.primary) }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PhotoGrid(photos: List<PhotoEntity>, modifier: Modifier = Modifier, onPhotoClick: ((PhotoEntity) -> Unit)? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val gridState = rememberLazyStaggeredGridState()
    var playingMotionPhotoId by remember { mutableStateOf<Long?>(null) }
    PhotoGridPrefetch(photos = photos, gridState = gridState)
    LazyVerticalStaggeredGrid(
        columns = StaggeredGridCells.Adaptive(118.dp),
        state = gridState,
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalItemSpacing = 7.dp,
    ) {
        items(photos, key = { it.id }) { photo ->
            val shape = RoundedCornerShape(18.dp)
            val thumbnailModel = remember(photo.mediaStoreId, photo.updatedAt) {
                photoThumbnailImageRequest(context, photo)
            }
            val canPlayMotion = (photo.isMotionPhoto || photo.motionPhotoNeedsDetection || photo.isSeparateVideo || !photo.motionVideoUri.isNullOrBlank()) && !photo.isGif
            var motionSource by remember(photo.id) { mutableStateOf<MotionPhotoPlaybackSource.Ready?>(null) }
            var motionLoading by remember(photo.id) { mutableStateOf(false) }
            Surface(
                modifier = Modifier.aspectRatio(photoWallAspectRatio(photo)).morphAnchor("grid-photo:" + photo.id,
                    image = thumbnailModel, imageAspectRatio = photoDisplayAspectRatio(photo)),
                shape = shape,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.18f),
                shadowElevation = 0.dp,
            ) {
                Box(Modifier.fillMaxSize()) {
                    val preview = motionSource.takeIf { playingMotionPhotoId == photo.id }
                    if (preview != null) {
                        InlineMotionPhotoPlayer(
                            uri = preview.uri,
                            modifier = Modifier.fillMaxSize().clip(shape),
                            playOnce = true,
                            onEnded = { motionSource = null; if (playingMotionPhotoId == photo.id) playingMotionPhotoId = null },
                        )
                    } else {
                        AsyncImage(
                            model = thumbnailModel,
                            contentDescription = photo.displayName,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(shape)
                                .then(
                                    Modifier.pointerInput(photo.id, canPlayMotion) {
                                        detectTapGestures(
                                            onLongPress = {
                                                if (canPlayMotion && !motionLoading) {
                                                    motionLoading = true
                                                    scope.launch {
                                                        when (val source = resolveMotionPhotoPlaybackSource(context, photo)) {
                                                            is MotionPhotoPlaybackSource.Ready -> {
                                                                playingMotionPhotoId = photo.id
                                                                motionSource = source
                                                            }
                                                            is MotionPhotoPlaybackSource.Unavailable -> Unit
                                                        }
                                                        motionLoading = false
                                                    }
                                                }
                                            },
                                            onTap = { onPhotoClick?.invoke(photo) },
                                        )
                                    }
                                ),
                            contentScale = ContentScale.Crop,
                        )
                    }
                    PhotoDynamicBadgeRow(
                        photo = photo,
                        modifier = Modifier.align(Alignment.TopStart).padding(7.dp),
                        compact = true,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PhotoGridPrefetch(
    photos: List<PhotoEntity>,
    gridState: LazyStaggeredGridState,
) {
    val context = LocalContext.current
    val imagePolicy = remember { imagePrefetchPolicy(context.isLowRamDevice()) }
    LaunchedEffect(photos) {
        photos
            .take(imagePolicy.initialGridCount)
            .chunked(12)
            .forEach { chunk ->
                chunk.forEach { photo ->
                    context.imageLoader.executeIfNotCached(photoThumbnailImageRequest(context, photo))
                }
                delay(45)
            }
    }
    LaunchedEffect(photos, gridState) {
        snapshotFlow {
            val visible = gridState.layoutInfo.visibleItemsInfo
            val first = visible.minOfOrNull { it.index } ?: 0
            val last = visible.maxOfOrNull { it.index } ?: -1
            first to last
        }
            .distinctUntilChanged()
            .collectLatest { (firstIndex, lastIndex) ->
                if (lastIndex < 0 || photos.isEmpty()) return@collectLatest
                delay(80)
                val start = (firstIndex - imagePolicy.visibleBeforeCount).coerceAtLeast(0).coerceAtMost(photos.size)
                val end = (lastIndex + imagePolicy.visibleAfterCount).coerceAtLeast(start).coerceAtMost(photos.size)
                photos.subList(start, end).chunked(8).forEach { chunk ->
                    chunk.forEach { photo ->
                        context.imageLoader.executeIfNotCached(photoThumbnailImageRequest(context, photo))
                    }
                    delay(24)
                }
            }
    }
}

@Composable
private fun PhotoDynamicBadgeRow(
    photo: PhotoEntity,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val labels = photoMediaBadges(photo)
    val hasMotion = (photo.isMotionPhoto || photo.motionPhotoNeedsDetection || photo.isSeparateVideo || !photo.motionVideoUri.isNullOrBlank()) && !photo.isGif
    if (labels.isEmpty() && !hasMotion) return
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (hasMotion) MotionPhotoTinyIcon()
        val visibleLabels = if (compact) {
            labels.filterNot { it.contains(stringResource(R.string.media_badge_motion)) || it.contains("Live", ignoreCase = true) || it.contains("Motion", ignoreCase = true) }.take(1)
        } else {
            labels.take(2)
        }
        visibleLabels.forEach { label ->
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color.Black.copy(alpha = 0.58f),
                contentColor = Color.White,
                border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
            ) {
                Text(
                    text = label,
                    modifier = Modifier.padding(horizontal = if (compact) 7.dp else 10.dp, vertical = if (compact) 3.dp else 5.dp),
                    style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }
    }
}

private fun photoWallAspectRatio(photo: PhotoEntity): Float {
    return photoDisplayAspectRatio(photo).coerceIn(0.50f, 2.15f)
}

@Composable
private fun MotionPhotoTinyIcon(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.size(24.dp),
        shape = CircleShape,
        color = Color.Black.copy(alpha = 0.58f),
        contentColor = Color.White,
        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.20f)),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.PlayCircle, contentDescription = stringResource(R.string.media_kind_motion), modifier = Modifier.size(15.dp), tint = Color.White)
        }
    }
}

@Composable
fun VideoCard(video: VideoEntity, onAction: (SwipeAction) -> Unit) {
    GlassSurface(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(24.dp))) {
                AsyncImage(
                    model = videoContentUri(video),
                    contentDescription = video.displayName,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
                Text(
                    formatDuration(video.duration),
                    modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp).background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(999.dp)).padding(horizontal = 10.dp, vertical = 5.dp),
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(video.displayName, style = MaterialTheme.typography.titleMedium)
            Text("${video.folderName} · ${formatSize(video.size)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(10.dp))
            MediaActionRow(
                onKeep = { onAction(SwipeAction.Keep) },
                onFavorite = { onAction(SwipeAction.Favorite) },
                onDelete = { onAction(SwipeAction.Delete) },
            )
        }
    }
}

private fun photoDisplayAspectRatio(photo: PhotoEntity): Float {
    val minRatio = when {
        photo.isLongImage -> 0.42f
        photo.isScreenshot -> 0.46f
        else -> 0.50f
    }
    // Keep the real photo orientation visible for common phone screenshots and panoramas,
    // while still bounding extreme long images so the card remains usable.
    return correctedPhotoAspectRatio(photo, minRatio = minRatio, maxRatio = 2.20f)
}



@Composable
private fun adaptiveWhiteSurface(lightAlpha: Float): Color {
    val oledDark = MaterialTheme.colorScheme.background.luminance() < 0.03f
    return if (oledDark) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.70f) else Color.White.copy(alpha = lightAlpha)
}

@Composable
private fun adaptiveWhiteBorder(lightAlpha: Float): Color {
    val oledDark = MaterialTheme.colorScheme.background.luminance() < 0.03f
    return if (oledDark) MaterialTheme.colorScheme.outline.copy(alpha = 0.58f) else Color.White.copy(alpha = lightAlpha)
}
