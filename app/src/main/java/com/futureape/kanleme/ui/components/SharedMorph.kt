package com.futureape.kanleme.ui.components

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.focus.focusProperties
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.ui.Alignment
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.size.Precision
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlin.math.atan2
import kotlin.math.roundToInt
import kotlin.math.abs

/** One reversible clock drives geometry, material and content; text is never scaled. */
object MorphMotion {
    const val DurationMillis = 340
    const val PageMillis = 240
    const val PeerMillis = 160
    private const val ImageHandoffStart = 0.72f
    val Easing = CubicBezierEasing(0.22f, 0f, 0.08f, 1f)
    // Keep the source opaque while the destination expands from its anchor.
    fun anchoredExit() = fadeOut(tween(durationMillis = 80, delayMillis = DurationMillis, easing = Easing))
    fun duration(from: Float, to: Float, fullDuration: Int = DurationMillis) = if (from == to) 0 else
        (fullDuration * abs(to - from)).roundToInt().coerceIn(80, fullDuration)
    fun contentAlpha(progress: Float) = ((progress - 0.22f) / 0.58f).coerceIn(0f, 1f)
    fun sourceAlpha(progress: Float) = (1f - progress / 0.62f).coerceIn(0f, 1f)
    fun imageHandoff(progress: Float) = ((progress - ImageHandoffStart) / (1f - ImageHandoffStart)).coerceIn(0f, 1f)
    fun photoBackdropAlpha(progress: Float) = (progress / ImageHandoffStart).coerceIn(0f, 1f)
    fun bounds(source: Rect, target: Rect, progress: Float): Rect {
        val p = progress.coerceIn(0f, 1f)
        fun between(a: Float, b: Float) = a + (b - a) * p
        return Rect(between(source.left, target.left), between(source.top, target.top),
            between(source.right, target.right), between(source.bottom, target.bottom))
    }
}

data class MorphOrigin(
    val id: String,
    val owner: String,
    val bounds: Rect,
    val cornerRadius: Dp = 28.dp,
    val color: Color = Color(0xFF171717),
    val image: Any? = null,
    val icon: ImageVector? = null,
    val tint: Color = Color.White,
    val rotation: Float = 0f,
    val imageAspectRatio: Float? = null,
    val photo: MorphPhoto? = null,
)

data class MorphPhoto(
    val photoId: Long,
    val version: Long,
    val painter: Painter?,
    val regionViewerCandidate: Boolean,
) {
    val decodedSize: Size?
        get() = painter?.intrinsicSize?.takeIf {
            it.isSpecified && it.width.isFinite() && it.height.isFinite() && it.width > 0f && it.height > 0f
        }

    val usesRegionViewer: Boolean
        get() = regionViewerCandidate && (decodedSize?.let { it.height > it.width * 3f } ?: true)
}

internal class PhotoMorphGeometry(
    private val card: Rect,
    viewer: Rect,
    photoSize: Size,
) {
    // Interpolate two uniformly scaled copies of the same photo. The moving clip reveals
    // the areas that were cropped by the card as the picture settles into the viewer.
    private val croppedPhoto = scaledPhotoBounds(card, photoSize, ContentScale.Crop)
    private val fittedPhoto = scaledPhotoBounds(viewer, photoSize, ContentScale.Fit)

    fun imageBounds(progress: Float) = MorphMotion.bounds(croppedPhoto, fittedPhoto, progress)
    fun clipBounds(progress: Float) = MorphMotion.bounds(card, fittedPhoto, progress)

    private fun scaledPhotoBounds(viewport: Rect, photoSize: Size, scale: ContentScale): Rect {
        val factor = scale.computeScaleFactor(photoSize, viewport.size)
        val halfSize = Offset(photoSize.width * factor.scaleX / 2f, photoSize.height * factor.scaleY / 2f)
        return Rect(viewport.center - halfSize, viewport.center + halfSize)
    }
}

