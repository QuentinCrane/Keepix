package com.futureape.kanleme.ui.screens

import com.futureape.kanleme.ui.components.morphAnchor

import android.net.Uri
import android.content.ContentUris
import android.provider.MediaStore
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.imageLoader
import com.futureape.kanleme.data.local.PhotoEntity
import com.futureape.kanleme.data.local.ProcessingStatus
import com.futureape.kanleme.data.local.TrashItemEntity
import com.futureape.kanleme.data.local.VideoEntity
import com.futureape.kanleme.data.repository.AchievementUi
import com.futureape.kanleme.R
import com.futureape.kanleme.ui.components.EmptyState
import com.futureape.kanleme.ui.components.GlassSurface
import com.futureape.kanleme.ui.components.MetricPill
import com.futureape.kanleme.ui.util.executeIfNotCached
import com.futureape.kanleme.ui.util.formatSize
import com.futureape.kanleme.ui.util.imagePrefetchPolicy
import com.futureape.kanleme.ui.util.isLowRamDevice
import com.futureape.kanleme.ui.util.mediaImageRequest
import com.futureape.kanleme.ui.util.openVideoInSystemGallery
import com.futureape.kanleme.ui.viewmodel.KanlemeViewModel
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private sealed class TodayMemoryItem {
    abstract val stableId: String
    abstract val year: Int
    abstract val dateTaken: Long
    abstract val displayName: String
    abstract val folderName: String
    abstract val size: Long
    abstract val uri: String
    abstract val mediaStoreId: Long
    abstract val status: String
    abstract val isVideo: Boolean

    data class PhotoItem(val photo: PhotoEntity) : TodayMemoryItem() {
        override val stableId: String = "photo-" + photo.id
        override val year: Int = yearOf(photo.dateTaken)
        override val dateTaken: Long = photo.dateTaken
        override val displayName: String = photo.displayName
        override val folderName: String = photo.folderName
        override val size: Long = photo.size
        override val uri: String = photo.uri
        override val mediaStoreId: Long = photo.mediaStoreId
        override val status: String = photo.processingStatus
        override val isVideo: Boolean = false
    }

    data class VideoItem(val video: VideoEntity) : TodayMemoryItem() {
        override val stableId: String = "video-" + video.id
        override val year: Int = yearOf(video.dateTaken)
        override val dateTaken: Long = video.dateTaken
        override val displayName: String = video.displayName
        override val folderName: String = video.folderName
        override val size: Long = video.size
        override val uri: String = video.uri
        override val mediaStoreId: Long = video.mediaStoreId
        override val status: String = video.processingStatus
        override val isVideo: Boolean = true
    }
}

