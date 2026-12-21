package com.futureape.kanleme.ui.screens

import com.futureape.kanleme.ui.components.morphAnchor
import com.futureape.kanleme.ui.components.MorphPanel
import com.futureape.kanleme.ui.util.homePhotoCoverImageRequest

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.unit.Dp
import com.futureape.kanleme.ui.components.isTabletLayout
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.futureape.kanleme.data.local.PhotoEntity
import com.futureape.kanleme.data.local.VideoEntity
import com.futureape.kanleme.data.repository.CleaningScope
import com.futureape.kanleme.data.repository.DashboardStats
import com.futureape.kanleme.data.settings.AppSettings
import com.futureape.kanleme.R
import com.futureape.kanleme.ui.components.AdaptiveCenter
import com.futureape.kanleme.ui.components.GlassSurface
import com.futureape.kanleme.ui.theme.MediaDeckCornerRadius
import com.futureape.kanleme.ui.theme.MediaDeckShape
import com.futureape.kanleme.ui.util.formatSize
import com.futureape.kanleme.ui.util.photoDisplayAspectRatio
import com.futureape.kanleme.ui.util.rememberHapticKit
import com.futureape.kanleme.ui.util.shareDailyReportImage
import com.futureape.kanleme.ui.viewmodel.KanlemeViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// Keepix immersive home visual path. Do not put legacy Liquid Glass UI in this file.
@Composable
internal fun ImmersiveCleanHomeScreen(
    contentPadding: PaddingValues,
    animateDeckEntry: Boolean,
    dashboard: DashboardStats,
    settings: AppSettings,
    photoScope: CleaningScope,
    videoScope: CleaningScope,
    photos: List<PhotoEntity>,
    videos: List<VideoEntity>,
    photoPreparing: Boolean,
    videoPreparing: Boolean,
    selectedIsPhoto: Boolean,
    onPhotoTab: () -> Unit,
    onVideoTab: () -> Unit,
    onPhoto: () -> Unit,
    onVideo: () -> Unit,
    onTimeline: () -> Unit,
    onTrash: () -> Unit,
    onFavorites: () -> Unit,
    onToday: () -> Unit,
    onSettings: () -> Unit,
    onPhotoType: (String) -> Unit,
    onPhotoDate: (String) -> Unit,
    onPhotoSort: (String) -> Unit,
    onPhotoBatch: (Int) -> Unit,
    onVideoDate: (String) -> Unit,
    onVideoSort: (String) -> Unit,
    onVideoBatch: (Int) -> Unit,
    onDailyReport: () -> Unit,
) {
    val context = LocalContext.current
    var menuExpanded by remember { mutableStateOf(false) }
    var menuPanel by remember { mutableStateOf(KeepixMenuPanel.ROOT) }
    var showPhotoDatePicker by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(menuExpanded) {
        if (!menuExpanded) menuPanel = KeepixMenuPanel.ROOT
    }
    val previewPhotos = photos.take(3)
    val previewVideos = videos.take(3)
    val previews = remember(context, selectedIsPhoto, previewPhotos, previewVideos) {
        if (selectedIsPhoto) {
            previewPhotos.mapIndexed { index, photo ->
                KeepixPreviewItem(
                    photo.uri, photo.displayName, false, photoDisplayAspectRatio(photo),
                    homePhotoCoverImageRequest(context, photo, featured = index == 0),
                    photo,
                )
            }
        } else {
            previewVideos.map { KeepixPreviewItem(it.uri, it.displayName, true, keepixPhotoAspectRatio(it.width, it.height)) }
        }
    }
    val canOpenDeck = if (selectedIsPhoto) {
        previews.isNotEmpty() || photoPreparing || dashboard.processedPhotoCount < dashboard.photoCount
    } else {
        previews.isNotEmpty() || videoPreparing || dashboard.processedVideoCount < dashboard.videoCount
    }
    val heroUri = previews.firstOrNull()?.uri
    var coverReady by remember(heroUri) { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (selectedIsPhoto) {
            if (coverReady) previewPhotos.firstOrNull()?.let { photo ->
                PhotoQueueBackdrop(photo, blurRadius = 34.dp, zoom = 1.12f, opacity = 0.58f)
            }
        } else if (heroUri != null) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(Uri.parse(heroUri))
                    .memoryCacheKey(heroUri + "#home_blur")
                    .diskCacheKey(heroUri)
                    .placeholderMemoryCacheKey(heroUri + "#home_deck")
                    .size(1080, 1080)
                    .crossfade(false)
                    .build(),
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(34.dp)
                    .graphicsLayer {
                        scaleX = 1.12f
                        scaleY = 1.12f
                        alpha = 0.58f
                    },
                contentScale = ContentScale.Crop,
            )
        }
        Box(
            Modifier.fillMaxSize().background(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    listOf(
                        Color.Black.copy(alpha = 0.54f),
                        Color.Black.copy(alpha = 0.18f),
                        Color.Black.copy(alpha = 0.40f),
                        Color.Black.copy(alpha = 0.88f),
                    )
                )
            )
        )
        AdaptiveCenter(maxWidth = 1280.dp) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val tablet = isTabletLayout(maxWidth, maxHeight)
                val selectorTop = if (maxHeight < 500.dp) 30.dp else 58.dp
                val deckHeightLimit = if (maxWidth < 500.dp) 650.dp else maxHeight
                fun closeMenu() {
                    menuExpanded = false
                    menuPanel = KeepixMenuPanel.ROOT
                }
                val menu: @Composable () -> Unit = {
                    KeepixQueueMenu(
                        modifier = Modifier.fillMaxWidth(),
                        selectedIsPhoto = selectedIsPhoto,
                        mediaType = photoScope.mediaType,
                        photoScope = photoScope,
                        videoScope = videoScope,
                        settings = settings,
                        panel = menuPanel,
                        onToggle = { closeMenu() },
                        onPanel = { menuPanel = it },
                        onPhotoTab = {
                            onPhotoTab()
                            menuPanel = KeepixMenuPanel.ROOT
                        },
                        onVideoTab = {
                            onVideoTab()
                            closeMenu()
                        },
                        onPhotoType = {
                            onPhotoType(it)
                            closeMenu()
                        },
                        onPhotoDate = {
                            onPhotoDate(it)
                            closeMenu()
                        },
                        onChoosePhotoDates = {
                            closeMenu()
                            showPhotoDatePicker = true
                        },
                        onPhotoSort = {
                            onPhotoSort(it)
                            closeMenu()
                        },
                        onPhotoBatch = {
                            onPhotoBatch(it)
                            closeMenu()
                        },
                        onVideoDate = {
                            onVideoDate(it)
                            closeMenu()
                        },
                        onVideoSort = {
                            onVideoSort(it)
                            closeMenu()
                        },
                        onVideoBatch = {
                            onVideoBatch(it)
                            closeMenu()
                        },
                    )
                }
                val deck: @Composable (Modifier) -> Unit = { modifier ->
                    KeepixHomeDeck(
                        items = previews,
                        tablet = tablet,
                        preparing = if (selectedIsPhoto) photoPreparing else videoPreparing,
                        selectedIsPhoto = selectedIsPhoto,
                        canOpen = canOpenDeck,
                        animateEntry = animateDeckEntry,
                        onCoverReady = { coverReady = true },
                        onClick = if (selectedIsPhoto) onPhoto else onVideo,
                        modifier = modifier,
                    )
                }
                val selector: @Composable () -> Unit = {
                    if (!menuExpanded) {
                        KeepixQueueSelector(
                            selectedIsPhoto = selectedIsPhoto,
                            mediaType = photoScope.mediaType,
                            scopeLabel = if (selectedIsPhoto && photoScope.dateMode != "all") {
                                dateModeMenuLabel(photoScope.dateMode)
                            } else null,
                            onClick = { menuExpanded = true },
                        )
                    }
                }
                if (tablet) {
                    TabletLibrary(
                        bottomInset = contentPadding.calculateBottomPadding(),
                        selector = selector,
                        onFavorites = onFavorites,
                        onTrash = onTrash,
                        menuExpanded = menuExpanded,
                        closeMenu = { closeMenu() },
                        menu = menu,
                        deck = deck,
                    )
                } else {
                    Box(Modifier.align(Alignment.TopCenter).widthIn(max = 760.dp).fillMaxSize()) {
                        Column(
                            Modifier.fillMaxSize().padding(
                                start = 22.dp, end = 22.dp, top = selectorTop,
                                bottom = contentPadding.calculateBottomPadding(),
                            ),
                            verticalArrangement = Arrangement.spacedBy(18.dp),
                        ) {
                            Box(Modifier.height(50.dp).zIndex(2f), contentAlignment = Alignment.CenterStart) {
                                selector()
                            }
                            deck(Modifier.weight(1f, fill = false).heightIn(max = deckHeightLimit).fillMaxSize())
                        }
                        MorphPanel(
                            visible = menuExpanded,
                            background = Color(0xFF202020),
                            alignment = Alignment.TopStart,
                            onDismiss = { closeMenu() },
                            modifier = Modifier
                                .padding(start = 22.dp, top = selectorTop, bottom = 16.dp)
                                .widthIn(max = 480.dp).fillMaxWidth(0.70f),
                        ) { menu() }
                    }
                }
            }
        }
        OrganizerDatePickerAnimatedOverlay(
            visible = showPhotoDatePicker,
            title = stringResource(R.string.photo_date_filter_title),
            currentMode = photoScope.dateMode,
            onApply = onPhotoDate,
            onDismiss = { showPhotoDatePicker = false },
            allowCustomRange = true,
        )
    }
}