internal class MovingMorphPhoto(val photoId: Long, val isMoving: () -> Boolean)
internal val LocalMovingMorphPhoto = staticCompositionLocalOf<MovingMorphPhoto?> { null }

@Stable
class MorphRegistry {
    val anchors = mutableStateMapOf<String, MorphOrigin>()
    private var pendingSince = 0L
    var pending: MorphOrigin? = null
        set(value) {
            field = value
            pendingSince = System.nanoTime()
        }
    private val hiddenOrigins = mutableStateMapOf<Any, String>()
    private val unavailableReturnOrigins = mutableStateMapOf<String, Unit>()
    var modalDepth by mutableStateOf(0)
    private val entryOrigins = mutableMapOf<String, MorphOrigin?>()
    private val stack = mutableListOf<String>()
    private val observedEntries = mutableSetOf<String>()
    var movingEntryId: String? = null
        private set
    private var currentEntryId: String? = null

    // Called once per navigation change, before composing either destination.
    fun navigateTo(entryId: String): MorphOrigin? {
        if (entryId != currentEntryId) {
            val existingIndex = stack.indexOf(entryId)
            if (existingIndex >= 0) {
                movingEntryId = currentEntryId
                while (stack.size > existingIndex + 1) stack.removeAt(stack.lastIndex)
            } else {
                entryOrigins[entryId] = takePending(currentEntryId) ?: entryOrigins[entryId]
                stack += entryId
                movingEntryId = entryId
            }
            currentEntryId = entryId
            pending = null
        }
        return movingEntryId?.let(entryOrigins::get)
    }

    fun originFor(entryId: String) = entryOrigins[entryId]
    fun hasOrigin(owner: String, destination: String) = originFor(destination)?.owner == owner

    fun takePending(owner: String?): MorphOrigin? {
        val origin = pending?.takeIf { it.owner == owner && System.nanoTime() - pendingSince < 500_000_000L }
        pending = null
        return origin
    }

    fun hideOrigin(token: Any, originId: String) { hiddenOrigins[token] = originId }
    fun revealOrigin(token: Any) { hiddenOrigins.remove(token) }
    fun isOriginHidden(originId: String) = hiddenOrigins.containsValue(originId)

    fun setReturnOriginAvailable(entryId: String, available: Boolean) {
        if (available) unavailableReturnOrigins.remove(entryId)
        else unavailableReturnOrigins[entryId] = Unit
    }

    fun isReturnOriginAvailable(entryId: String) = entryId !in unavailableReturnOrigins

    fun releaseDisposed(entryId: String) {
        if (entryId !in stack) entryOrigins.remove(entryId)
    }

    internal fun observeEntryLifecycle(entryId: String, lifecycle: Lifecycle) {
        if (lifecycle.currentState == Lifecycle.State.DESTROYED) {
            forgetEntry(entryId)
            return
        }
        if (!observedEntries.add(entryId)) return
        val observer = object : LifecycleEventObserver {
            override fun onStateChanged(source: LifecycleOwner, event: Lifecycle.Event) {
                if (event != Lifecycle.Event.ON_DESTROY) return
                source.lifecycle.removeObserver(this)
                forgetEntry(entryId)
            }
        }
        lifecycle.addObserver(observer)
    }

    private fun forgetEntry(entryId: String) {
        observedEntries.remove(entryId)
        stack.remove(entryId)
        entryOrigins.remove(entryId)
        unavailableReturnOrigins.remove(entryId)
        if (pending?.owner == entryId) pending = null
    }
}

val LocalMorphRegistry = staticCompositionLocalOf<MorphRegistry?> { null }
val LocalMorphOwner = staticCompositionLocalOf { "root" }
val LocalMorphAnimationsEnabled = staticCompositionLocalOf { true }

