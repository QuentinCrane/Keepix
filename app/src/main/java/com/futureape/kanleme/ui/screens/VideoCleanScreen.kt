package com.futureape.kanleme.ui.screens

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.media.AudioManager
import android.os.SystemClock
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Folder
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import com.futureape.kanleme.data.repository.SwipeAction
import com.futureape.kanleme.data.settings.AppSettings
import com.futureape.kanleme.data.settings.VideoDisplayMode
import com.futureape.kanleme.R
import com.futureape.kanleme.ui.components.AdaptiveWidthInfo
import com.futureape.kanleme.ui.components.EmptyState
import com.futureape.kanleme.ui.util.HapticKit
import com.futureape.kanleme.ui.util.formatDuration
import com.futureape.kanleme.ui.util.formatSize
import com.futureape.kanleme.ui.util.rememberHapticKit
import com.futureape.kanleme.ui.util.shareVideo
import com.futureape.kanleme.ui.viewmodel.KanlemeViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private fun AudioManager.isMusicStreamMuted(): Boolean =
    runCatching { isStreamMute(AudioManager.STREAM_MUSIC) }.getOrDefault(false)

private fun AudioManager.setMusicStreamMuted(muted: Boolean) {
    val alreadyMuted = isMusicStreamMuted()
    if (alreadyMuted == muted) return
    runCatching {
        adjustStreamVolume(
            AudioManager.STREAM_MUSIC,
            if (muted) AudioManager.ADJUST_MUTE else AudioManager.ADJUST_UNMUTE,
            0,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VideoCleanScreen(
    viewModel: KanlemeViewModel,
    bottomContentPadding: Dp = 28.dp,
    onBack: () -> Unit,
) {
    val rawVideos by viewModel.videoDeck.collectAsStateWithLifecycle()
    val deckPreparing by viewModel.videoDeckPreparing.collectAsStateWithLifecycle()
    val videos = remember(rawVideos) { rawVideos.distinctBy { it.mediaStoreId } }
    val dashboard by viewModel.dashboard.collectAsStateWithLifecycle()
    val scope by viewModel.videoScope.collectAsStateWithLifecycle()
    val folders by viewModel.videoFolders.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val settingsLoaded by viewModel.settingsLoaded.collectAsStateWithLifecycle()
    val videoSessionActionCount by viewModel.videoSessionActionCount.collectAsStateWithLifecycle()
    val lastVideoAction by viewModel.lastVideoAction.collectAsStateWithLifecycle()
    val pendingVideoKeeps by viewModel.pendingVideoKeeps.collectAsStateWithLifecycle()
    val haptics = rememberHapticKit(settings)
    val uiScope = rememberCoroutineScope()
    var showGuide by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showFolderPicker by remember { mutableStateOf(false) }
    val videoChromeVisible = settingsLoaded && settings.videoChromeVisible
    val context = LocalContext.current
    val audioManager = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val initialSystemMusicMuted = remember(audioManager) { audioManager.isMusicStreamMuted() }
    var sessionMuted by remember { mutableStateOf<Boolean?>(null) }
    val videoMuted = sessionMuted ?: settings.videoDefaultMuted
    val pagerState = rememberPagerState(pageCount = { videos.size.coerceAtLeast(1) })
    var lastAppliedShuffleSeed by remember { mutableStateOf(scope.randomSeed) }
    var lastSettledPage by remember { mutableIntStateOf(0) }

    fun leaveCleaning() {
        viewModel.finishVideoCleaningSession(videos.getOrNull(pagerState.currentPage))
        viewModel.resetVideoSessionDateMode()
        onBack()
    }

    BackHandler(onBack = ::leaveCleaning)

    DisposableEffect(audioManager, initialSystemMusicMuted) {
        onDispose {
            audioManager.setMusicStreamMuted(initialSystemMusicMuted)
        }
    }
    LaunchedEffect(settingsLoaded) {
        if (settingsLoaded && sessionMuted == null) {
            sessionMuted = if (settings.videoDefaultMuted) true else audioManager.isMusicStreamMuted()
        }
    }
    LaunchedEffect(settingsLoaded, sessionMuted) {
        if (!settingsLoaded) return@LaunchedEffect
        audioManager.setMusicStreamMuted(sessionMuted ?: return@LaunchedEffect)
    }
    LaunchedEffect(videos.isEmpty(), deckPreparing, dashboard.videoCount, dashboard.processedVideoCount, scope) {
        if (videos.isEmpty() && !deckPreparing && dashboard.processedVideoCount < dashboard.videoCount) viewModel.loadVideoDeck(scope)
    }
    LaunchedEffect(scope.randomSeed, videos.firstOrNull()?.mediaStoreId) {
        if (scope.sortOrder == "random" && scope.randomSeed != lastAppliedShuffleSeed && videos.isNotEmpty()) {
            pagerState.scrollToPage(0)
            lastAppliedShuffleSeed = scope.randomSeed
        }
        lastSettledPage = pagerState.currentPage
    }
    LaunchedEffect(videos.isNotEmpty(), settings.videoGuideShown) {
        showGuide = videos.isNotEmpty() && !settings.videoGuideShown
    }
    LaunchedEffect(videos.size) {
        if (videos.isNotEmpty() && pagerState.currentPage >= videos.size) {
            pagerState.scrollToPage((videos.size - 1).coerceAtLeast(0))
        }
    }
    LaunchedEffect(pagerState.settledPage, videos) {
        val currentPage = pagerState.settledPage
        if (videos.isNotEmpty() && currentPage > lastSettledPage) {
            (lastSettledPage until currentPage).forEach { index ->
                videos.getOrNull(index)?.let { viewModel.markVideoPendingKeep(it) }
            }
        } else if (videos.isNotEmpty() && currentPage < lastSettledPage) {
            repeat(lastSettledPage - currentPage) {
                viewModel.undoPendingVideoKeep()
            }
        }
        lastSettledPage = currentPage
        haptics.tick()
    }

    fun performVideoAction(video: VideoEntity, action: SwipeAction) {
        if (showGuide) return
        when (action) {
            SwipeAction.Keep -> haptics.keep()
            SwipeAction.Delete -> haptics.delete()
            SwipeAction.Favorite -> haptics.favorite()
        }
        uiScope.launch {
            if (videos.size > 1 && pagerState.currentPage >= videos.lastIndex) {
                pagerState.scrollToPage((videos.lastIndex - 1).coerceAtLeast(0))
            }
            viewModel.onVideoAction(video, action)
        }
    }

    if (videos.isEmpty()) {
        Column(Modifier.fillMaxSize().padding(top = 36.dp)) {
            ScreenHeader(stringResource(R.string.video_clean_title), stringResource(R.string.video_clean_subtitle), ::leaveCleaning)
            Box(Modifier.fillMaxSize().padding(18.dp), contentAlignment = Alignment.Center) {
                if (deckPreparing) {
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
    val activeVideoPage = pagerState.targetPage.coerceIn(0, videos.lastIndex)
    val remainingVideos = (dashboard.videoCount - dashboard.processedVideoCount - pendingVideoKeeps.size)
        .coerceAtLeast(0)
        .coerceAtLeast(videos.size)
    val sessionProgress = cleaningSessionProgress(
        completedActions = videoSessionActionCount,
        requestedTarget = settings.videoBatchSize,
        availableRemaining = remainingVideos,
    )

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AdaptiveWidthInfo { isMediumOrExpanded, isExpanded ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                val pagerModifier = when {
                    isExpanded -> Modifier.widthIn(min = 480.dp, max = if (settings.videoDisplayMode == VideoDisplayMode.FIT_SCREEN) 860.dp else 720.dp).fillMaxHeight()
                    isMediumOrExpanded -> Modifier.widthIn(min = 420.dp, max = 680.dp).fillMaxHeight()
                    else -> Modifier.fillMaxSize()
                }
                VerticalPager(
                    state = pagerState,
                    modifier = pagerModifier,
                    userScrollEnabled = !showGuide,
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
                        pageIndex = (dashboard.processedVideoCount + page + 1).coerceAtLeast(1),
                        total = dashboard.videoCount.coerceAtLeast(videos.size),
                        sessionActionCount = videoSessionActionCount,
                        lastAction = lastVideoAction,
                        chromeVisible = videoChromeVisible,
                        muted = videoMuted,
                        bottomContentPadding = bottomContentPadding,
                        onToggleDisplayMode = { haptics.tick(); viewModel.toggleVideoDisplayModeQuick() },
                        onFavorite = { performVideoAction(video, SwipeAction.Favorite) },
                        onDelete = { performVideoAction(video, SwipeAction.Delete) },
                        onChromeVisibilityChange = { visible -> viewModel.setVideoChromeVisible(visible) },
                        onMuteChange = { muted -> sessionMuted = muted },
                        onUndo = {
                            if (!showGuide) {
                                haptics.undo()
                                val mediaStoreId = viewModel.undoVideoCleaningAction()
                                if (mediaStoreId != null) {
                                    val index = videos.indexOfFirst { it.mediaStoreId == mediaStoreId }
                                    if (index >= 0) uiScope.launch { pagerState.animateScrollToPage(index) }
                                }
                            }
                        },
                    )
                }
            }
        }

        androidx.compose.animation.AnimatedVisibility(
            visible = videoChromeVisible && (settings.videoShowTopBar || settings.videoShowFolderChips),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            VideoOrganizerTopRow(
                    progressPercent = sessionProgress.percent,
                    remainingCount = sessionProgress.remaining,
                    deletedSizeBytes = dashboard.pendingDeleteBytes,
                    displayMode = settings.videoDisplayMode,
                    dateMode = scope.dateMode,
                    showProgress = settings.videoShowTopBar,
                    showFolderChips = settings.videoShowFolderChips,
                    showShuffle = false,
                    onToggleDisplayMode = { haptics.tick(); viewModel.toggleVideoDisplayModeQuick() },
                    onDateClick = { haptics.tick(); showDatePicker = true },
                    onFolderClick = { haptics.tick(); showFolderPicker = true },
                    onShuffle = { haptics.threshold(); viewModel.reshuffleVideoCleaningSession() },
                )
        }

        androidx.compose.animation.AnimatedVisibility(visible = showGuide, modifier = Modifier.fillMaxSize()) {
            VideoPositionGuideOverlay(onDismiss = { haptics.tick(); showGuide = false; viewModel.markVideoGuideShown() })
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
                visible = showFolderPicker,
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
private fun VideoPositionGuideOverlay(onDismiss: () -> Unit) {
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
            targetAlignment = Alignment.CenterEnd,
            cardAlignment = Alignment.CenterStart,
            targetWidth = 92.dp,
            targetHeight = 424.dp,
            targetPadding = androidx.compose.foundation.layout.PaddingValues(end = 12.dp),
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
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.66f)))
        Box(
            modifier = Modifier
                .align(step.targetAlignment)
                .padding(step.targetPadding)
                .size(width = step.targetWidth, height = step.targetHeight)
                .border(2.dp, guideAccent.copy(alpha = 0.90f), RoundedCornerShape(28.dp))
                .background(guideAccent.copy(alpha = 0.10f), RoundedCornerShape(28.dp)),
        )
        Surface(
            modifier = Modifier.align(step.cardAlignment).padding(horizontal = 22.dp, vertical = 42.dp).fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = guideCardColor,
            contentColor = Color.White,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
internal fun VideoOrganizerTopRow(
    progressPercent: Int,
    remainingCount: Int,
    deletedSizeBytes: Long,
    displayMode: VideoDisplayMode,
    dateMode: String,
    showProgress: Boolean,
    showFolderChips: Boolean,
    showShuffle: Boolean,
    onToggleDisplayMode: () -> Unit,
    onDateClick: () -> Unit,
    onFolderClick: () -> Unit,
    onShuffle: () -> Unit,
    modifier: Modifier = Modifier,
    includeStatusBarsPadding: Boolean = true,
) {
    Row(
        modifier = modifier
            .then(if (includeStatusBarsPadding) Modifier.statusBarsPadding() else Modifier)
            .padding(vertical = 12.dp)
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        VideoTopPill(
            label = stringResource(displayMode.labelRes),
            onClick = onToggleDisplayMode,
        )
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
                modifier = Modifier.width(94.dp),
                compact = true,
                progressLabel = stringResource(R.string.video_progress_target),
            )
        }
        if (showShuffle) {
            ShuffleSessionButton(
                label = stringResource(R.string.photo_shuffle_title),
                lightContent = true,
                onClick = onShuffle,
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
    pageIndex: Int,
    total: Int,
    sessionActionCount: Int,
    lastAction: SwipeAction?,
    chromeVisible: Boolean,
    muted: Boolean,
    bottomContentPadding: Dp,
    onToggleDisplayMode: () -> Unit,
    onFavorite: () -> Unit,
    onDelete: () -> Unit,
    onChromeVisibilityChange: (Boolean) -> Unit,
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
                }
            }.getOrNull()
        }
    }
    val playbackSession = remember(video.id, player) {
        player?.let { VideoPlaybackMetrics.startSession() }
    }
    var shouldPlay by remember(video.id) { mutableStateOf(true) }
    var playbackFailed by remember(video.id) { mutableStateOf(false) }
    var lastTapMillis by remember(video.id) { mutableStateOf(0L) }
    var actionOffsetY by remember(video.id) { mutableStateOf(0f) }
    val localAlbumLabel = stringResource(R.string.video_local_album)
    val videoInfo = remember(video.id, video.dateTaken, video.duration, video.size, video.folderName, localAlbumLabel) {
        videoInfoLine(video, localAlbumLabel)
    }
    val currentPlaybackUris by rememberUpdatedState(playbackUris)
    val currentPlaybackUriIndex by rememberUpdatedState(playbackUriIndex)

    LaunchedEffect(player, playbackUri) {
        if (player != null && playbackUri != Uri.EMPTY) {
            playbackFailed = false
            player.setMediaItem(MediaItem.fromUri(playbackUri))
            player.prepare()
        }
    }
    LaunchedEffect(player, muted, isCurrent, shouldPlay) {
        player?.playWhenReady = isCurrent && shouldPlay
        player?.volume = 1f
    }
    DisposableEffect(player, playbackSession) {
        val listener = object : Player.Listener {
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

    val position by produceState(initialValue = 0L, key1 = player, key2 = isCurrent) {
        while (player != null && isCurrent) {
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

    val posterContentScale = when (settings.videoDisplayMode) {
        VideoDisplayMode.IMMERSIVE_CROP -> ContentScale.Crop
        VideoDisplayMode.FIT_SCREEN -> ContentScale.Fit
        VideoDisplayMode.FILL_WIDTH -> ContentScale.FillWidth
    }

    Box(Modifier.fillMaxSize()) {
        AsyncImage(
            model = playbackUri,
            contentDescription = video.displayName,
            modifier = Modifier.fillMaxSize(),
            contentScale = posterContentScale,
        )
        if (player != null && !playbackFailed) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = {
                    PlayerView(it).apply {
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
        } else {
            AsyncImage(
                model = playbackUri,
                contentDescription = video.displayName,
                modifier = Modifier.fillMaxSize(),
                contentScale = posterContentScale,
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
                                if (playbackFailed) {
                                    playbackFailed = false
                                    playbackUriIndex = 0
                                    shouldPlay = true
                                    player?.prepare()
                                } else {
                                    shouldPlay = !shouldPlay
                                }
                                haptics.tick()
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
                                val target = ((player?.currentPosition ?: position) - 10_000L).coerceAtLeast(0L)
                                player?.seekTo(target)
                                haptics.tick()
                                true
                            },
                        ),
                        CustomAccessibilityAction(
                            label = videoSeekForwardActionLabel,
                            action = {
                                val target = ((player?.currentPosition ?: position) + 10_000L).coerceAtMost(duration)
                                player?.seekTo(target)
                                haptics.tick()
                                true
                            },
                        ),
                    )
                }
                .pointerInput(video.id, settings.videoSeekThresholdPx, player, chromeVisible) {
                    detectReelSurfaceGestures(
                        haptics = haptics,
                        seekThreshold = settings.videoSeekThresholdPx,
                        onSurfaceTap = onSurfaceTap@{
                            if (playbackFailed) {
                                playbackFailed = false
                                playbackUriIndex = 0
                                shouldPlay = true
                                player?.prepare()
                                haptics.tick()
                                return@onSurfaceTap
                            }
                            val now = SystemClock.uptimeMillis()
                            if (now - lastTapMillis < 280L) {
                                onChromeVisibilityChange(!chromeVisible)
                                lastTapMillis = 0L
                            } else {
                                lastTapMillis = now
                                shouldPlay = !shouldPlay
                            }
                            haptics.tick()
                        },
                        onSeekBy = { deltaMillis ->
                            val target = ((player?.currentPosition ?: position) + deltaMillis).coerceIn(0L, duration)
                            player?.seekTo(target)
                        },
                        onSpeedStart = { player?.setPlaybackSpeed(2f) },
                        onSpeedEnd = { player?.setPlaybackSpeed(1f) },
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

        androidx.compose.animation.AnimatedVisibility(
            visible = settings.videoShowActionRail,
            enter = fadeIn() + slideInHorizontally { it / 3 },
            exit = fadeOut() + slideOutHorizontally { it / 3 },
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 12.dp)
                .offset { IntOffset(0, actionOffsetY.roundToInt()) }
                .pointerInput(video.id) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        actionOffsetY = (actionOffsetY + dragAmount.y).coerceIn(-230f, 230f)
                    }
                },
        ) {
            ReelActionRail(
                muted = muted,
                displayMode = settings.videoDisplayMode,
                chromeVisible = chromeVisible,
                sessionActionCount = sessionActionCount,
                lastAction = lastAction,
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
                modifier = Modifier.width(58.dp),
            )
        }

        androidx.compose.animation.AnimatedVisibility(
            visible = settings.videoShowInfoPanel || settings.videoShowProgressBar,
            enter = fadeIn() + slideInVertically { it / 5 },
            exit = fadeOut() + slideOutVertically { it / 5 },
            modifier = Modifier.align(Alignment.BottomStart),
        ) {
            Column(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = bottomContentPadding), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (settings.videoShowInfoPanel) {
                    Column {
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
                if (settings.videoShowProgressBar && chromeVisible) {
                    ThinVideoScrubber(
                        progress = shownProgress,
                        onValueChange = { value ->
                            draggingProgress = value
                            player?.seekTo((duration.toFloat() * value).toLong().coerceIn(0L, duration))
                        },
                        onValueChangeFinished = {
                            haptics.tick()
                            draggingProgress = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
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
    val playbackProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        label = "thin_video_scrubber",
    )
    val animatedProgress = if (dragging) progress.coerceIn(0f, 1f) else playbackProgress
    val progressDescription = stringResource(R.string.a11y_video_progress)
    val progressStateDescription = stringResource(
        R.string.a11y_video_progress_percent,
        (animatedProgress * 100f).roundToInt(),
    )
    val seekBackActionLabel = stringResource(R.string.a11y_video_seek_back)
    val seekForwardActionLabel = stringResource(R.string.a11y_video_seek_forward)
    fun adjustProgress(delta: Float) {
        onValueChange((progress + delta).coerceIn(0f, 1f))
        onValueChangeFinished()
    }
    Canvas(
        modifier = modifier
            .height(48.dp)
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
private fun ReelActionRail(
    muted: Boolean,
    displayMode: VideoDisplayMode,
    chromeVisible: Boolean,
    sessionActionCount: Int,
    lastAction: SwipeAction?,
    onToggleChrome: () -> Unit,
    onMute: () -> Unit,
    onToggleDisplayMode: () -> Unit,
    onFavorite: () -> Unit,
    onDelete: () -> Unit,
    onUndo: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = Color(0xC21A1D23),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.20f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ReelUndoButton(
                count = sessionActionCount,
                onClick = onUndo,
            )
            ReelRailButton(if (chromeVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, stringResource(if (chromeVisible) R.string.video_action_hide else R.string.video_action_show), onToggleChrome)
            VideoDisplayModeRailButton(displayMode, onToggleDisplayMode)
            ReelRailButton(if (muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp, stringResource(if (muted) R.string.video_action_mute else R.string.video_action_sound), onMute)
            ReelRailButton(Icons.Rounded.FavoriteBorder, stringResource(R.string.swipe_action_favorite), onFavorite)
            ReelRailButton(Icons.Rounded.Delete, stringResource(R.string.swipe_action_delete), onDelete)
            ReelRailButton(Icons.Rounded.Share, stringResource(R.string.a11y_share), onShare)
        }
    }
}

@Composable
private fun VideoDisplayModeRailButton(displayMode: VideoDisplayMode, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Surface(
            modifier = Modifier.size(48.dp),
            shape = RoundedCornerShape(999.dp),
            color = Color.White.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
            onClick = onClick,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Rounded.AspectRatio,
                    contentDescription = stringResource(R.string.video_display_mode_quick_action, stringResource(displayMode.labelRes)),
                    modifier = Modifier.size(22.dp),
                    tint = Color.White,
                )
            }
        }
        Text(
            stringResource(displayMode.compactLabelRes),
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.90f),
            maxLines = 1,
        )
    }
}

@Composable
private fun ReelUndoButton(
    count: Int,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier.size(48.dp),
        shape = RoundedCornerShape(999.dp),
        color = Color.White.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
        onClick = onClick,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(
                count.toString(),
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                fontWeight = FontWeight.Black,
                maxLines = 1,
            )
            Icon(
                Icons.AutoMirrored.Rounded.Undo,
                contentDescription = stringResource(R.string.a11y_back_to_previous_video),
                modifier = Modifier.size(13.dp),
                tint = Color.White.copy(alpha = 0.90f),
            )
        }
    }
}

@Composable
private fun ReelRailButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    badge: String? = null,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box {
            Surface(
                modifier = Modifier.size(48.dp),
                shape = RoundedCornerShape(999.dp),
                color = Color.White.copy(alpha = 0.12f),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                onClick = onClick,
            ) {
                Box(contentAlignment = Alignment.Center) { Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(22.dp)) }
            }
            if (badge != null) {
                Surface(
                    modifier = Modifier.align(Alignment.TopEnd),
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xFFE66A6A),
                ) { Text(badge, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp), color = Color.White, style = MaterialTheme.typography.labelSmall) }
            }
        }
    }
}

private suspend fun PointerInputScope.detectReelSurfaceGestures(
    haptics: HapticKit,
    seekThreshold: Float,
    onSurfaceTap: () -> Unit,
    onSeekBy: (Long) -> Unit,
    onSpeedStart: () -> Unit,
    onSpeedEnd: () -> Unit,
) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        var horizontalMode = false
        var longPressed = false
        var totalX = 0f
        var totalY = 0f
        var thresholdFired = false
        var speedStarted = false
        val slop = viewConfiguration.touchSlop
        val longPressTimeout = viewConfiguration.longPressTimeoutMillis

        while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            if (change.changedToUpIgnoreConsumed()) break

            val delta = change.positionChange()
            if (delta.x != 0f || delta.y != 0f) {
                totalX += delta.x
                totalY += delta.y
            }

            val elapsed = change.uptimeMillis - down.uptimeMillis
            if (!horizontalMode && !longPressed && abs(totalX) < slop && abs(totalY) < slop && elapsed >= longPressTimeout) {
                longPressed = true
                speedStarted = true
                haptics.threshold()
                onSpeedStart()
            }

            if (delta.x != 0f || delta.y != 0f) {
                if (!horizontalMode && !longPressed) {
                    if (abs(totalX) > slop || abs(totalY) > slop) {
                        if (abs(totalX) > abs(totalY) * 1.35f) {
                            horizontalMode = true
                            haptics.tick()
                            change.consume()
                        } else {
                            break
                        }
                    }
                } else if (horizontalMode) {
                    if (!thresholdFired && abs(totalX) > seekThreshold) {
                        thresholdFired = true
                        haptics.threshold()
                    }
                    change.consume()
                }
            }
        }

        if (speedStarted) onSpeedEnd()

        if (horizontalMode) {
            if (abs(totalX) > seekThreshold) {
                onSeekBy((totalX * 80f).toLong())
                haptics.success()
            }
        } else if (!longPressed && abs(totalX) < slop && abs(totalY) < slop) {
            onSurfaceTap()
        }
    }
}