@Composable
private fun TabletLibrary(
    bottomInset: Dp,
    selector: @Composable () -> Unit,
    onFavorites: () -> Unit,
    onTrash: () -> Unit,
    menuExpanded: Boolean,
    closeMenu: () -> Unit,
    menu: @Composable () -> Unit,
    deck: @Composable (Modifier) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding()) {
        val edge = (maxWidth * 0.045f).coerceIn(28.dp, 60.dp)
        val top = (maxHeight * 0.03f).coerceIn(12.dp, 32.dp)
        // Leave the corners free for the library controls. The front photo always
        // shares its horizontal centre with the review stage and the dock.
        deck(
            Modifier.align(Alignment.Center).padding(
                top = top + if (maxWidth > maxHeight) 26.dp else 60.dp,
                bottom = bottomInset,
            ).fillMaxSize(),
        )
        Row(
            Modifier.fillMaxWidth().padding(horizontal = edge).padding(top = top),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Box(Modifier.weight(1f)) { selector() }
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color(0xFF2D2D2D).copy(alpha = 0.72f),
                contentColor = Color.White,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
            ) {
                Row(Modifier.padding(horizontal = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.IconButton(onClick = onFavorites, modifier = Modifier.size(50.dp)) {
                        Icon(Icons.Rounded.FavoriteBorder, stringResource(R.string.me_favorites))
                    }
                    Box(Modifier.width(1.dp).height(18.dp).background(Color.White.copy(alpha = 0.18f)))
                    androidx.compose.material3.IconButton(onClick = onTrash, modifier = Modifier.size(50.dp)) {
                        Icon(Icons.Rounded.Delete, stringResource(R.string.me_trash))
                    }
                }
            }
        }
        MorphPanel(
            visible = menuExpanded,
            background = Color(0xFF202020),
            alignment = Alignment.TopStart,
            onDismiss = closeMenu,
            modifier = Modifier.padding(start = edge, top = top, bottom = 24.dp).width(348.dp),
        ) { menu() }
    }
}