@Composable
fun TodayInHistoryScreen(
    viewModel: KanlemeViewModel,
    onBack: () -> Unit,
    onOpenPhoto: (PhotoEntity) -> Unit,
) {
    val photos by viewModel.todayInHistoryPhotos.collectAsStateWithLifecycle()
    val videos by viewModel.todayInHistoryVideos.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val memories = remember(photos, videos) {
        (photos.map { TodayMemoryItem.PhotoItem(it) } + videos.map { TodayMemoryItem.VideoItem(it) })
            .sortedByDescending { it.dateTaken }
    }
    val grouped = remember(memories) { memories.groupBy { it.year }.toSortedMap(compareByDescending { it }) }
    var expandedYears by remember(grouped.keys) { mutableStateOf(grouped.keys.take(1).toSet()) }

    ProfileDarkPage {
        Column(Modifier.fillMaxSize().navigationBarsPadding().padding(top = 46.dp)) {
            ProfilePageHeader(
                title = stringResource(R.string.today_history_title),
                subtitle = stringResource(R.string.today_history_subtitle),
                onBack = onBack,
                modifier = Modifier.padding(horizontal = 22.dp),
            )
            Spacer(Modifier.height(18.dp))
            if (memories.isEmpty()) {
                ProfileEmptyState(
                    stringResource(R.string.today_history_empty_title),
                    stringResource(R.string.today_history_empty_body),
                    stringResource(R.string.timeline_sync),
                    { viewModel.refreshLibrary() },
                    modifier = Modifier.padding(horizontal = 22.dp),
                )
            } else {
                TodayMemoryPrefetch(memories = memories)
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val columns = ((maxWidth - 36.dp) / 152.dp).toInt().coerceIn(3, 7)
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 4.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item {
                            TodaySummaryCard(
                                yearCount = grouped.size,
                                photoCount = photos.size,
                                videoCount = videos.size,
                            )
                        }
                        grouped.forEach { (year, yearItems) ->
                            item(key = "year-$year") {
                                TodayYearHeader(
                                    year = year,
                                    count = yearItems.size,
                                    photoCount = yearItems.count { !it.isVideo },
                                    videoCount = yearItems.count { it.isVideo },
                                    expanded = year in expandedYears,
                                    onToggle = {
                                        expandedYears = if (year in expandedYears) expandedYears - year else expandedYears + year
                                    },
                                )
                            }
                            if (year in expandedYears) {
                                items(yearItems.chunked(columns), key = { row -> row.joinToString("-") { it.stableId } }) { row ->
                                    TodayMemoryGridRow(
                                        row = row,
                                        columns = columns,
                                        onClick = { item ->
                                            when (item) {
                                                is TodayMemoryItem.PhotoItem -> onOpenPhoto(item.photo)
                                                is TodayMemoryItem.VideoItem -> openVideoInSystemGallery(context, item.video)
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PhotoHistoryScreen(
    viewModel: KanlemeViewModel,
    onBack: () -> Unit,
    onOpenPhoto: (PhotoEntity) -> Unit,
) {
    val photos by viewModel.cleanedPhotoHistory.collectAsStateWithLifecycle()
    ProfileDarkPage {
        Column(Modifier.fillMaxSize().padding(top = 46.dp)) {
            ProfilePageHeader(
                title = stringResource(R.string.photo_history_title),
                subtitle = stringResource(R.string.photo_history_subtitle),
                onBack = onBack,
                modifier = Modifier.padding(horizontal = 22.dp),
            )
            Spacer(Modifier.height(18.dp))
        if (photos.isEmpty()) {
            ProfileEmptyState(
                stringResource(R.string.photo_history_empty_title),
                stringResource(R.string.photo_history_empty_body),
                stringResource(R.string.timeline_sync),
                { viewModel.refreshLibrary() },
                modifier = Modifier.padding(horizontal = 22.dp),
            )
        } else {
            PhotoGrid(
                photos = photos,
                modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp),
                onPhotoClick = onOpenPhoto,
            )
        }
        }
    }
}

@Composable
private fun TodaySummaryCard(yearCount: Int, photoCount: Int, videoCount: Int) {
    ProfilePanel(shape = RoundedCornerShape(30.dp)) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(52.dp).clip(CircleShape).background(ProfileScreenAccent.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.CalendarToday, contentDescription = null, tint = ProfileScreenAccent)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.today_history_found_years, yearCount), style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.SemiBold)
                Text(stringResource(R.string.today_history_photo_video_counts, photoCount, videoCount), style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.58f))
            }
        }
    }
}

@Composable
private fun TodayYearHeader(
    year: Int,
    count: Int,
    photoCount: Int,
    videoCount: Int,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    ProfilePanel(modifier = Modifier.clickable(onClick = onToggle), shape = RoundedCornerShape(24.dp)) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(if (expanded) Icons.Rounded.ExpandMore else Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = ProfileScreenAccent)
            Column(Modifier.weight(1f)) {
                Text(year.toString(), style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.today_history_year_counts, count, photoCount, videoCount), style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.56f))
            }
            Text(stringResource(if (expanded) R.string.today_history_collapse else R.string.today_history_expand), style = MaterialTheme.typography.labelLarge, color = ProfileScreenAccent)
        }
    }
}


@Composable
private fun TodayMemoryGridRow(
    row: List<TodayMemoryItem>,
    columns: Int,
    onClick: (TodayMemoryItem) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        row.forEach { item ->
            TodayMemoryTile(
                item = item,
                onClick = { onClick(item) },
                modifier = Modifier.weight(1f),
            )
        }
        repeat(columns - row.size) { Spacer(Modifier.weight(1f).height(0.dp)) }
    }
}