/** Register the actual object, without consuming its click or changing its layout. */
fun Modifier.morphAnchor(
    id: String,
    cornerRadius: Dp = 28.dp,
    color: Color = Color(0xFF171717),
    image: Any? = null,
    icon: ImageVector? = null,
    tint: Color = Color.White,
    imageAspectRatio: Float? = null,
    photo: MorphPhoto? = null,
): Modifier = composed {
    val registry = LocalMorphRegistry.current ?: return@composed this
    val owner = LocalMorphOwner.current
    val key = "$owner/$id"
    val visual = MorphOrigin(
        key, owner, Rect.Zero, cornerRadius, color, image, icon, tint,
        imageAspectRatio = imageAspectRatio, photo = photo,
    )
    val latestVisual by rememberUpdatedState(visual)
    if (photo != null) {
        SideEffect {
            // A decoded photo can become available without the anchor moving or resizing.
            registry.anchors[key]?.let { registered ->
                val updated = visual.copy(bounds = registered.bounds, rotation = registered.rotation)
                if (registered != updated) registry.anchors[key] = updated
            }
        }
    }
    DisposableEffect(registry, key) {
        onDispose { registry.anchors.remove(key) }
    }
    this
        .onGloballyPositioned { coordinates ->
            if (coordinates.boundsInRoot().isEmpty) {
                registry.anchors.remove(key)
                return@onGloballyPositioned
            }
            val topLeft = coordinates.localToRoot(Offset.Zero)
            val topRight = coordinates.localToRoot(Offset(coordinates.size.width.toFloat(), 0f))
            val bottomLeft = coordinates.localToRoot(Offset(0f, coordinates.size.height.toFloat()))
            val center = coordinates.localToRoot(Offset(coordinates.size.width / 2f, coordinates.size.height / 2f))
            val halfSize = Offset((topRight - topLeft).getDistance() / 2f, (bottomLeft - topLeft).getDistance() / 2f)
            val angle = atan2(topRight.y - topLeft.y, topRight.x - topLeft.x) * 180f / Math.PI.toFloat()
            val origin = latestVisual.copy(bounds = Rect(center - halfSize, center + halfSize), rotation = angle)
            if (registry.anchors[key] != origin) registry.anchors[key] = origin
        }
        .pointerInput(registry, key) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val up = waitForUpOrCancellation(PointerEventPass.Initial)
                if (up != null && (up.position - down.position).getDistance() <= viewConfiguration.touchSlop) {
                    registry.pending = registry.anchors[key]
                }
            }
        }
        .graphicsLayer { alpha = if (registry.isOriginHidden(key)) 0f else 1f }
}