private enum class KeepixMenuPanel {
    ROOT,
    RANGE,
    SORT,
    BATCH,
}

private data class KeepixPreviewItem(
    val uri: String,
    val name: String,
    val video: Boolean,
    val aspectRatio: Float,
    val imageModel: ImageRequest? = null,
    val photo: PhotoEntity? = null,
)

private fun keepixPhotoAspectRatio(width: Int, height: Int): Float =
    ((width.takeIf { it > 0 } ?: 1).toFloat() / (height.takeIf { it > 0 } ?: 1).toFloat()).coerceIn(0.42f, 2.20f)

@Composable
private fun KeepixQueueSelector(
    selectedIsPhoto: Boolean,
    mediaType: String,
    scopeLabel: String?,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.height(50.dp).morphAnchor("queue-selector", 22.dp, color = Color(0xFF2D2D2D),
            icon = if (selectedIsPhoto) Icons.Rounded.PhotoLibrary else Icons.Rounded.Movie),
        shape = RoundedCornerShape(22.dp),
        color = Color(0xFF2D2D2D).copy(alpha = 0.72f),
        contentColor = Color.White,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(19.dp), tint = Color.White.copy(alpha = 0.84f))
            Icon(if (selectedIsPhoto) Icons.Rounded.PhotoLibrary else Icons.Rounded.Movie, contentDescription = null, modifier = Modifier.size(22.dp), tint = Color.White)
            Column {
                Text(
                    if (selectedIsPhoto) photoTypeMenuLabel(mediaType) else stringResource(R.string.immersive_video_label),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                )
                if (scopeLabel != null) {
                    Text(
                        scopeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun KeepixQueueMenu(
    modifier: Modifier,
    selectedIsPhoto: Boolean,
    mediaType: String,
    photoScope: CleaningScope,
    videoScope: CleaningScope,
    settings: AppSettings,
    panel: KeepixMenuPanel,
    onToggle: () -> Unit,
    onPanel: (KeepixMenuPanel) -> Unit,
    onPhotoTab: () -> Unit,
    onVideoTab: () -> Unit,
    onPhotoType: (String) -> Unit,
    onPhotoDate: (String) -> Unit,
    onChoosePhotoDates: () -> Unit,
    onPhotoSort: (String) -> Unit,
    onPhotoBatch: (Int) -> Unit,
    onVideoDate: (String) -> Unit,
    onVideoSort: (String) -> Unit,
    onVideoBatch: (Int) -> Unit,
) {
    val activeBatch = if (selectedIsPhoto) settings.photoBatchSize else settings.videoBatchSize
    val activeDateMode = if (selectedIsPhoto) photoScope.dateMode else videoScope.dateMode
    val activeSortOrder = if (selectedIsPhoto) photoScope.sortOrder else videoScope.sortOrder
    val togglePanel: (KeepixMenuPanel) -> Unit = { target ->
        onPanel(if (panel == target) KeepixMenuPanel.ROOT else target)
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(32.dp),
        color = Color(0xFF363636).copy(alpha = 0.76f),
        contentColor = Color.White,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
        shadowElevation = 12.dp,
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                modifier = Modifier
                    .height(50.dp)
                    .fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(19.dp), tint = Color.White.copy(alpha = 0.84f))
                Icon(if (selectedIsPhoto) Icons.Rounded.PhotoLibrary else Icons.Rounded.Movie, contentDescription = null, modifier = Modifier.size(22.dp), tint = Color.White)
                Text(
                    if (selectedIsPhoto) photoTypeMenuLabel(mediaType) else stringResource(R.string.immersive_video_label),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                )
            }
            Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp).height(1.dp).background(Color.White.copy(alpha = 0.10f)))
            KeepixMenuRow(stringResource(R.string.immersive_photo_label), selectedIsPhoto && photoScope.mediaType == "all", Icons.Rounded.PhotoLibrary) { onPhotoType("all") }
            KeepixMenuRow(stringResource(R.string.immersive_photo_screenshot), selectedIsPhoto && photoScope.mediaType == "screenshot", Icons.Rounded.Image) { onPhotoType("screenshot") }
            KeepixMenuRow(stringResource(R.string.immersive_photo_selfie), selectedIsPhoto && photoScope.mediaType == "selfie", Icons.Rounded.Image) { onPhotoType("selfie") }
            KeepixMenuRow(stringResource(R.string.immersive_photo_motion), selectedIsPhoto && photoScope.mediaType == "motion", Icons.Rounded.PlayCircle) { onPhotoType("motion") }
            KeepixMenuRow(stringResource(R.string.immersive_photo_gif), selectedIsPhoto && photoScope.mediaType == "gif", Icons.Rounded.Image) { onPhotoType("gif") }
            KeepixMenuRow(stringResource(R.string.immersive_video_label), !selectedIsPhoto, Icons.Rounded.Movie, onClick = onVideoTab)
            Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp).height(1.dp).background(Color.White.copy(alpha = 0.12f)))
            KeepixMenuRow(
                title = stringResource(R.string.immersive_scope_title),
                selected = false,
                icon = Icons.Rounded.CalendarToday,
                value = dateModeMenuLabel(activeDateMode),
                showChevron = true,
                expanded = panel == KeepixMenuPanel.RANGE,
                onClick = { togglePanel(KeepixMenuPanel.RANGE) },
            )
            AnimatedVisibility(visible = panel == KeepixMenuPanel.RANGE) {
                Column {
                    if (selectedIsPhoto) {
                        KeepixMenuRow(
                            title = stringResource(R.string.organizer_custom_photo_dates),
                            selected = activeDateMode.contains(':'),
                            icon = Icons.Rounded.CalendarToday,
                            showChevron = true,
                            onClick = onChoosePhotoDates,
                        )
                    }
                    KeepixChoiceList(
                        options = listOf("all", "year", "month", "seven_days", "today_history").map { it to dateModeMenuLabel(it) },
                        selected = activeDateMode,
                        onSelect = { if (selectedIsPhoto) onPhotoDate(it) else onVideoDate(it) },
                    )
                }
            }
            KeepixMenuRow(
                title = stringResource(R.string.immersive_sort_title),
                selected = false,
                icon = Icons.Rounded.Share,
                value = if (activeSortOrder == "newest") {
                    stringResource(R.string.immersive_sort_newest)
                } else {
                    stringResource(R.string.immersive_sort_random)
                },
                showChevron = true,
                expanded = panel == KeepixMenuPanel.SORT,
                onClick = { togglePanel(KeepixMenuPanel.SORT) },
            )
            AnimatedVisibility(visible = panel == KeepixMenuPanel.SORT) {
                KeepixChoiceList(
                    options = listOf(
                        "random" to stringResource(R.string.immersive_sort_random),
                        "newest" to stringResource(R.string.immersive_sort_newest),
                    ),
                    selected = activeSortOrder,
                    onSelect = { if (selectedIsPhoto) onPhotoSort(it) else onVideoSort(it) },
                )
            }
            KeepixMenuRow(
                title = stringResource(R.string.immersive_batch_title),
                selected = false,
                icon = Icons.Rounded.Tune,
                value = activeBatch.toString(),
                showChevron = true,
                expanded = panel == KeepixMenuPanel.BATCH,
                onClick = { togglePanel(KeepixMenuPanel.BATCH) },
            )
            AnimatedVisibility(visible = panel == KeepixMenuPanel.BATCH) {
                KeepixBatchSlider(
                    value = activeBatch,
                    onSelect = { size -> if (selectedIsPhoto) onPhotoBatch(size) else onVideoBatch(size) },
                )
            }
        }
    }
}