@Composable
private fun TodayMemoryTile(
    item: TodayMemoryItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val imageModel = remember(item.stableId) {
        todayMemoryImageRequest(context, item, "today_tile", 560, 760)
    }
    Box(
        modifier = modifier
            .aspectRatio(0.76f)
            .morphAnchor("memory:" + item.stableId, 20.dp, image = item.uri)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
    ) {
        AsyncImage(
            model = imageModel,
            contentDescription = item.displayName,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.22f), Color.Transparent, Color.Black.copy(alpha = 0.42f)))))
        Surface(
            modifier = Modifier.align(Alignment.TopStart).padding(6.dp),
            shape = RoundedCornerShape(999.dp),
            color = Color.Black.copy(alpha = 0.46f),
            contentColor = Color.White,
        ) {
            Text(formatTodayMemoryDateShort(item.dateTaken), modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp), style = MaterialTheme.typography.labelSmall)
        }
        Icon(
            if (item.isVideo) Icons.Rounded.Movie else Icons.Rounded.Photo,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(6.dp)
                .background(Color.Black.copy(alpha = 0.42f), CircleShape)
                .padding(4.dp)
                .size(16.dp),
        )
        if (item.status != ProcessingStatus.UNPROCESSED) {
            Surface(
                modifier = Modifier.align(Alignment.BottomStart).padding(6.dp),
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.88f),
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) {
                Text(localizedTodayStatus(item.status), modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun TodayMemoryPrefetch(memories: List<TodayMemoryItem>) {
    val context = LocalContext.current
    val imagePolicy = remember { imagePrefetchPolicy(context.isLowRamDevice()) }
    LaunchedEffect(memories) {
        memories
            .take(imagePolicy.initialGridCount)
            .chunked(12)
            .forEach { chunk ->
                chunk.forEach { item ->
                    context.imageLoader.executeIfNotCached(todayMemoryImageRequest(context, item, "today_tile", 560, 760))
                }
                delay(45)
            }
    }
}

@Composable
private fun TodayMemoryRow(item: TodayMemoryItem, onClick: () -> Unit) {
    GlassSurface(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick), shape = RoundedCornerShape(24.dp), tonalAlpha = 0.62f) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(76.dp).clip(RoundedCornerShape(18.dp))) {
                AsyncImage(
                    model = todayMemoryImageRequest(LocalContext.current, item, "today_row", 320, 320),
                    contentDescription = item.displayName,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
                Icon(
                    if (item.isVideo) Icons.Rounded.Movie else Icons.Rounded.Photo,
                    contentDescription = null,
                    tint = androidx.compose.ui.graphics.Color.White,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp).background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.46f), CircleShape).padding(4.dp).size(16.dp),
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(item.displayName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(formatTodayMemoryDate(item.dateTaken) + " · " + item.folderName + " · " + formatSize(item.size), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                TodayStatusPill(item.status, item.isVideo)
            }
        }
    }
}

private fun todayMemoryImageRequest(
    context: android.content.Context,
    item: TodayMemoryItem,
    suffix: String,
    width: Int,
    height: Int,
) = mediaImageRequest(
    context = context,
    uri = todayMemoryContentUri(item),
    cacheKey = "today:" + item.stableId + ":" + item.mediaStoreId + ":" + suffix,
    width = width,
    height = height,
)

private fun todayMemoryContentUri(item: TodayMemoryItem): Uri {
    if (item.mediaStoreId <= 0L) return Uri.parse(item.uri)
    val baseUri = if (item.isVideo) {
        MediaStore.Video.Media.EXTERNAL_CONTENT_URI
    } else {
        MediaStore.Images.Media.EXTERNAL_CONTENT_URI
    }
    return ContentUris.withAppendedId(baseUri, item.mediaStoreId)
}

@Composable
private fun TodayStatusPill(status: String, isVideo: Boolean) {
    val readable = localizedTodayStatus(status)
    val icon = when (status) {
        ProcessingStatus.KEPT -> Icons.Rounded.CheckCircle
        ProcessingStatus.FAVORITED -> Icons.Rounded.Favorite
        else -> if (isVideo) Icons.Rounded.Movie else Icons.Rounded.Photo
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary)
        Text(readable, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
    }
}

private fun yearOf(timeMillis: Long): Int = Calendar.getInstance().apply { timeInMillis = timeMillis }.get(Calendar.YEAR)
private fun formatTodayMemoryDate(timeMillis: Long): String = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(timeMillis))
private fun formatTodayMemoryDateShort(timeMillis: Long): String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timeMillis))
@Composable
private fun localizedTodayStatus(status: String): String = when (status) {
    ProcessingStatus.KEPT -> stringResource(R.string.status_kept)
    ProcessingStatus.FAVORITED -> stringResource(R.string.status_favorited)
    ProcessingStatus.UNPROCESSED -> stringResource(R.string.status_unprocessed)
    else -> status
}