/** Navigation keeps its own back stack and saved scroll state; only its surface morphs. */
@Composable
fun MorphDestination(
    entryId: String,
    scope: AnimatedVisibilityScope,
    background: Color,
    imageDestination: Boolean = false,
    morphEnabled: Boolean = true,
    entryLifecycle: Lifecycle? = null,
    content: @Composable () -> Unit,
) {
    val registry = LocalMorphRegistry.current
    val currentEntry = LocalMorphOwner.current
    val animationsEnabled = LocalMorphAnimationsEnabled.current
    val origin = registry?.originFor(entryId)
    if (registry != null && entryLifecycle != null) {
        SideEffect { registry.observeEntryLifecycle(entryId, entryLifecycle) }
    }
    DisposableEffect(registry, entryId) {
        onDispose { registry?.releaseDisposed(entryId) }
    }
    CompositionLocalProvider(LocalMorphOwner provides entryId) {
        if (!morphEnabled) {
            content()
        } else {
            val drawnOrigin: MorphOrigin?
            val progress: () -> Float
            if (origin != null) {
                val opening = registry.movingEntryId == entryId
                // While seeking back, Navigation keeps the outgoing entry current until the gesture commits.
                val canReturn = currentEntry == entryId || currentEntry == origin.owner
                val returning = canReturn && scope.transition.targetState == EnterExitState.PostExit
                val canUseReturnOrigin = registry.isReturnOriginAvailable(entryId)
                val entrance = remember(origin.id) { Animatable(if (opening && animationsEnabled) 0f else 1f) }
                LaunchedEffect(entrance, returning, animationsEnabled) {
                    if (!animationsEnabled) {
                        entrance.snapTo(1f)
                    } else if (!returning) {
                        entrance.animateTo(1f, tween(MorphMotion.duration(entrance.value, 1f), easing = MorphMotion.Easing))
                    }
                }
                val returnProgress = scope.transition.animateFloat(
                    transitionSpec = { tween(if (animationsEnabled) MorphMotion.DurationMillis else 0, easing = MorphMotion.Easing) },
                    label = "destination_morph_return",
                ) { state ->
                    if (state == EnterExitState.PostExit && canReturn && animationsEnabled) 0f else 1f
                }
                progress = remember(entrance, returnProgress, animationsEnabled) {
                    { if (animationsEnabled) entrance.value * returnProgress.value else 1f }
                }
                var trackingReturn by remember(origin.id) { mutableStateOf(false) }
                var returnOrigin by remember(origin.id) { mutableStateOf<MorphOrigin?>(null) }
                LaunchedEffect(returning, origin.id, canUseReturnOrigin) {
                    if (returning) {
                        returnOrigin = if (canUseReturnOrigin) registry.anchors[origin.id] else null
                        trackingReturn = true
                        if (canUseReturnOrigin && returnOrigin == null) {
                            returnOrigin = snapshotFlow { registry.anchors[origin.id] to progress() }
                                .first { (anchor, value) -> anchor != null || value < 0.94f }.first
                        }
                    } else if (trackingReturn) {
                        snapshotFlow { progress() }.first { it >= 0.999f }
                        trackingReturn = false
                        returnOrigin = null
                    }
                }
                val attachedOrigin = when {
                    trackingReturn -> returnOrigin
                    returning -> if (canUseReturnOrigin) registry.anchors[origin.id] else null
                    else -> origin
                }
                val attachedPhoto = attachedOrigin?.photo
                drawnOrigin = if (imageDestination && attachedOrigin != null && attachedPhoto != null) {
                    val captured = origin.photo
                    val preview = attachedPhoto.painter ?: captured
                        ?.takeIf { it.photoId == attachedPhoto.photoId && it.version == attachedPhoto.version }
                        ?.painter
                    val resolved = attachedPhoto.copy(painter = preview)
                    attachedOrigin.copy(photo = resolved).takeIf {
                        resolved.decodedSize != null && !resolved.usesRegionViewer
                    }
                } else attachedOrigin
                val inMotion by remember(progress) { derivedStateOf { progress() < 1f } }
                val hiddenAnchor = drawnOrigin?.id?.takeIf { inMotion && animationsEnabled }
                DisposableEffect(registry, entryId, hiddenAnchor) {
                    if (hiddenAnchor != null) registry.hideOrigin(entryId, hiddenAnchor)
                    onDispose { registry.revealOrigin(entryId) }
                }
            } else {
                drawnOrigin = null
                progress = { 1f }
            }
            // Keep the same saveable-state scope when the origin is missing after recreation.
            MorphFrame(
                origin = drawnOrigin,
                progress = progress,
                background = background,
                imageDestination = imageDestination,
                content = content,
            )
        }
    }
}

/** Retains content until collapse finishes, and reverses from its current geometry. */
@Composable
fun MorphOverlay(
    visible: Boolean,
    modifier: Modifier = Modifier,
    background: Color = Color.Black,
    source: MorphOrigin? = null,
    gestureProgress: Float? = null,
    targetBounds: Rect? = null,
    targetCornerRadius: Dp = 0.dp,
    scrim: Boolean = false,
    imageDestination: Boolean = false,
    onDismiss: () -> Unit,
    onClosed: () -> Unit = {},
    content: @Composable () -> Unit,
) {
    RetainedMorphOverlay(
        visible = visible,
        source = source,
        gestureProgress = gestureProgress,
        onDismiss = onDismiss,
        onClosed = onClosed,
    ) { origin, progress ->
        MorphFrame(
            origin = origin,
            progress = progress,
            background = background,
            modifier = modifier.zIndex(30f),
            targetBounds = targetBounds,
            targetCornerRadius = targetCornerRadius,
            scrim = scrim,
            imageDestination = imageDestination,
            content = content,
        )
    }
}