@Composable
private fun KeepixBatchSlider(value: Int, onSelect: (Int) -> Unit) {
    var localValue by remember(value) { mutableStateOf(value.coerceIn(1, 100).toFloat()) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.immersive_batch_title), style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.62f))
            Text((localValue + 0.5f).toInt().coerceIn(1, 100).toString(), style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = localValue,
            onValueChange = { localValue = it },
            valueRange = 1f..100f,
            steps = 98,
            onValueChangeFinished = { onSelect((localValue + 0.5f).toInt().coerceIn(1, 100)) },
        )
    }
}

@Composable
private fun KeepixSubMenuHeader(title: String, onBack: () -> Unit) {
    KeepixMenuRow(
        title = title,
        selected = false,
        icon = Icons.Rounded.KeyboardArrowDown,
        value = stringResource(R.string.immersive_back),
        onClick = onBack,
    )
    Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp).height(1.dp).background(Color.White.copy(alpha = 0.12f)))
}

@Composable
private fun KeepixChoiceList(
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        options.forEach { (value, label) ->
            KeepixMenuRow(
                title = label,
                selected = value == selected,
                icon = Icons.Rounded.Tune,
                onClick = { onSelect(value) },
            )
        }
    }
}

@Composable
private fun KeepixMenuRow(
    title: String,
    selected: Boolean,
    icon: ImageVector,
    value: String? = null,
    showChevron: Boolean = false,
    expanded: Boolean = false,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        shape = RoundedCornerShape(18.dp),
        color = if (selected) Color.White.copy(alpha = 0.10f) else Color.Transparent,
        contentColor = Color.White,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(if (selected) "✓" else "", modifier = Modifier.width(16.dp), style = MaterialTheme.typography.titleMedium, color = Color.White)
            Icon(icon, contentDescription = null, modifier = Modifier.size(21.dp), tint = Color.White.copy(alpha = 0.88f))
            Text(
                title, modifier = Modifier.weight(1f),
                style = if (value == null) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            if (value != null) {
                Text(
                    value,
                    modifier = Modifier.widthIn(max = 96.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.62f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (showChevron) {
                Text(if (expanded) "⌃" else "›", style = MaterialTheme.typography.titleLarge, color = Color.White.copy(alpha = 0.56f), fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun photoTypeMenuLabel(type: String): String = when (type) {
    "screenshot" -> stringResource(R.string.immersive_photo_screenshot)
    "selfie" -> stringResource(R.string.immersive_photo_selfie)
    "motion" -> stringResource(R.string.immersive_photo_motion)
    "gif" -> stringResource(R.string.immersive_photo_gif)
    "raw" -> stringResource(R.string.immersive_photo_raw)
    "long" -> stringResource(R.string.immersive_photo_long)
    else -> stringResource(R.string.immersive_photo_label)
}

@Composable
private fun dateModeMenuLabel(mode: String): String = when (mode) {
    "seven_days" -> stringResource(R.string.organizer_date_recent_days, 7)
    "month" -> stringResource(R.string.immersive_date_recent_month)
    "year" -> stringResource(R.string.immersive_date_recent_year)
    "today_history" -> stringResource(R.string.organizer_date_today_history)
    else -> organizerDateModeLabel(mode)
}

private fun nextDateMode(mode: String): String = when (mode) {
    "all" -> "year"
    "year" -> "month"
    "month" -> "seven_days"
    else -> "all"
}

@Composable
private fun KeepixHomeCircle(icon: ImageVector, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.size(52.dp).morphAnchor("home-icon:" + icon.name, 26.dp, icon = icon),
        shape = CircleShape,
        color = Color.White.copy(alpha = 0.13f),
        contentColor = Color.White,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp), tint = Color.White.copy(alpha = 0.86f))
        }
    }
}

@Composable
private fun KeepixHomeDeck(
    tablet: Boolean,
    items: List<KeepixPreviewItem>,
    preparing: Boolean,
    selectedIsPhoto: Boolean,
    canOpen: Boolean,
    animateEntry: Boolean,
    onCoverReady: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val deckClickSource = remember { MutableInteractionSource() }
    val density = LocalDensity.current
    val visibleItems = items.take(3)
    val visibleKey = visibleItems.joinToString("|") { it.uri }
    // Keep the source card's settled position across navigation so photo-screen
    // shared transitions can collapse back to the exact place they expanded from.
    var lastAnimatedKey by rememberSaveable { mutableStateOf<String?>(null) }
    val deckEntryStartPx = with(density) { 420.dp.toPx() }
    val deckEntryOffsets = remember(visibleKey, deckEntryStartPx) {
        val initialOffset = if (lastAnimatedKey == visibleKey) 0f else deckEntryStartPx
        List(3) { Animatable(initialOffset) }
    }
    LaunchedEffect(visibleKey, animateEntry) {
        if (visibleItems.isNotEmpty() && lastAnimatedKey != visibleKey) {
            lastAnimatedKey = visibleKey
            if (animateEntry) {
                deckEntryOffsets.forEachIndexed { index, offset ->
                    launch {
                        kotlinx.coroutines.delay(index * 75L)
                        offset.animateTo(
                            targetValue = 0f,
                            animationSpec = tween(540, easing = FastOutSlowInEasing),
                        )
                    }
                }
            } else {
                deckEntryOffsets.forEach { it.snapTo(0f) }
            }
        }
    }
    BoxWithConstraints(
        modifier = modifier
            .clickable(
                interactionSource = deckClickSource,
                indication = null,
                onClick = {
                    if (canOpen) onClick()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (visibleItems.isEmpty()) {
            Box(
                Modifier
                    .fillMaxWidth(0.88f)
                    .height(500.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (preparing) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(0.26f),
                        color = Color.White.copy(alpha = 0.58f),
                        trackColor = Color.White.copy(alpha = 0.12f),
                    )
                } else {
                    Text(
                        if (selectedIsPhoto) {
                            stringResource(R.string.immersive_no_pending_photos)
                        } else {
                            stringResource(R.string.immersive_no_pending_videos)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White.copy(alpha = 0.62f),
                        textAlign = TextAlign.Center,
                    )
                }
            }
        } else {
            val rotations = if (tablet) listOf(2.6f, -10f, 11f) else listOf(6f, -7f, 9f)
            val offsetScale = minOf(maxWidth / 390.dp, maxHeight / 650.dp, 1.2f)
            val offsetsX = listOf(18.dp, -78.dp, 86.dp)
            val offsetsY = listOf(-8.dp, 76.dp, 118.dp)
            val fills = listOf(0.88f, 0.84f, 0.78f)
            val leadWidth = minOf(maxWidth * 0.61f, maxHeight * 0.89f * visibleItems.first().aspectRatio)
            visibleItems.forEachIndexed { originalIndex, item ->
                val isTop = originalIndex == 0
                val cardWidth = when {
                    !tablet -> minOf(maxWidth * fills[originalIndex], maxHeight * (if (isTop) 0.88f else 0.70f) * item.aspectRatio)
                    isTop -> leadWidth
                    else -> minOf(maxWidth * 0.48f, maxHeight * 0.71f * item.aspectRatio)
                }
                val x = when {
                    !tablet -> offsetsX[originalIndex] * offsetScale
                    isTop -> 0.dp
                    else -> {
                        // Overlap the next cards even when their aspect ratios differ.
                        val reach = minOf((leadWidth + cardWidth) * 0.34f, (maxWidth - cardWidth) * (if (maxWidth < maxHeight) 0.32f else 0.41f))
                        if (originalIndex == 1) -reach else reach
                    }
                }
                val y = when {
                    !tablet -> offsetsY[originalIndex] * offsetScale
                    isTop -> maxHeight * -0.015f
                    else -> maxHeight * 0.045f
                }
                val entryStart = deckEntryStartPx + originalIndex * with(density) { 42.dp.toPx() }
                val context = LocalContext.current
                val cardImage = item.imageModel ?: ImageRequest.Builder(context)
                    .data(Uri.parse(item.uri)).memoryCacheKey(item.uri + "#home_deck")
                    .diskCacheKey(item.uri).placeholderMemoryCacheKey(item.uri + "#home_deck")
                    .size(900, 1200).crossfade(false).build()
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .zIndex(-originalIndex.toFloat())
                        .width(cardWidth)
                        .aspectRatio(item.aspectRatio)
                        .graphicsLayer {
                            val entryOffset = deckEntryOffsets.getOrNull(originalIndex)?.value ?: 0f
                            val entryProgress = (1f - entryOffset / entryStart.coerceAtLeast(1f)).coerceIn(0f, 1f)
                            rotationZ = rotations.getOrElse(originalIndex) { 0f }
                            translationX = x.toPx()
                            translationY = y.toPx() + entryOffset
                            alpha = entryProgress
                            val baseScale = if (isTop) 1f else 0.96f
                            val entryScale = 0.92f + entryProgress * 0.08f
                            scaleX = baseScale * entryScale
                            scaleY = baseScale * entryScale
                        }
                        .then(if (isTop) Modifier.morphAnchor("home-deck", MediaDeckCornerRadius, image = cardImage, imageAspectRatio = item.aspectRatio) else Modifier)
                        .then(if (tablet) Modifier.shadow(24.dp, MediaDeckShape, clip = false) else Modifier)
                        .clip(MediaDeckShape),
                ) {
                    val load = item.photo?.let { rememberPhotoLoad(it) }
                    AsyncImage(
                        model = load?.request(cardImage) ?: cardImage,
                        contentDescription = item.name,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        onSuccess = { load?.succeeded(); if (isTop) onCoverReady() },
                        onError = { load?.failed(it.result.throwable) },
                    )
                    if (load != null) PhotoLoadNotice(load, item.photo, tapForDetails = false)
                    Box(
                        Modifier.fillMaxSize().background(
                            androidx.compose.ui.graphics.Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Transparent, Color.Black.copy(alpha = 0.28f))
                            )
                        )
                    )
                    if (tablet && !isTop) {
                        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.20f)))
                    }
                    if (item.video) {
                        Surface(
                            modifier = Modifier.align(Alignment.TopEnd).padding(14.dp),
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.46f),
                            contentColor = Color.White,
                        ) {
                            Icon(Icons.Rounded.PlayCircle, contentDescription = null, modifier = Modifier.padding(8.dp).size(24.dp))
                        }
                    }
                }
            }
        }
}
}



