package com.futureape.kanleme.ui.screens

import android.content.ContentUris
import android.net.Uri
import android.provider.MediaStore
import android.view.LayoutInflater
import androidx.activity.compose.BackHandler
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import androidx.media3.common.AudioAttributes
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import com.futureape.kanleme.data.local.VideoEntity
import com.futureape.kanleme.data.repository.CleaningScope
import com.futureape.kanleme.data.repository.DashboardStats
import com.futureape.kanleme.data.repository.SwipeAction
import com.futureape.kanleme.data.settings.AppSettings
import com.futureape.kanleme.data.settings.ThemeMode
import com.futureape.kanleme.data.settings.VideoDisplayMode
import com.futureape.kanleme.R
import com.futureape.kanleme.ui.components.AdaptiveWidthInfo
import com.futureape.kanleme.ui.components.EmptyState
import com.futureape.kanleme.ui.components.LocalMorphAnimationsEnabled
import com.futureape.kanleme.ui.theme.KanlemeTheme
import com.futureape.kanleme.ui.util.HapticKit
import com.futureape.kanleme.ui.util.LocalMediaThumbnail
import com.futureape.kanleme.ui.util.formatDuration
import com.futureape.kanleme.ui.util.formatSize
import com.futureape.kanleme.ui.util.rememberHapticKit
import com.futureape.kanleme.ui.util.shareVideo
import com.futureape.kanleme.ui.viewmodel.KanlemeViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val ReelRailTouchSize = 48.dp
private val ReelRailWidth = 58.dp
private val ReelRailEndPadding = 12.dp
private val ReelRailProgressClearance = 30.dp
private val ReelRailHeaderClearance = 88.dp
private val ReelRailIconSize = 32.dp
private val ReelRailItemPadding = 2.dp
private const val ReelRailActionCount = 4