@Composable
internal fun RetainedMorphOverlay(
    visible: Boolean,
    source: MorphOrigin?,
    gestureProgress: Float?,
    onDismiss: () -> Unit,
    onClosed: () -> Unit,
    duration: Int = MorphMotion.DurationMillis,
    easing: androidx.compose.animation.core.Easing = MorphMotion.Easing,
    targetReady: Boolean = true,
    content: @Composable (MorphOrigin?, () -> Float) -> Unit,
) {
    val registry = LocalMorphRegistry.current
    val owner = LocalMorphOwner.current
    val overlayToken = remember { Any() }
    val animationsEnabled = LocalMorphAnimationsEnabled.current
    val progress = remember { Animatable(if (visible && !animationsEnabled) 1f else 0f) }
    val readProgress = remember(progress) { { progress.value } }
    var origin by remember { mutableStateOf<MorphOrigin?>(null) }
    var retained by remember { mutableStateOf(false) }
    val latestClosed by rememberUpdatedState(onClosed)
    val latestDismiss by rememberUpdatedState(onDismiss)
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    var backProgress by remember { mutableStateOf<Float?>(null) }
    val effectiveGestureProgress = gestureProgress ?: backProgress?.let { 1f - it }
    LaunchedEffect(visible, effectiveGestureProgress, animationsEnabled, targetReady) {
        if (visible && !retained) {
            val tappedOrigin = registry?.takePending(owner)
            origin = source ?: tappedOrigin
            retained = true
            registry?.let { it.modalDepth += 1 }
        }
        if (visible && animationsEnabled) {
            if (!targetReady) return@LaunchedEffect
            origin?.let { registry?.hideOrigin(overlayToken, it.id) }
        }
        if (!visible) {
            keyboard?.hide()
            focusManager.clearFocus()
        }
        if (!animationsEnabled) {
            progress.snapTo(if (visible) 1f else 0f)
        } else if (effectiveGestureProgress != null && visible) {
            progress.snapTo(effectiveGestureProgress.coerceIn(0f, 1f))
        } else {
            val target = if (visible) 1f else 0f
            progress.animateTo(target, tween(MorphMotion.duration(progress.value, target, duration), easing = easing))
        }
        if (!visible && progress.value == 0f && retained) {
            retained = false
            registry?.let { it.modalDepth = (it.modalDepth - 1).coerceAtLeast(0) }
            registry?.revealOrigin(overlayToken)
            latestClosed()
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            registry?.revealOrigin(overlayToken)
            if (retained) registry?.let { it.modalDepth = (it.modalDepth - 1).coerceAtLeast(0) }
        }
    }
    PredictiveBackHandler(enabled = retained || visible) { events ->
        keyboard?.hide()
        focusManager.clearFocus()
        try {
            events.collect { backProgress = it.progress }
            backProgress = null
            latestDismiss()
        } catch (_: CancellationException) {
            backProgress = null
        }
    }
    if (retained || visible) {
        // A missing/offscreen source uses a small centered collapse instead of a stale position.
        val attached = origin?.let { registry?.anchors?.get(it.id) }
        val displayedOrigin = if (!visible && registry != null) attached else origin ?: source
        content(displayedOrigin, readProgress)
    }
}

/** Inline modal: its measured panel is the destination, rather than a separate window. */
@Composable
fun MorphPanel(
    visible: Boolean,
    background: Color,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    alignment: Alignment = Alignment.Center,
    onClosed: () -> Unit = {},
    content: @Composable BoxScope.() -> Unit,
) {
    var target by remember { mutableStateOf<Rect?>(null) }
    MorphOverlay(visible = visible, background = background, onDismiss = onDismiss, onClosed = onClosed,
        targetBounds = target, targetCornerRadius = 28.dp, scrim = true) {
        Box(Modifier.fillMaxSize().clickable(onClick = onDismiss)) {
            Box(modifier.align(alignment)
                .onGloballyPositioned { val next = it.boundsInRoot(); if (target != next) target = next }
                .clickable(onClick = {}), content = content)
        }
    }
}

