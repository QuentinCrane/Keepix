package com.futureape.kanleme.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.futureape.kanleme.R
import com.futureape.kanleme.data.local.PhotoEntity
import com.futureape.kanleme.data.local.VideoEntity
import com.futureape.kanleme.data.repository.PhotoDateRange
import com.futureape.kanleme.data.settings.AppSettings
import com.futureape.kanleme.data.settings.HapticLevel
import com.futureape.kanleme.ui.components.AdaptiveWidthInfo
import com.futureape.kanleme.ui.components.FloatingGlassNav
import com.futureape.kanleme.ui.components.FloatingGlassRail
import com.futureape.kanleme.ui.components.PrimaryRailSpace
import com.futureape.kanleme.ui.components.windowUsesNavigationRail
import com.futureape.kanleme.ui.components.windowUsesTabletLayout
import com.futureape.kanleme.ui.components.LocalMorphAnimationsEnabled
import com.futureape.kanleme.ui.components.LocalMorphRegistry
import com.futureape.kanleme.ui.navigation.PrimaryDockBottomPadding
import com.futureape.kanleme.ui.navigation.primaryNavItems
import com.futureape.kanleme.ui.util.rememberHapticKit
import java.util.concurrent.TimeUnit

private const val PhotoSampleWidth = 480
private const val PhotoSampleHeight = 720
private const val PreviewProgressPercent = 40
private const val PreviewRemainingCount = 24
private const val PreviewActionCount = 3

@Composable
internal fun PhotoOrganizerDisplayPreview(
    settings: AppSettings,
    onToggleFocus: () -> Unit,
    onToggleTopBar: () -> Unit,
    onToggleFilterChips: () -> Unit,
    onToggleFolderChips: () -> Unit,
    onToggleActionRail: () -> Unit,
    onToggleInfoBar: () -> Unit,
    onToggleGestureHint: () -> Unit,
) {
    val packageName = LocalContext.current.packageName
    val album = stringResource(R.string.video_local_album)
    val photos = remember(packageName, album) {
        val date = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(3)
        val photo = PhotoEntity(
            id = -1,
            mediaStoreId = 0,
            uri = "android.resource://$packageName/${R.drawable.settings_organizer_sample}",
            displayName = "settings_organizer_sample.webp",
            size = 0,
            dateTaken = date,
            dateAdded = date,
            dateModified = date,
            folderPath = "",
            folderName = album,
            mimeType = "image/webp",
            width = PhotoSampleWidth,
            height = PhotoSampleHeight,
        )
        listOf(photo, photo.copy(id = -2))
    }
    val sampleType = stringResource(
        when (settings.photoMediaType) {
            "normal" -> R.string.photo_filter_normal
            "screenshot" -> R.string.photo_filter_screenshot
            "selfie" -> R.string.photo_filter_selfie
            "motion" -> R.string.photo_filter_motion
            "gif" -> R.string.photo_filter_gif
            "long" -> R.string.photo_filter_long_image
            else -> R.string.photo_filter_all
        }
    )
    val dateLabel = if (settings.photoDateMode.startsWith(PhotoDateRange.PREFIX)) {
        stringResource(R.string.organizer_date_range)
    } else organizerDateModeLabel(settings.photoDateMode)
    val haptics = rememberHapticKit(settings.copy(hapticLevel = HapticLevel.OFF))
    var feedback by remember { mutableStateOf(PhotoSwipeFeedback()) }
    OrganizerPreviewViewport { safePadding ->
        ImmersivePhotoCleanContent(
            photos = photos,
            currentPhoto = photos.first(),
            settings = settings,
            displayOptions = settings.toPhotoCleanDisplayOptions(),
            mediaFilters = listOf(sampleType to PreviewRemainingCount.toString()),
            haptics = haptics,
            progressPercent = PreviewProgressPercent,
            remaining = PreviewRemainingCount,
            sessionActionCount = PreviewActionCount,
            undoAnimation = null,
            onBack = {},
            onOpenPhoto = { onToggleGestureHint() },
            onSwipeFeedbackChanged = { feedback = it },
            photoSwipeFeedback = { feedback },
            onGuideTargetPositioned = { _, _ -> },
            onUndoAnimationConsumed = {},
            onAction = { _, _, _, _ -> false },
            onDeckExitFinished = {},
            onShare = onToggleActionRail,
            onUndo = { if (!settings.photoFocusMode) onToggleActionRail() },
            onToggleFocus = onToggleFocus,
            dateFilterLabel = dateLabel,
            onDateClick = onToggleFilterChips,
            onFolderClick = onToggleFolderChips,
            previewActions = PhotoCleanPreviewActions(onToggleTopBar, onToggleFilterChips, onToggleInfoBar),
            contentPadding = safePadding,
        )
    }
}