private data class VideoCleanPresentation(
    val videos: List<VideoEntity>,
    val preparing: Boolean,
    val dashboard: DashboardStats,
    val scope: CleaningScope,
    val actionCount: Int,
    val pendingKeepCount: Int,
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VideoCleanScreen(
    viewModel: KanlemeViewModel,
    bottomContentPadding: Dp = 28.dp,
    isActive: Boolean,
    onBack: () -> Unit,
) {
    val rawVideos by viewModel.videoDeck.collectAsStateWithLifecycle()
    val deckPreparing by viewModel.videoDeckPreparing.collectAsStateWithLifecycle()
    val liveVideos = remember(rawVideos) { rawVideos.distinctBy { it.mediaStoreId } }
    val liveDashboard by viewModel.dashboard.collectAsStateWithLifecycle()
    val liveScope by viewModel.videoScope.collectAsStateWithLifecycle()
    val folders by viewModel.videoFolders.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val settingsLoaded by viewModel.settingsLoaded.collectAsStateWithLifecycle()
    val liveActionCount by viewModel.videoSessionActionCount.collectAsStateWithLifecycle()
    val pendingVideoKeeps by viewModel.pendingVideoKeeps.collectAsStateWithLifecycle()
    val livePresentation = VideoCleanPresentation(
        liveVideos, deckPreparing, liveDashboard, liveScope, liveActionCount, pendingVideoKeeps.size,
    )
    val lastPresentation = remember { mutableStateOf(livePresentation) }
    // The session can clear its queue immediately while the outgoing destination still draws it.
    SideEffect { if (isActive) lastPresentation.value = livePresentation }
    val (videos, preparing, dashboard, scope, videoSessionActionCount, pendingKeepCount) =
        if (isActive) livePresentation else lastPresentation.value
    val haptics = rememberHapticKit(settings)
    val uiScope = rememberCoroutineScope()
    var showGuide by remember { mutableStateOf(false) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var showFolderPicker by rememberSaveable { mutableStateOf(false) }
    val videoChromeVisible = settingsLoaded && settings.videoChromeVisible
    var sessionMuted by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val videoMuted = sessionMuted ?: settings.videoDefaultMuted
    val pagerState = rememberPagerState(pageCount = { videos.size.coerceAtLeast(1) })
    var lastAppliedShuffleSeed by remember { mutableStateOf(scope.randomSeed) }
    var lastSettledPage by remember { mutableIntStateOf(pagerState.settledPage) }
    var lastSettledDeck by remember { mutableStateOf<List<Long>>(emptyList()) }
    val deckIds = remember(videos) { videos.map { it.id } }

    fun leaveCleaning() {
        viewModel.setViewedVideo(videos.getOrNull(pagerState.settledPage))
        onBack()
    }

    BackHandler(enabled = isActive, onBack = ::leaveCleaning)

    LaunchedEffect(isActive, scope.randomSeed, videos.firstOrNull()?.id) {
        if (isActive && scope.sortOrder == "random" && scope.randomSeed != lastAppliedShuffleSeed && videos.isNotEmpty()) {
            lastSettledPage = 0
            pagerState.scrollToPage(0)
            lastAppliedShuffleSeed = scope.randomSeed
        }
    }
    LaunchedEffect(isActive, videos.isNotEmpty(), settings.videoGuideShown) {
        if (isActive) showGuide = videos.isNotEmpty() && !settings.videoGuideShown
    }
    LaunchedEffect(isActive, videos.size) {
        if (isActive && videos.isNotEmpty() && pagerState.currentPage >= videos.size) {
            pagerState.scrollToPage((videos.size - 1).coerceAtLeast(0))
        }
    }
    LaunchedEffect(isActive, pagerState.settledPage, deckIds) {
        if (!isActive) return@LaunchedEffect
        val currentPage = pagerState.settledPage
        if (deckIds == lastSettledDeck) {
            if (currentPage > lastSettledPage) {
                (lastSettledPage until currentPage).forEach { index ->
                    videos.getOrNull(index)?.let(viewModel::markVideoPendingKeep)
                }
            } else if (currentPage < lastSettledPage) {
                (currentPage until lastSettledPage).forEach { index ->
                    videos.getOrNull(index)?.let { viewModel.undoPendingVideoKeep(it.id) }
                }
            }
            if (lastSettledPage != currentPage) haptics.tick()
        }
        viewModel.setViewedVideo(videos.getOrNull(currentPage))
        lastSettledPage = currentPage
        lastSettledDeck = deckIds
    }

    fun performVideoAction(video: VideoEntity, action: SwipeAction) {
        if (!isActive || showGuide) return
        when (action) {
            SwipeAction.Keep -> haptics.keep()
            SwipeAction.Delete -> haptics.delete()
            SwipeAction.Favorite -> haptics.favorite()
        }
        viewModel.onVideoAction(video, action)
    }

    val pageModifier = Modifier.fillMaxSize().then(
        if (isActive) Modifier else Modifier.clearAndSetSemantics {}.pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
            }
        },
    )
    if (videos.isEmpty()) {
        Column(pageModifier.padding(top = 36.dp)) {
            ScreenHeader(stringResource(R.string.video_clean_title), stringResource(R.string.video_clean_subtitle), ::leaveCleaning)
            Box(Modifier.fillMaxSize().padding(18.dp), contentAlignment = Alignment.Center) {
                if (preparing) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        CircularProgressIndicator()
                        Text(stringResource(R.string.video_queue_preparing), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                        Text(stringResource(R.string.video_queue_preparing_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    EmptyState(
                        title = stringResource(R.string.video_queue_empty_title),
                        message = stringResource(R.string.video_queue_empty_body),
                        actionText = stringResource(R.string.video_queue_reload),
                        onAction = { haptics.success(); if (dashboard.videoCount == 0) viewModel.refreshLibrary() else viewModel.loadVideoDeck(scope) },
                    )
                }
            }
        }
        return
    }

    val currentVideoPage = pagerState.currentPage.coerceIn(0, videos.lastIndex)
    val currentVideo = videos.getOrNull(currentVideoPage)
    var actionRailGuideBounds by remember(currentVideo?.id) { mutableStateOf<Rect?>(null) }
    val activeVideoPage = pagerState.targetPage.coerceIn(0, videos.lastIndex)
    val remainingVideos = (dashboard.videoCount - dashboard.processedVideoCount - pendingKeepCount)
        .coerceAtLeast(0)
        .coerceAtLeast(videos.size)
    val sessionProgress = cleaningSessionProgress(
        completedActions = videoSessionActionCount,
        requestedTarget = settings.videoBatchSize,
        availableRemaining = remainingVideos,
    )

    Box(pageModifier.background(Color.Black)) {
        AdaptiveWidthInfo { isMediumOrExpanded, isExpanded ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                VerticalPager(
                    state = pagerState,
                    modifier = videoReelViewport(settings.videoDisplayMode, isMediumOrExpanded, isExpanded),
                    userScrollEnabled = isActive && !showGuide,
                    beyondViewportPageCount = 1,
                    key = { page -> videos.getOrNull(page)?.mediaStoreId ?: page },
                ) { page ->
                    val video = videos.getOrNull(page) ?: return@VerticalPager
                    // Keep the last settled page alive until the pager finishes its transition. Its
                    // player is paused by isCurrent, while its attached Surface holds the last frame.
                    VideoReelPage(
                        video = video,
                        settings = settings,
                        haptics = haptics,
                        shouldPrepare = page == activeVideoPage || page == lastSettledPage,
                        isCurrent = page == activeVideoPage,
                        screenActive = isActive,
                        pageIndex = (dashboard.processedVideoCount + page + 1).coerceAtLeast(1),
                        total = dashboard.videoCount.coerceAtLeast(videos.size),
                        sessionActionCount = videoSessionActionCount,
                        chromeVisible = videoChromeVisible,
                        muted = videoMuted,
                        bottomContentPadding = bottomContentPadding,
                        onToggleDisplayMode = { haptics.tick(); viewModel.toggleVideoDisplayModeQuick() },
                        onFavorite = { performVideoAction(video, SwipeAction.Favorite) },
                        onDelete = { performVideoAction(video, SwipeAction.Delete) },
                        onChromeVisibilityChange = { visible -> viewModel.setVideoChromeVisible(visible) },
                        onRestoreActionRail = {
                            haptics.tick()
                            viewModel.setVideoChromeVisible(true)
                            viewModel.setVideoShowActionRail(true)
                        },
                        onActionRailPositioned = if (showGuide && page == currentVideoPage) {
                            { bounds -> actionRailGuideBounds = bounds }
                        } else null,
                        onMuteChange = { muted -> sessionMuted = muted },
                        onUndo = {
                            if (isActive && !showGuide) {
                                haptics.undo()
                                val videoId = viewModel.undoVideoCleaningAction()
                                if (videoId != null) {
                                    val index = videos.indexOfFirst { it.id == videoId }
                                    if (index >= 0) uiScope.launch { pagerState.animateScrollToPage(index) }
                                }
                            }
                        },
                    )
                }
            }
        }

        VideoReelHeader(
            settings = settings,
            chromeVisible = videoChromeVisible,
            dateMode = scope.dateMode,
            progressPercent = sessionProgress.percent,
            remainingCount = sessionProgress.remaining,
            deletedSizeBytes = dashboard.pendingDeleteBytes,
            onToggleDisplayMode = { haptics.tick(); viewModel.toggleVideoDisplayModeQuick() },
            onDateClick = { haptics.tick(); showDatePicker = true },
            onFolderClick = { haptics.tick(); showFolderPicker = true },
        )

        androidx.compose.animation.AnimatedVisibility(visible = showGuide, modifier = Modifier.fillMaxSize()) {
            VideoPositionGuideOverlay(
                bottomContentPadding = bottomContentPadding,
                actionRailBounds = actionRailGuideBounds,
                onDismiss = { haptics.tick(); showGuide = false; viewModel.markVideoGuideShown() },
            )
        }
        OrganizerDatePickerAnimatedOverlay(
            visible = showDatePicker,
            title = stringResource(R.string.video_date_filter_title),
            currentMode = scope.dateMode,
            onApply = { mode -> haptics.tick(); viewModel.setVideoSessionDateMode(mode) },
            onDismiss = { showDatePicker = false },
        )
        if (currentVideo != null) {
            OrganizerFolderPickerOverlay(
                visible = showFolderPicker && settings.autoMoveOnKeepFavorite,
                title = stringResource(R.string.video_archive_current_title),
                folders = folders.ifEmpty { listOf("DCIM/Camera/", "Movies/", "Download/") },
                onArchive = { path -> haptics.keep(); viewModel.archiveVideoToFolder(currentVideo, path) },
                onDismiss = { showFolderPicker = false },
            )
        }
    }
}


private data class VideoPositionGuideStep(
    @androidx.annotation.StringRes val title: Int,
    @androidx.annotation.StringRes val body: Int,
    val targetAlignment: Alignment,
    val cardAlignment: Alignment,
    val targetWidth: androidx.compose.ui.unit.Dp,
    val targetHeight: androidx.compose.ui.unit.Dp,
    val targetPadding: androidx.compose.foundation.layout.PaddingValues = androidx.compose.foundation.layout.PaddingValues(0.dp),
)

@Composable
private fun VideoPositionGuideOverlay(
    bottomContentPadding: Dp,
    actionRailBounds: Rect?,
    onDismiss: () -> Unit,
) {
    var stepIndex by remember { mutableIntStateOf(0) }
    val steps = listOf(
        VideoPositionGuideStep(
            title = R.string.video_guide_status_title,
            body = R.string.video_guide_status_body,
            targetAlignment = Alignment.TopCenter,
            cardAlignment = Alignment.BottomCenter,
            targetWidth = 340.dp,
            targetHeight = 56.dp,
            targetPadding = androidx.compose.foundation.layout.PaddingValues(top = 42.dp),
        ),
        VideoPositionGuideStep(
            title = R.string.video_guide_player_title,
            body = R.string.video_guide_player_body,
            targetAlignment = Alignment.Center,
            cardAlignment = Alignment.BottomCenter,
            targetWidth = 320.dp,
            targetHeight = 500.dp,
        ),
        VideoPositionGuideStep(
            title = R.string.video_guide_gesture_title,
            body = R.string.video_guide_gesture_body,
            targetAlignment = Alignment.Center,
            cardAlignment = Alignment.TopCenter,
            targetWidth = 320.dp,
            targetHeight = 500.dp,
        ),
        VideoPositionGuideStep(
            title = R.string.video_guide_actions_title,
            body = R.string.video_guide_actions_body,
            targetAlignment = Alignment.BottomEnd,
            cardAlignment = Alignment.TopCenter,
            targetWidth = ReelRailWidth,
            targetHeight = 210.dp,
            targetPadding = androidx.compose.foundation.layout.PaddingValues(
                end = ReelRailEndPadding,
                bottom = bottomContentPadding + ReelRailProgressClearance,
            ),
        ),
    )
    val step = steps[stepIndex.coerceIn(0, steps.lastIndex)]
    val guideAccent = Color(0xFF7CC6F2)
    val guideCardColor = Color(0xFF090A0C).copy(alpha = 0.92f)
    val guidePrimaryColors = ButtonDefaults.buttonColors(
        containerColor = Color.White.copy(alpha = 0.92f),
        contentColor = Color(0xFF08111C),
    )
    val guideQuietColors = ButtonDefaults.buttonColors(
        containerColor = Color.White.copy(alpha = 0.10f),
        contentColor = Color.White,
    )
    val guideQuietBorder = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
    var guideOrigin by remember { mutableStateOf(Offset.Zero) }
    Box(Modifier.fillMaxSize().onGloballyPositioned { guideOrigin = it.boundsInRoot().topLeft }) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.66f)))
        val railBounds = actionRailBounds?.takeIf { stepIndex == steps.lastIndex && !it.isEmpty }
        if (railBounds != null) {
            Canvas(Modifier.fillMaxSize()) {
                val corner = CornerRadius(18.dp.toPx())
                val bounds = railBounds.translate(-guideOrigin).inflate(3.dp.toPx())
                drawRoundRect(guideAccent.copy(alpha = 0.10f), bounds.topLeft, bounds.size, corner)
                drawRoundRect(
                    guideAccent.copy(alpha = 0.90f), bounds.topLeft, bounds.size, corner,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()),
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .align(step.targetAlignment)
                    .padding(step.targetPadding)
                    .size(width = step.targetWidth, height = step.targetHeight)
                    .border(2.dp, guideAccent.copy(alpha = 0.90f), RoundedCornerShape(28.dp))
                    .background(guideAccent.copy(alpha = 0.10f), RoundedCornerShape(28.dp)),
            )
        }
        Surface(
            modifier = Modifier.align(step.cardAlignment)
                .padding(
                    start = 22.dp,
                    end = 22.dp,
                    top = 42.dp,
                    bottom = if (step.cardAlignment == Alignment.BottomCenter) maxOf(bottomContentPadding, 42.dp) else 42.dp,
                )
                .widthIn(max = 560.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = guideCardColor,
            contentColor = Color.White,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
        ) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.photo_guide_step, stepIndex + 1, steps.size), style = MaterialTheme.typography.labelLarge, color = guideAccent)
                Text(stringResource(step.title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color.White)
                Text(stringResource(step.body), style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.72f))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    if (stepIndex > 0) {
                        Button(
                            onClick = { stepIndex -= 1 },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(999.dp),
                            colors = guideQuietColors,
                            border = guideQuietBorder,
                        ) { Text(stringResource(R.string.onboarding_previous)) }
                    }
                    Button(
                        onClick = { if (stepIndex < steps.lastIndex) stepIndex += 1 else onDismiss() },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(999.dp),
                        colors = guidePrimaryColors,
                    ) { Text(stringResource(if (stepIndex < steps.lastIndex) R.string.onboarding_next else R.string.photo_guide_done)) }
                }
            }
        }
    }
}