@Composable
private fun MorphFrame(
    origin: MorphOrigin?,
    progress: () -> Float,
    background: Color,
    modifier: Modifier = Modifier,
    targetBounds: Rect? = null,
    targetCornerRadius: Dp = 0.dp,
    scrim: Boolean = false,
    imageDestination: Boolean = false,
    content: @Composable () -> Unit,
) {
    var hostBounds by remember { mutableStateOf(Rect.Zero) }
    val context = LocalContext.current
    val sharedPhoto = origin?.photo?.takeIf { imageDestination && it.decodedSize != null && !it.usesRegionViewer }
    val movingPhoto = remember(sharedPhoto, progress) {
        sharedPhoto?.let { photo -> MovingMorphPhoto(photo.photoId) { progress() < 1f } }
    }
    val sourceImage = remember(origin?.image, origin?.bounds?.size) {
        origin?.image?.let { model ->
            if (model is ImageRequest) model else ImageRequest.Builder(context).data(model)
                .size(origin.bounds.width.roundToInt().coerceAtLeast(1), origin.bounds.height.roundToInt().coerceAtLeast(1))
                .precision(Precision.INEXACT).crossfade(false).build()
        }
    }
    val ready by remember(progress) { derivedStateOf { progress() >= 0.92f } }
    val showSource by remember(progress) { derivedStateOf { progress() < 0.999f } }
    fun sourceBounds(target: Rect): Rect {
        val source = origin?.bounds?.translate(-hostBounds.topLeft)
        return source?.takeIf { !it.isEmpty && it.overlaps(Rect(Offset.Zero, hostBounds.size)) } ?: target
    }
    Box(
        modifier.fillMaxSize()
            .onGloballyPositioned { val next = it.boundsInRoot(); if (hostBounds != next) hostBounds = next }
            .graphicsLayer { alpha = if (origin == null) progress().coerceIn(0f, 1f) else 1f }
            .drawWithCache {
                val path = Path()
                val rotation = Matrix()
                onDrawWithContent {
                    val p = progress().coerceIn(0f, 1f)
                    if (sharedPhoto != null) {
                        drawRect(background, alpha = MorphMotion.photoBackdropAlpha(p))
                        drawContent()
                        return@onDrawWithContent
                    }
                    if (scrim && targetBounds == null) return@onDrawWithContent
                    if (p == 1f && targetBounds == null && targetCornerRadius == 0.dp) {
                        drawRect(background)
                        drawContent()
                        return@onDrawWithContent
                    }
                    val target = targetBounds?.translate(-hostBounds.topLeft) ?: Rect(Offset.Zero, size)
                    val rect = MorphMotion.bounds(sourceBounds(target), target, p)
                    val targetRadius = targetCornerRadius.toPx()
                    val radius = (origin?.cornerRadius?.toPx() ?: targetRadius) * (1f - p) + targetRadius * p
                    path.reset()
                    path.addRoundRect(RoundRect(rect, CornerRadius(radius)))
                    val angle = (origin?.rotation ?: 0f) * (1f - p)
                    if (angle != 0f) {
                        rotation.reset()
                        rotation.translate(rect.center.x, rect.center.y)
                        rotation.rotateZ(angle)
                        rotation.translate(-rect.center.x, -rect.center.y)
                        path.transform(rotation)
                    }
                    if (scrim) drawRect(Color.Black.copy(alpha = 0.34f * p))
                    rotate(angle, rect.center) {
                        drawRoundRect(lerp(origin?.color ?: background, background, p), rect.topLeft,
                            rect.size, CornerRadius(radius))
                    }
                    clipPath(path) { this@onDrawWithContent.drawContent() }
                }
            }
            .pointerInput(ready) {
                if (!ready) awaitPointerEventScope {
                    while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                }
            },
    ) {
        // Always measure text/forms at their final constraints. Only the enclosing surface changes.
        Box(Modifier.fillMaxSize()
            .focusProperties { canFocus = ready }.focusGroup()
            .graphicsLayer {
                alpha = when {
                    origin == null -> 1f
                    sharedPhoto != null || (imageDestination && origin.image != null) ->
                        MorphMotion.imageHandoff(progress())
                    else -> MorphMotion.contentAlpha(progress())
                }
            }
            .then(if (!ready) Modifier.clearAndSetSemantics {} else Modifier)) {
            CompositionLocalProvider(LocalMovingMorphPhoto provides movingPhoto, content = content)
        }
        if (sharedPhoto != null) {
            Box(Modifier.fillMaxSize().drawWithCache {
                val viewport = Rect(Offset.Zero, size)
                val card = origin.bounds.translate(-hostBounds.topLeft)
                val painter = requireNotNull(sharedPhoto.painter)
                val photoSize = requireNotNull(sharedPhoto.decodedSize)
                val geometry = PhotoMorphGeometry(card, viewport, photoSize)
                val path = Path()

                onDrawBehind {
                    val p = progress().coerceIn(0f, 1f)
                    if (p == 1f) return@onDrawBehind
                    val clip = geometry.clipBounds(p)
                    val image = geometry.imageBounds(p)
                    val radius = origin.cornerRadius.toPx() * (1f - p)
                    path.reset()
                    path.addRoundRect(RoundRect(clip, CornerRadius(radius)))
                    rotate(origin.rotation * (1f - p), clip.center) {
                        clipPath(path) {
                            drawRect(background, topLeft = clip.topLeft, size = clip.size)
                            translate(image.left, image.top) {
                                with(painter) { draw(image.size) }
                            }
                        }
                    }
                }
            })
        } else if (showSource && (origin?.image != null || origin?.icon != null)) {
            Layout(
                content = {
                    if (origin.image != null) {
                        AsyncImage(model = sourceImage, contentDescription = null, contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize())
                    } else if (origin.icon != null) {
                        Icon(origin.icon, contentDescription = null, tint = origin.tint, modifier = Modifier.size(30.dp))
                    }
                },
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    alpha = if (imageDestination && origin.image != null) 1f - MorphMotion.imageHandoff(progress())
                    else MorphMotion.sourceAlpha(progress())
                },
            ) { measurables, constraints ->
                val target = targetBounds?.translate(-hostBounds.topLeft)
                    ?: Rect(0f, 0f, constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
                val ratio = origin.imageAspectRatio ?: sourceBounds(target).let { it.width / it.height.coerceAtLeast(1f) }
                val fitWidth = minOf(target.width, target.height * ratio)
                val fitHeight = fitWidth / ratio.coerceAtLeast(0.01f)
                val imageTarget = if (imageDestination) Rect(target.center - Offset(fitWidth / 2f, fitHeight / 2f),
                    target.center + Offset(fitWidth / 2f, fitHeight / 2f)) else target
                val rect = MorphMotion.bounds(sourceBounds(target), imageTarget, progress())
                val image = origin.image != null
                val width = if (image) rect.width.roundToInt().coerceAtLeast(1) else 30.dp.roundToPx()
                val height = if (image) rect.height.roundToInt().coerceAtLeast(1) else 30.dp.roundToPx()
                val child = measurables.single().measure(Constraints.fixed(width, height))
                layout(constraints.maxWidth, constraints.maxHeight) {
                    child.placeWithLayer((rect.center.x - width / 2f).roundToInt(), (rect.center.y - height / 2f).roundToInt()) {
                        rotationZ = origin.rotation * (1f - progress())
                    }
                }
            }
        }
    }
}