@Composable
fun AnnualReportScreen(
    viewModel: KanlemeViewModel,
    currentYear: Int = remember { Calendar.getInstance().get(Calendar.YEAR) },
    onBack: () -> Unit,
) {
    val report by viewModel.annualReport.collectAsStateWithLifecycle()
    var selectedYear by rememberSaveable { mutableStateOf(currentYear) }
    var yearMenuExpanded by remember { mutableStateOf(false) }
    val availableYears = remember(currentYear) { (currentYear downTo (currentYear - 5)).toList() }
    LaunchedEffect(selectedYear) { viewModel.buildAnnualReport(selectedYear) }
    Column(Modifier.fillMaxSize().padding(top = 36.dp)) {
        ScreenHeader(stringResource(R.string.annual_report_screen_title), stringResource(R.string.annual_report_screen_subtitle), onBack)
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(stringResource(R.string.annual_report_year_label), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Box {
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { yearMenuExpanded = true },
                    color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(stringResource(R.string.annual_report_year, selectedYear), style = MaterialTheme.typography.labelLarge)
                        Icon(Icons.Rounded.ExpandMore, contentDescription = null)
                    }
                }
                DropdownMenu(expanded = yearMenuExpanded, onDismissRequest = { yearMenuExpanded = false }) {
                    availableYears.forEach { year ->
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.annual_report_year, year)) },
                            onClick = {
                                selectedYear = year
                                yearMenuExpanded = false
                            },
                        )
                    }
                }
            }
        }
        val r = report
        if (r == null) {
            EmptyState(
                stringResource(R.string.annual_report_generating_title),
                stringResource(R.string.annual_report_generating_body, selectedYear),
                stringResource(R.string.annual_report_refresh),
                { viewModel.buildAnnualReport(selectedYear) },
                modifier = Modifier.padding(18.dp),
            )
        } else {
            LazyColumn(contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                item {
                    GlassSurface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(30.dp), tonalAlpha = 0.74f) {
                        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            Icon(Icons.Rounded.AutoGraph, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(42.dp))
                            Text(stringResource(R.string.annual_report_title, r.year), style = MaterialTheme.typography.headlineMedium)
                            Text(r.styleTitle, style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary)
                            Text(r.styleDescription, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        MetricPill(stringResource(R.string.annual_report_photos), r.photoCount.toString(), Modifier.weight(1f))
                        MetricPill(stringResource(R.string.annual_report_videos), r.videoCount.toString(), Modifier.weight(1f))
                        MetricPill(stringResource(R.string.annual_report_processed), r.clearedCount.toString(), Modifier.weight(1f))
                    }
                }
                item {
                    GlassSurface(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            ReportLine(Icons.Rounded.AutoGraph, stringResource(R.string.annual_report_actions), r.actionCount.toString())
                            ReportLine(Icons.Rounded.Favorite, stringResource(R.string.annual_report_favorites), r.favoriteCount.toString())
                            ReportLine(Icons.Rounded.Delete, stringResource(R.string.annual_report_deleted), r.deletedCount.toString())
                            ReportLine(Icons.Rounded.CheckCircle, stringResource(R.string.annual_report_restored), r.restoredCount.toString())
                            ReportLine(Icons.Rounded.Storage, stringResource(R.string.annual_report_space_freed), formatSize(r.freedBytes))
                            ReportLine(Icons.Rounded.Folder, stringResource(R.string.annual_report_top_folder), r.topFolder)
                        }
                    }
                }
                item {
                    GlassSurface(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(stringResource(R.string.annual_report_monthly_trend), style = MaterialTheme.typography.titleMedium)
                            val maxMonthly = r.monthlyClearedCounts.maxOrNull()?.coerceAtLeast(1) ?: 1
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(
                                    r.monthlyClearedCounts.mapIndexed { index, count -> index to count },
                                    key = { it.first },
                                ) { (index, count) ->
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(20.dp)
                                                .height((18f + (count.toFloat() / maxMonthly * 72f)).dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(MaterialTheme.colorScheme.primary.copy(alpha = if (count == 0) 0.16f else 0.82f)),
                                        )
                                        Text(stringResource(R.string.annual_report_month, index + 1), style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportLine(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
fun AchievementsScreen(viewModel: KanlemeViewModel, onBack: () -> Unit) {
    val achievements by viewModel.achievements.collectAsStateWithLifecycle()
    var selectedFilter by remember { mutableStateOf(ACHIEVEMENT_FILTER_ALL) }
    LaunchedEffect(Unit) { viewModel.loadAchievements() }
    val unlocked = achievements.count { it.unlocked }
    val totalXp = achievements.filter { it.unlocked }.sumOf { it.xp }
    val completion = if (achievements.isEmpty()) 0f else unlocked.toFloat() / achievements.size.toFloat()
    val filters = listOf(
        ACHIEVEMENT_FILTER_ALL to stringResource(R.string.achievement_filter_all),
        ACHIEVEMENT_FILTER_UNLOCKED to stringResource(R.string.achievement_filter_unlocked),
        ACHIEVEMENT_FILTER_INCOMPLETE to stringResource(R.string.achievement_filter_incomplete),
    ) + remember(achievements) { achievements.map { it.category }.distinct().map { it to it } }
    val visibleAchievements = remember(achievements, selectedFilter) {
        when (selectedFilter) {
            ACHIEVEMENT_FILTER_UNLOCKED -> achievements.filter { it.unlocked }
            ACHIEVEMENT_FILTER_INCOMPLETE -> achievements.filterNot { it.unlocked }
            ACHIEVEMENT_FILTER_ALL -> achievements
            else -> achievements.filter { it.category == selectedFilter }
        }.sortedWith(compareByDescending<AchievementUi> { it.unlocked }.thenByDescending { it.progress }.thenBy { it.target })
    }

    Column(Modifier.fillMaxSize().padding(top = 36.dp)) {
        ScreenHeader(stringResource(R.string.achievements_screen_title), stringResource(R.string.achievements_screen_subtitle), onBack)
        LazyColumn(contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                AchievementHeroCard(
                    unlocked = unlocked,
                    total = achievements.size,
                    totalXp = totalXp,
                    completion = completion,
                )
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filters, key = { it.first }) { filter ->
                        AchievementFilterChip(
                            label = filter.second,
                            selected = filter.first == selectedFilter,
                            onClick = { selectedFilter = filter.first },
                        )
                    }
                }
            }
            items(visibleAchievements, key = { it.id }) { achievement ->
                AchievementRow(achievement)
            }
        }
    }
}

@Composable
private fun AchievementHeroCard(
    unlocked: Int,
    total: Int,
    totalXp: Int,
    completion: Float,
) {
    GlassSurface(modifier = Modifier.fillMaxWidth(), tonalAlpha = 0.78f) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(
                    Modifier
                        .size(62.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.achievements_hero_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.achievements_hero_summary, unlocked, total, totalXp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text("${(completion * 100).toInt()}%", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
            LinearProgressIndicator(
                progress = { completion.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(8.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricPill(stringResource(R.string.achievements_unlocked), unlocked.toString(), modifier = Modifier.weight(1f))
                MetricPill(stringResource(R.string.achievements_incomplete), (total - unlocked).coerceAtLeast(0).toString(), modifier = Modifier.weight(1f))
                MetricPill(stringResource(R.string.achievements_total_xp), totalXp.toString(), modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun AchievementFilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.54f))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun AchievementRow(item: AchievementUi) {
    val alpha = if (item.unlocked) 0.84f else 0.52f
    GlassSurface(modifier = Modifier.fillMaxWidth(), tonalAlpha = alpha) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(
                Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = if (item.unlocked) 0.24f else 0.08f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(achievementIcon(item.iconKey, item.unlocked), contentDescription = null, tint = if (item.unlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(item.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${item.category} · ${item.rarity} · ${item.xp} XP", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    Text(
                        if (item.unlocked) stringResource(R.string.achievement_status_unlocked)
                        else stringResource(R.string.achievement_status_remaining, item.remaining),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (item.unlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(item.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                LinearProgressIndicator(
                    progress = { item.progress },
                    modifier = Modifier.fillMaxWidth().height(7.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
                Text("${item.current.coerceAtMost(item.target)}/${item.target}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private fun achievementIcon(key: String, unlocked: Boolean): ImageVector = when {
    !unlocked -> Icons.Rounded.EmojiEvents
    key == "favorite" -> Icons.Rounded.Favorite
    key == "delete" -> Icons.Rounded.Delete
    key == "storage" -> Icons.Rounded.Storage
    key == "streak" -> Icons.Rounded.CalendarToday
    key == "undo" -> Icons.Rounded.CheckCircle
    else -> Icons.Rounded.EmojiEvents
}

private const val ACHIEVEMENT_FILTER_ALL = "__all__"
private const val ACHIEVEMENT_FILTER_UNLOCKED = "__unlocked__"
private const val ACHIEVEMENT_FILTER_INCOMPLETE = "__incomplete__"