@Composable
internal fun BoxScope.VideoReelHeader(
    settings: AppSettings,
    chromeVisible: Boolean,
    dateMode: String,
    progressPercent: Int,
    remainingCount: Int,
    deletedSizeBytes: Long,
    onToggleDisplayMode: () -> Unit,
    onDateClick: () -> Unit,
    onFolderClick: () -> Unit,
    modifier: Modifier = Modifier,
    includeStatusBarsPadding: Boolean = true,
    onProgressClick: (() -> Unit)? = null,
) {
    val showFolderChips = settings.videoShowFolderChips && settings.autoMoveOnKeepFavorite
    androidx.compose.animation.AnimatedVisibility(
        visible = chromeVisible && (settings.videoShowTopBar || showFolderChips),
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.align(Alignment.TopCenter).then(modifier),
    ) {
        VideoOrganizerTopRow(
            progressPercent = progressPercent,
            remainingCount = remainingCount,
            deletedSizeBytes = deletedSizeBytes,
            displayMode = settings.videoDisplayMode,
            dateMode = dateMode,
            showProgress = settings.videoShowTopBar,
            showFolderChips = showFolderChips,
            showDisplayMode = !settings.videoShowActionRail,
            onToggleDisplayMode = onToggleDisplayMode,
            onDateClick = onDateClick,
            onFolderClick = onFolderClick,
            includeStatusBarsPadding = includeStatusBarsPadding,
            onProgressClick = onProgressClick,
        )
    }
}