@Composable
internal fun VideoOrganizerDisplayPreview(
    settings: AppSettings,
    onToggleTopBar: () -> Unit,
    onToggleActionRail: () -> Unit,
    onToggleInfoPanel: () -> Unit,
    onToggleFolderChips: () -> Unit,
    onToggleProgressBar: () -> Unit,
) {
    val album = stringResource(R.string.video_local_album)
    val sampleVideo = remember(album) {
        val date = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(3)
        VideoEntity(
            id = -1,
            mediaStoreId = 0,
            uri = "",
            displayName = "",
            size = 28_500_000,
            duration = 40_000,
            dateTaken = date,
            dateAdded = date,
            dateModified = date,
            folderPath = "",
            folderName = album,
            mimeType = "video/mp4",
            width = PhotoSampleWidth,
            height = PhotoSampleHeight,
        )
    }
    var progress by remember { mutableFloatStateOf(0.35f) }
    val rail = windowUsesNavigationRail()
    val tablet = windowUsesTabletLayout()
    OrganizerPreviewViewport { safePadding ->
        Box(Modifier.fillMaxSize()) {
            val contentPadding = if (rail || tablet) Modifier.padding(
                start = if (rail) PrimaryRailSpace else 0.dp,
                bottom = safePadding.calculateBottomPadding(),
            ) else Modifier
            Box(Modifier.fillMaxSize().then(contentPadding)) {
                AdaptiveWidthInfo { isMediumOrExpanded, isExpanded ->
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Box(videoReelViewport(settings.videoDisplayMode, isMediumOrExpanded, isExpanded).fillMaxWidth()) {
                            Image(
                                painter = painterResource(R.drawable.settings_organizer_sample),
                                contentDescription = null,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = settings.videoDisplayMode.reelContentScale(),
                            )
                            VideoReelOverlays(
                                video = sampleVideo,
                                settings = settings,
                                chromeVisible = settings.videoChromeVisible,
                                bottomContentPadding = if (rail) 28.dp else VideoReelDockContentPadding,
                                progress = { progress },
                                onProgressChange = { progress = it },
                                onProgressChangeFinished = onToggleProgressBar,
                                onRestoreActionRail = onToggleActionRail,
                                enableRailDragging = false,
                                onInfoClick = onToggleInfoPanel,
                            ) { horizontal ->
                                ReelActionRail(
                                    muted = settings.videoDefaultMuted,
                                    displayMode = settings.videoDisplayMode,
                                    chromeVisible = settings.videoChromeVisible,
                                    sessionActionCount = PreviewActionCount,
                                    onToggleChrome = onToggleActionRail,
                                    onMute = onToggleActionRail,
                                    onToggleDisplayMode = onToggleActionRail,
                                    onFavorite = onToggleActionRail,
                                    onDelete = onToggleActionRail,
                                    onUndo = onToggleActionRail,
                                    onShare = onToggleActionRail,
                                    horizontal = horizontal,
                                )
                            }
                        }
                    }
                }
                VideoReelHeader(
                    settings = settings,
                    chromeVisible = settings.videoChromeVisible,
                    dateMode = settings.videoDateMode,
                    progressPercent = PreviewProgressPercent,
                    remainingCount = PreviewRemainingCount,
                    deletedSizeBytes = 0,
                    onToggleDisplayMode = onToggleTopBar,
                    onDateClick = onToggleTopBar,
                    onFolderClick = onToggleFolderChips,
                    onProgressClick = onToggleTopBar,
                    modifier = Modifier.padding(top = safePadding.calculateTopPadding()),
                    includeStatusBarsPadding = false,
                )
            }
            if (rail) {
                FloatingGlassRail(
                    selectedIndex = 1,
                    items = primaryNavItems(),
                    onSelected = {},
                    enabled = false,
                    modifier = Modifier.align(Alignment.CenterStart).padding(start = 10.dp).heightIn(max = 300.dp),
                )
            } else {
                FloatingGlassNav(
                    tablet = tablet,
                    selectedIndex = 1,
                    items = primaryNavItems(),
                    onSelected = {},
                    enabled = false,
                    modifier = Modifier.align(Alignment.BottomCenter)
                        .padding(bottom = safePadding.calculateBottomPadding() + PrimaryDockBottomPadding),
                )
            }
        }
    }
}

@Composable
private fun OrganizerPreviewViewport(content: @Composable (PaddingValues) -> Unit) {
    val density = LocalDensity.current
    val window = LocalWindowInfo.current.containerSize
    val width = with(density) { window.width.toDp() }.takeIf { it > 0.dp } ?: 390.dp
    val height = with(density) { window.height.toDp() }.takeIf { it > 0.dp } ?: 840.dp
    val safePadding = WindowInsets.safeDrawing.asPaddingValues(density)
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val scale = minOf(maxWidth / width, 548.dp / height, 1f)
        if (scale > 0f) {
            // Keep the organizer's original layout constraints within the smaller preview.
            Box(Modifier.size(width * scale, height * scale).clip(RoundedCornerShape(22.dp)).background(Color.Black)) {
                CompositionLocalProvider(
                    LocalDensity provides Density(density.density * scale, density.fontScale),
                    LocalMorphRegistry provides null,
                    LocalMorphAnimationsEnabled provides false,
                ) {
                    content(safePadding)
                }
            }
        }
    }
}