@Composable
private fun VideoOrganizerTopRow(
    progressPercent: Int,
    remainingCount: Int,
    deletedSizeBytes: Long,
    displayMode: VideoDisplayMode,
    dateMode: String,
    showProgress: Boolean,
    showFolderChips: Boolean,
    showDisplayMode: Boolean,
    onToggleDisplayMode: () -> Unit,
    onDateClick: () -> Unit,
    onFolderClick: () -> Unit,
    modifier: Modifier = Modifier,
    includeStatusBarsPadding: Boolean,
    onProgressClick: (() -> Unit)?,
) {
    Row(
        modifier = modifier
            .then(if (includeStatusBarsPadding) Modifier.statusBarsPadding() else Modifier)
            .padding(vertical = 12.dp)
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
    ) {
        if (showDisplayMode) {
            VideoTopPill(
                label = stringResource(displayMode.labelRes),
                onClick = onToggleDisplayMode,
            )
        }
        VideoTopPill(
            label = organizerDateModeLabel(dateMode),
            icon = Icons.Rounded.CalendarToday,
            emphasized = dateMode != "all",
            onClick = onDateClick,
        )
        if (showFolderChips) {
            VideoTopPill(
                label = stringResource(R.string.video_archive_label),
                icon = Icons.Rounded.Folder,
                onClick = onFolderClick,
            )
        }
        if (showProgress) {
            OrganizerProgressPill(
                progressPercent = progressPercent,
                remainingCount = remainingCount,
                remainingLabel = stringResource(R.string.video_count_unit),
                releasableBytes = deletedSizeBytes,
                modifier = Modifier.width(94.dp)
                    .then(if (onProgressClick != null) Modifier.clickable(onClick = onProgressClick) else Modifier),
                compact = true,
                progressLabel = stringResource(R.string.video_progress_target),
            )
        }
    }
}

@Composable
private fun VideoTopPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    emphasized: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    Surface(
        modifier = Modifier
            .height(44.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(999.dp),
        color = Color.White.copy(alpha = if (emphasized) 0.20f else 0.14f),
        contentColor = Color.White,
        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (icon != null) Icon(icon, contentDescription = null, modifier = Modifier.size(17.dp))
            Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun VideoReelPage(
    video: VideoEntity,
    settings: AppSettings,
    haptics: HapticKit,
    shouldPrepare: Boolean,
    isCurrent: Boolean,
    screenActive: Boolean,
    pageIndex: Int,
    total: Int,
    sessionActionCount: Int,
    chromeVisible: Boolean,
    muted: Boolean,
    bottomContentPadding: Dp,
    onToggleDisplayMode: () -> Unit,
    onFavorite: () -> Unit,
    onDelete: () -> Unit,
    onChromeVisibilityChange: (Boolean) -> Unit,
    onRestoreActionRail: () -> Unit,
    onActionRailPositioned: ((Rect) -> Unit)?,
    onMuteChange: (Boolean) -> Unit,
    onUndo: () -> Unit,
) {
    val context = LocalContext.current
    val playbackUris = remember(video.uri, video.mediaStoreId) {
        listOfNotNull(
            video.uri.takeIf { it.isNotBlank() }?.let { Uri.parse(it) },
            video.mediaStoreId.takeIf { it > 0L }?.let { ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, it) },
        ).distinctBy { it.toString() }
    }
    var playbackUriIndex by remember(video.id, playbackUris) { mutableIntStateOf(0) }
    val playbackUri = playbackUris.getOrNull(playbackUriIndex.coerceIn(0, playbackUris.lastIndex.coerceAtLeast(0))) ?: Uri.EMPTY
    val player = remember(playbackUris, shouldPrepare) {
        if (!shouldPrepare || playbackUris.isEmpty()) {
            null
        } else {
            runCatching {
                val renderersFactory = DefaultRenderersFactory(context).setEnableDecoderFallback(true)
                ExoPlayer.Builder(context, renderersFactory).build().apply {
                    repeatMode = Player.REPEAT_MODE_ONE
                    setHandleAudioBecomingNoisy(true)
                }
            }.getOrNull()
        }
    }
    val playbackSession = remember(video.id, player) {
        player?.let { VideoPlaybackMetrics.startSession() }
    }
    var shouldPlay by remember(video.id) { mutableStateOf(true) }
    var playbackFailed by remember(video.id) { mutableStateOf(false) }
    var firstFrameRendered by remember(player) { mutableStateOf(false) }
    var boosted by remember(player) { mutableStateOf(false) }
    var speedBeforeHold by remember(player) { mutableStateOf(1f) }
    val seekFeedback = rememberVideoSeekFeedback(video.id)
    val currentPlaybackUris by rememberUpdatedState(playbackUris)
    val currentPlaybackUriIndex by rememberUpdatedState(playbackUriIndex)

    fun stopBoost() {
        if (boosted) {
            boosted = false
            player?.setPlaybackSpeed(speedBeforeHold)
        }
    }

    fun togglePlayback() {
        if (playbackFailed) {
            playbackFailed = false
            playbackUriIndex = 0
            shouldPlay = true
            player?.prepare()
        } else {
            shouldPlay = !shouldPlay
        }
        haptics.tick()
    }

    fun seekBy(delta: Long): Boolean {
        val actual = player?.seekVideoBy(delta) ?: return false
        seekFeedback.show(actual)
        return actual != 0L
    }

    val onSingleTap by rememberUpdatedState { togglePlayback() }
    val onDoubleTap by rememberUpdatedState<(Long) -> Unit> { delta ->
        if (delta == 0L) {
            onChromeVisibilityChange(!chromeVisible)
            haptics.tick()
        } else if (seekBy(delta)) {
            haptics.tick()
        }
    }

    LaunchedEffect(player, playbackUri) {
        if (player != null && playbackUri != Uri.EMPTY) {
            firstFrameRendered = false
            playbackFailed = false
            player.setMediaItem(MediaItem.fromUri(playbackUri))
            player.prepare()
        }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val lifecycleState by lifecycle.currentStateAsState()
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        stopBoost()
        seekFeedback.clear()
        player?.pause()
    }
    val playbackActive = screenActive && isCurrent
    LaunchedEffect(player, muted, playbackActive, shouldPlay, lifecycleState, playbackFailed) {
        player?.apply {
            volume = if (muted) 0f else 1f
            setAudioAttributes(AudioAttributes.DEFAULT, !muted)
            playWhenReady = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) &&
                playbackActive && shouldPlay && !playbackFailed
        }
    }
    DisposableEffect(player, playbackSession) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                firstFrameRendered = true
            }

            override fun onPlayerError(error: PlaybackException) {
                if (currentPlaybackUriIndex < currentPlaybackUris.lastIndex) {
                    playbackUriIndex = currentPlaybackUriIndex + 1
                } else {
                    playbackFailed = true
                    player?.playWhenReady = false
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) playbackFailed = false
            }
        }
        playbackSession?.let { player?.addListener(it) }
        player?.addListener(listener)
        onDispose {
            playbackSession?.let { player?.removeListener(it); it.release() }
            player?.removeListener(listener)
            player?.playWhenReady = false
            player?.clearMediaItems()
            player?.release()
        }
    }

    val position by produceState(initialValue = 0L, key1 = player, key2 = playbackActive) {
        while (player != null && playbackActive) {
            value = player.currentPosition.coerceAtLeast(0L)
            delay(260)
        }
    }
    val playerDuration = player?.duration?.takeIf { it > 0 }
    val duration = video.duration.takeIf { it > 0 } ?: playerDuration ?: 1L
    val progress = (position.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    var draggingProgress by remember(video.id) { mutableStateOf<Float?>(null) }
    val shownProgress = draggingProgress ?: progress
    val videoSurfaceDescription = stringResource(R.string.a11y_video_surface, video.displayName)
    val videoPlaybackStateDescription = stringResource(
        if (shouldPlay) R.string.a11y_video_playing else R.string.a11y_video_paused,
    )
    val videoPlaybackActionLabel = stringResource(
        if (shouldPlay) R.string.a11y_video_pause else R.string.a11y_video_play,
    )
    val videoControlsActionLabel = stringResource(R.string.a11y_video_toggle_controls)
    val videoSeekBackActionLabel = stringResource(R.string.a11y_video_seek_back)
    val videoSeekForwardActionLabel = stringResource(R.string.a11y_video_seek_forward)
    val animatePage = LocalMorphAnimationsEnabled.current

    Box(Modifier.fillMaxSize()) {
        if (player != null && !playbackFailed) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { viewContext ->
                    // The texture participates in the same navigation transform as the Compose chrome.
                    val view = if (animatePage) {
                        LayoutInflater.from(viewContext).inflate(R.layout.video_reel_player, null) as PlayerView
                    } else {
                        PlayerView(viewContext)
                    }
                    view.apply {
                        useController = false
                        setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                        setKeepContentOnPlayerReset(true)
                        resizeMode = when (settings.videoDisplayMode) {
                            VideoDisplayMode.IMMERSIVE_CROP -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                            VideoDisplayMode.FIT_SCREEN -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                            VideoDisplayMode.FILL_WIDTH -> AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH
                        }
                        isClickable = false
                        isFocusable = false
                        this.player = player
                    }
                },
                update = { view ->
                    view.player = player
                    view.setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                    view.setKeepContentOnPlayerReset(true)
                    view.resizeMode = when (settings.videoDisplayMode) {
                        VideoDisplayMode.IMMERSIVE_CROP -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        VideoDisplayMode.FIT_SCREEN -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                        VideoDisplayMode.FILL_WIDTH -> AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH
                    }
                },
            )
        }
        if ((player == null || playbackFailed || !firstFrameRendered) && playbackUri != Uri.EMPTY) {
            val poster = remember(video, playbackUri) {
                LocalMediaThumbnail(
                    uri = playbackUri,
                    versionKey = "video-reel:" + playbackUri + ":" + video.id + ":" + video.identityEpoch +
                        ":" + video.generationAdded + ":" + video.dateModified + ":" + video.size,
                )
            }
            // The thumbnail covers the unrendered player surface while the first frame arrives.
            AsyncImage(
                model = poster,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = settings.videoDisplayMode.reelContentScale(),
            )
        }

        Box(
            Modifier
                .fillMaxSize()
                .padding(bottom = bottomContentPadding)
                .semantics(mergeDescendants = true) {
                    contentDescription = videoSurfaceDescription
                    stateDescription = videoPlaybackStateDescription
                    role = Role.Button
                    customActions = listOf(
                        CustomAccessibilityAction(
                            label = videoPlaybackActionLabel,
                            action = {
                                togglePlayback()
                                true
                            },
                        ),
                        CustomAccessibilityAction(
                            label = videoControlsActionLabel,
                            action = {
                                onChromeVisibilityChange(!chromeVisible)
                                haptics.tick()
                                true
                            },
                        ),
                        CustomAccessibilityAction(
                            label = videoSeekBackActionLabel,
                            action = {
                                seekBy(-VIDEO_SEEK_STEP_MS).also { if (it) haptics.tick() }
                            },
                        ),
                        CustomAccessibilityAction(
                            label = videoSeekForwardActionLabel,
                            action = {
                                seekBy(VIDEO_SEEK_STEP_MS).also { if (it) haptics.tick() }
                            },
                        ),
                    )
                }
                .pointerInput(video.id, settings.videoSeekThresholdPx, player, playbackActive, playbackUri) {
                    if (!playbackActive) return@pointerInput
                    detectReelSurfaceGestures(
                        haptics = haptics,
                        seekThreshold = settings.videoSeekThresholdPx,
                        onTap = { onSingleTap() },
                        onDoubleTap = { onDoubleTap(it) },
                        onSeekBy = { seekBy(it) },
                        onSpeedStart = {
                            if (player?.canBoostPlayback() == true) {
                                speedBeforeHold = player.playbackParameters.speed
                                player.setPlaybackSpeed(VIDEO_HOLD_SPEED)
                                boosted = true
                                seekFeedback.clear()
                                haptics.threshold()
                            }
                            boosted
                        },
                        onSpeedEnd = ::stopBoost,
                    )
                }
        )

        androidx.compose.animation.AnimatedVisibility(
            visible = playbackFailed && isCurrent,
            enter = fadeIn(tween(180, easing = LinearOutSlowInEasing)),
            exit = fadeOut(tween(140, easing = FastOutSlowInEasing)),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color.Black.copy(alpha = 0.46f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.20f)),
            ) {
                Text(
                    stringResource(R.string.video_playback_error),
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        androidx.compose.animation.AnimatedVisibility(
            visible = !shouldPlay && isCurrent,
            enter = fadeIn(tween(220, easing = LinearOutSlowInEasing)) + scaleIn(tween(260, easing = FastOutSlowInEasing), initialScale = 0.86f),
            exit = fadeOut(tween(180, easing = FastOutSlowInEasing)) + scaleOut(tween(180, easing = FastOutSlowInEasing), targetScale = 0.92f),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Surface(
                modifier = Modifier.size(78.dp),
                shape = RoundedCornerShape(999.dp),
                color = Color.Black.copy(alpha = 0.24f),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(43.dp), tint = Color.White.copy(alpha = 0.92f))
                }
            }
        }
        VideoReelOverlays(
            video = video,
            settings = settings,
            chromeVisible = chromeVisible,
            bottomContentPadding = bottomContentPadding,
            progress = { shownProgress },
            onProgressChange = { value ->
                draggingProgress = value
                player?.seekTo((duration.toFloat() * value).toLong().coerceIn(0L, duration))
            },
            onProgressChangeFinished = {
                haptics.tick()
                draggingProgress = null
            },
            onRestoreActionRail = onRestoreActionRail,
            onActionRailPositioned = onActionRailPositioned,
        ) { horizontal ->
            ReelActionRail(
                muted = muted,
                displayMode = settings.videoDisplayMode,
                chromeVisible = chromeVisible,
                sessionActionCount = sessionActionCount,
                onToggleChrome = {
                    haptics.tick()
                    onChromeVisibilityChange(!chromeVisible)
                },
                onMute = {
                    haptics.tick()
                    onMuteChange(!muted)
                },
                onToggleDisplayMode = onToggleDisplayMode,
                onFavorite = onFavorite,
                onDelete = onDelete,
                onUndo = onUndo,
                onShare = { haptics.tick(); shareVideo(context, video) },
                horizontal = horizontal,
            )
        }
        if (isCurrent) {
            VideoGestureFeedback(boosted, seekFeedback.delta, Modifier
                .statusBarsPadding()
                .padding(top = if (boosted && chromeVisible && settings.videoShowTopBar) 56.dp else 0.dp,
                    end = if (!boosted && seekFeedback.delta > 0 && settings.videoShowActionRail) {
                        ReelRailWidth + ReelRailEndPadding
                    } else 0.dp))
        }
    }
}

internal fun videoReelViewport(
    displayMode: VideoDisplayMode,
    isMediumOrExpanded: Boolean,
    isExpanded: Boolean,
): Modifier = when {
    displayMode != VideoDisplayMode.IMMERSIVE_CROP -> Modifier.fillMaxSize()
    isExpanded -> Modifier.widthIn(max = 860.dp).fillMaxSize()
    isMediumOrExpanded -> Modifier.widthIn(max = 680.dp).fillMaxSize()
    else -> Modifier.fillMaxSize()
}

internal val VideoReelDockContentPadding = 112.dp

internal fun VideoDisplayMode.reelContentScale(): ContentScale = when (this) {
    VideoDisplayMode.IMMERSIVE_CROP -> ContentScale.Crop
    VideoDisplayMode.FIT_SCREEN -> ContentScale.Fit
    VideoDisplayMode.FILL_WIDTH -> ContentScale.FillWidth
}

@Composable
internal fun BoxScope.VideoReelOverlays(
    video: VideoEntity,
    settings: AppSettings,
    chromeVisible: Boolean,
    bottomContentPadding: Dp,
    progress: () -> Float,
    onProgressChange: (Float) -> Unit,
    onProgressChangeFinished: () -> Unit,
    onRestoreActionRail: () -> Unit,
    enableRailDragging: Boolean = true,
    onActionRailPositioned: ((Rect) -> Unit)? = null,
    onInfoClick: (() -> Unit)? = null,
    actionRail: @Composable (Boolean) -> Unit,
) {
    val localAlbumLabel = stringResource(R.string.video_local_album)
    val videoInfo = remember(video.id, video.dateTaken, video.duration, video.size, video.folderName, localAlbumLabel) {
        videoInfoLine(video, localAlbumLabel)
    }

    if (chromeVisible) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(176.dp)
                .align(Alignment.TopCenter)
                .background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        listOf(
                            Color.Black.copy(alpha = 0.18f),
                            Color.Transparent,
                        )
                    )
                )
        )
        Box(
            Modifier
                .fillMaxWidth()
                .height(236.dp)
                .align(Alignment.BottomCenter)
                .background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.48f),
                        )
                    )
                )
        )
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val labelHeight = with(LocalDensity.current) { MaterialTheme.typography.labelSmall.lineHeight.toDp() }
        val actionHeight = maxOf(ReelRailTouchSize, ReelRailIconSize + labelHeight + ReelRailItemPadding * 3)
        val railBottomPadding = bottomContentPadding + ReelRailProgressClearance
        val horizontalRail = maxHeight < railBottomPadding + ReelRailHeaderClearance + actionHeight * ReelRailActionCount
        val rail: @Composable (Modifier) -> Unit = { railModifier ->
            androidx.compose.animation.AnimatedContent(
                targetState = settings.videoShowActionRail,
                transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(130)) },
                contentAlignment = Alignment.CenterEnd,
                modifier = railModifier.then(
                    if (onActionRailPositioned != null) {
                        Modifier.onGloballyPositioned { onActionRailPositioned(it.boundsInRoot()) }
                    } else Modifier,
                ),
                label = "video_action_rail",
            ) { showRail ->
                if (showRail) {
                    actionRail(horizontalRail)
                } else {
                    KeepixRoundButton(
                        icon = Icons.Rounded.Visibility,
                        contentDescription = stringResource(R.string.video_restore_action_rail),
                        buttonSize = ReelRailTouchSize,
                        onClick = onRestoreActionRail,
                    )
                }
            }
        }

        Column(
            Modifier.align(Alignment.BottomStart).fillMaxWidth()
                .padding(start = 18.dp, end = 18.dp, bottom = bottomContentPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (horizontalRail) rail(Modifier.align(Alignment.End))
            androidx.compose.animation.AnimatedVisibility(
                visible = settings.videoShowInfoPanel,
                enter = fadeIn() + expandVertically(expandFrom = Alignment.Bottom),
                exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Bottom),
            ) {
                Column(
                    Modifier.fillMaxWidth()
                        .padding(end = if (horizontalRail) 0.dp else ReelRailWidth + 4.dp)
                        .then(if (onInfoClick != null) Modifier.clickable(onClick = onInfoClick) else Modifier),
                ) {
                    Text(
                        if (chromeVisible) video.folderName.ifBlank { localAlbumLabel } else simpleAgeLabel(video.dateTaken),
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    androidx.compose.animation.AnimatedVisibility(visible = chromeVisible) {
                        Text(
                            videoInfo,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            androidx.compose.animation.AnimatedVisibility(
                visible = settings.videoShowProgressBar && chromeVisible,
                enter = fadeIn(tween(160)) + expandVertically(tween(200)),
                exit = fadeOut(tween(140)) + shrinkVertically(tween(200)),
            ) {
                ThinVideoScrubber(
                    progress = progress(),
                    onValueChange = onProgressChange,
                    onValueChangeFinished = onProgressChangeFinished,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        if (!horizontalRail) {
            val railDragRoom = with(LocalDensity.current) {
                (maxHeight - railBottomPadding - ReelRailHeaderClearance).coerceAtLeast(0.dp).toPx()
            }
            val railHeight = remember { mutableIntStateOf(0) }
            val railOffset = remember(video.id) { mutableFloatStateOf(0f) }
            fun minOffset() = (railHeight.intValue - railDragRoom).coerceAtMost(0f)
            val dragModifier = if (enableRailDragging && settings.videoShowActionRail) {
                Modifier.offset { IntOffset(0, railOffset.floatValue.coerceIn(minOffset(), 0f).roundToInt()) }
                    .onSizeChanged { railHeight.intValue = it.height }
                    .pointerInput(video.id, railDragRoom) {
                        detectVerticalDragGestures { _, delta ->
                            railOffset.floatValue = (railOffset.floatValue.coerceIn(minOffset(), 0f) + delta)
                                .coerceIn(minOffset(), 0f)
                        }
                    }
            } else Modifier
            rail(
                Modifier.align(Alignment.BottomEnd)
                    .padding(end = ReelRailEndPadding, bottom = railBottomPadding)
                    .then(dragModifier),
            )
        }
    }
}

@Composable
private fun ThinVideoScrubber(
    progress: Float,
    modifier: Modifier = Modifier,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
) {
    var dragging by remember { mutableStateOf(false) }
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        label = "thin_video_scrubber",
    )
    val progressDescription = stringResource(R.string.a11y_video_progress)
    val progressStateDescription = stringResource(
        R.string.a11y_video_progress_percent,
        (animatedProgress * 100f).roundToInt(),
    )
    val seekBackActionLabel = stringResource(R.string.a11y_video_seek_back)
    val seekForwardActionLabel = stringResource(R.string.a11y_video_seek_forward)
    fun adjustProgress(delta: Float) {
        onValueChange((animatedProgress + delta).coerceIn(0f, 1f))
        onValueChangeFinished()
    }
    Canvas(
        modifier = modifier
            .height(22.dp)
            .semantics {
                contentDescription = progressDescription
                stateDescription = progressStateDescription
                progressBarRangeInfo = ProgressBarRangeInfo(animatedProgress, 0f..1f)
                customActions = listOf(
                    CustomAccessibilityAction(seekBackActionLabel) {
                        adjustProgress(-0.1f)
                        true
                    },
                    CustomAccessibilityAction(seekForwardActionLabel) {
                        adjustProgress(0.1f)
                        true
                    },
                )
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    dragging = true
                    fun updateFromX(x: Float) {
                        val width = size.width.toFloat().coerceAtLeast(1f)
                        onValueChange((x / width).coerceIn(0f, 1f))
                    }
                    updateFromX(down.position.x)
                    down.consume()
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (change.changedToUpIgnoreConsumed()) {
                            change.consume()
                            break
                        }
                        val delta = change.positionChange()
                        if (delta.x != 0f || delta.y != 0f) {
                            updateFromX(change.position.x)
                            change.consume()
                        }
                    }
                    dragging = false
                    onValueChangeFinished()
                }
            },
    ) {
        val trackHeight = 2.2.dp.toPx()
        val activeHeight = if (dragging) 3.dp.toPx() else trackHeight
        val glowHeight = if (dragging) 8.dp.toPx() else 6.dp.toPx()
        val centerY = size.height / 2f
        val radius = trackHeight / 2f
        val activeWidth = size.width * animatedProgress.coerceIn(0f, 1f)
        drawRoundRect(
            color = Color.White.copy(alpha = 0.18f),
            topLeft = Offset(0f, centerY - trackHeight / 2f),
            size = Size(size.width, trackHeight),
            cornerRadius = CornerRadius(radius, radius),
        )
        drawRoundRect(
            color = Color(0xFF86A6FF).copy(alpha = 0.30f),
            topLeft = Offset(0f, centerY - glowHeight / 2f),
            size = Size(activeWidth, glowHeight),
            cornerRadius = CornerRadius(glowHeight / 2f, glowHeight / 2f),
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.88f),
            topLeft = Offset(0f, centerY - activeHeight / 2f),
            size = Size(activeWidth, activeHeight),
            cornerRadius = CornerRadius(activeHeight / 2f, activeHeight / 2f),
        )
    }
}

@Composable
private fun simpleAgeLabel(timeMillis: Long): String {
    val normalized = if (timeMillis in 1L..10_000_000_000L) timeMillis * 1000L else timeMillis
    if (normalized <= 0L) return stringResource(R.string.video_local_label)
    val days = ((System.currentTimeMillis() - normalized).coerceAtLeast(0L) / (24L * 60L * 60L * 1000L)).toInt()
    return when {
        days <= 0 -> stringResource(R.string.video_age_today)
        days < 30 -> stringResource(R.string.video_age_days_ago, days)
        days < 365 -> stringResource(R.string.video_age_months_ago, (days / 30).coerceAtLeast(1))
        else -> stringResource(R.string.video_age_years_ago, (days / 365).coerceAtLeast(1))
    }
}

private fun videoInfoLine(video: VideoEntity, localAlbumLabel: String): String {
    return listOf(
        detailedVideoDate(video.dateTaken),
        formatDuration(video.duration).takeIf { video.duration > 0L },
        formatSize(video.size).takeIf { video.size > 0L },
        video.folderName.ifBlank { localAlbumLabel },
    ).filterNotNull().joinToString(" · ")
}

private fun detailedVideoDate(timeMillis: Long): String? {
    val normalized = if (timeMillis in 1L..10_000_000_000L) timeMillis * 1000L else timeMillis
    if (normalized <= 0L) return null
    return SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(normalized))
}

@Composable
internal fun ReelActionRail(
    muted: Boolean,
    displayMode: VideoDisplayMode,
    chromeVisible: Boolean,
    sessionActionCount: Int,
    onToggleChrome: () -> Unit,
    onMute: () -> Unit,
    onToggleDisplayMode: () -> Unit,
    onFavorite: () -> Unit,
    onDelete: () -> Unit,
    onUndo: () -> Unit,
    onShare: () -> Unit,
    horizontal: Boolean = false,
    modifier: Modifier = Modifier,
) {
    var menuOpen by remember { mutableStateOf(false) }
    fun selectAction(action: () -> Unit) {
        menuOpen = false
        action()
    }

    val actions: @Composable () -> Unit = {
        ReelRailButton(
            Icons.Rounded.FavoriteBorder,
            stringResource(R.string.swipe_action_favorite),
            onClick = onFavorite,
        )
        ReelRailButton(Icons.Rounded.Delete, stringResource(R.string.swipe_action_delete), onClick = onDelete)
        ReelRailButton(Icons.Rounded.Share, stringResource(R.string.a11y_share), onClick = onShare)
        Box {
            ReelRailButton(
                Icons.Rounded.MoreHoriz,
                stringResource(R.string.video_action_more),
                description = stringResource(R.string.a11y_more_actions),
                onClick = { menuOpen = true },
            )
            KanlemeTheme(themeMode = ThemeMode.DARK) {
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.a11y_back_to_previous_video)) },
                        leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Undo, null) },
                        trailingIcon = { Text(sessionActionCount.toString()) },
                        onClick = { selectAction(onUndo) },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(if (muted) R.string.video_action_sound else R.string.video_action_mute)) },
                        leadingIcon = {
                            Icon(
                                if (muted) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                                null,
                            )
                        },
                        onClick = { selectAction(onMute) },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.settings_video_display_ratio)) },
                        leadingIcon = { Icon(Icons.Rounded.AspectRatio, null) },
                        trailingIcon = { Text(stringResource(displayMode.compactLabelRes)) },
                        onClick = { selectAction(onToggleDisplayMode) },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(if (chromeVisible) R.string.video_action_hide else R.string.video_action_show)) },
                        leadingIcon = { Icon(if (chromeVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, null) },
                        onClick = { selectAction(onToggleChrome) },
                    )
                }
            }
        }
    }
    if (horizontal) {
        Row(modifier, verticalAlignment = Alignment.CenterVertically) { actions() }
    } else {
        Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) { actions() }
    }
}

@Composable
private fun ReelRailButton(
    icon: ImageVector,
    label: String,
    description: String = label,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier.width(ReelRailWidth).heightIn(min = ReelRailTouchSize)
            .clip(RoundedCornerShape(14.dp))
            .semantics { contentDescription = description }
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = ReelRailItemPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ReelRailItemPadding, Alignment.CenterVertically),
    ) {
        Surface(
            modifier = Modifier.size(ReelRailIconSize),
            shape = CircleShape,
            color = Color.Black.copy(alpha = 0.42f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
            contentColor = Color.White,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(19.dp))
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(shadow = Shadow(Color.Black, Offset(0f, 2f), 4f)),
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
}

private enum class ReelGesture { Tap, Horizontal, Cancelled }

private suspend fun PointerInputScope.detectReelSurfaceGestures(
    haptics: HapticKit,
    seekThreshold: Float,
    onTap: () -> Unit,
    onDoubleTap: (Long) -> Unit,
    onSeekBy: (Long) -> Boolean,
    onSpeedStart: () -> Boolean,
    onSpeedEnd: () -> Unit,
) = coroutineScope {
    var pendingTap: Job? = null
    var previousTapTime = 0L
    var previousTapX = 0f

    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val slop = viewConfiguration.touchSlop
        var change = down
        var recognized: ReelGesture? = null
        val gesture = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
            while (recognized == null) {
                val event = awaitPointerEvent()
                change = event.changes.firstOrNull { it.id == down.id } ?: break
                val delta = change.position - down.position
                recognized = when {
                    change.isConsumed || event.changes.count { it.pressed } > 1 -> ReelGesture.Cancelled
                    change.changedToUpIgnoreConsumed() -> ReelGesture.Tap
                    abs(delta.x) > slop && abs(delta.x) > abs(delta.y) * 1.35f -> ReelGesture.Horizontal
                    abs(delta.y) > slop -> ReelGesture.Cancelled
                    else -> null
                }
                if (recognized == null) {
                    awaitPointerEvent(PointerEventPass.Final)
                    if (change.isConsumed) recognized = ReelGesture.Cancelled
                }
            }
            recognized ?: ReelGesture.Cancelled
        }

        when (gesture) {
            ReelGesture.Tap -> {
                val tapTime = change.uptimeMillis
                val tapX = change.position.x
                if (pendingTap?.isActive == true &&
                    tapTime - previousTapTime <= viewConfiguration.doubleTapTimeoutMillis &&
                    abs(tapX - previousTapX) <= slop * 6f
                ) {
                    pendingTap?.cancel()
                    pendingTap = null
                    onDoubleTap(videoDoubleTapSeek(tapX, size.width.toFloat()))
                } else {
                    if (pendingTap?.isActive == true) {
                        pendingTap?.cancel()
                        onTap()
                    }
                    previousTapTime = tapTime
                    previousTapX = tapX
                    pendingTap = launch {
                        delay(viewConfiguration.doubleTapTimeoutMillis)
                        onTap()
                    }
                }
            }
            ReelGesture.Horizontal -> {
                pendingTap?.cancel()
                change.consume()
                haptics.tick()
                var thresholdReached = false
                while (true) {
                    val event = awaitPointerEvent()
                    change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (change.isConsumed || event.changes.count { it.pressed } > 1) break
                    val dx = change.position.x - down.position.x
                    if (!thresholdReached && abs(dx) > seekThreshold) {
                        thresholdReached = true
                        haptics.threshold()
                    }
                    change.consume()
                    if (!change.pressed) {
                        if (abs(dx) > seekThreshold && onSeekBy((dx * 80f).toLong())) haptics.success()
                        break
                    }
                }
            }
            null -> {
                pendingTap?.cancel()
                if (onSpeedStart()) {
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (change.isConsumed || !change.pressed || event.changes.count { it.pressed } > 1 ||
                                abs(change.position.y - down.position.y) > slop
                            ) break
                            change.consume()
                        }
                    } finally {
                        onSpeedEnd()
                    }
                }
            }
            ReelGesture.Cancelled -> pendingTap?.cancel()
        }
    }
}
