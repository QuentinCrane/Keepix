package com.futureape.kanleme.ui.screens

import com.futureape.kanleme.ui.components.MorphOverlay

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DisplayMode
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.futureape.kanleme.data.repository.SwipeAction
import com.futureape.kanleme.data.repository.PhotoDateRange
import com.futureape.kanleme.data.settings.ThemeMode
import com.futureape.kanleme.R
import com.futureape.kanleme.ui.navigation.DarkSystemBars
import com.futureape.kanleme.ui.theme.KanlemeTheme
import com.futureape.kanleme.ui.util.formatSize
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Calendar
import java.util.Locale

@Composable
fun OrganizerProgressPill(
    progressPercent: Int,
    remainingCount: Int,
    remainingLabel: String,
    releasableBytes: Long,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    progressLabel: String? = null,
) {
    val percent = progressPercent.coerceIn(0, 100)
    val progressDescription = stringResource(
        R.string.a11y_cleanup_progress,
        percent,
        remainingCount,
        remainingLabel,
        formatSize(releasableBytes),
    )
    Surface(
        modifier = modifier.semantics {
            contentDescription = progressDescription
            progressBarRangeInfo = ProgressBarRangeInfo(percent / 100f, 0f..1f)
        },
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.10f)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(999.dp)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(percent / 100f)
                    .height(44.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.88f)),
            )
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = if (compact) 10.dp else 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (compact) Arrangement.Center else Arrangement.SpaceBetween,
            ) {
                Text(
                    (progressLabel?.let { it + " " } ?: "") + percent + "%",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.primary,
                )
                if (!compact) {
                    Text(
                        stringResource(R.string.organizer_progress_summary, remainingCount, remainingLabel, formatSize(releasableBytes)),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OrganizerDatePickerAnimatedOverlay(
    visible: Boolean,
    title: String,
    currentMode: String,
    onApply: (String) -> Unit,
    onDismiss: () -> Unit,
    allowCustomRange: Boolean = false,
) {
    KanlemeTheme(themeMode = ThemeMode.DARK) {
        MorphOverlay(
            visible = visible,
            modifier = Modifier.fillMaxSize(),
            background = MaterialTheme.colorScheme.background,
            onDismiss = onDismiss,
        ) {
            DarkSystemBars()
            OrganizerDatePickerOverlay(
                title = title,
                currentMode = currentMode,
                onApply = onApply,
                onDismiss = onDismiss,
                allowCustomRange = allowCustomRange,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OrganizerDatePickerOverlay(
    title: String,
    currentMode: String,
    onApply: (String) -> Unit,
    onDismiss: () -> Unit,
    allowCustomRange: Boolean = false,
) {
    val now = remember { Calendar.getInstance() }
    val currentYear = remember { now.get(Calendar.YEAR) }
    val existingRange = remember(currentMode) { PhotoDateRange.fromDateMode(currentMode) }
    val initialYear = existingRange?.start?.year ?: parseYear(currentMode) ?: currentYear
    val lastYear = maxOf(currentYear, initialYear, existingRange?.endInclusive?.year ?: currentYear)
    val firstYear = if (allowCustomRange) PhotoDateRange.MIN_YEAR else minOf(currentYear - 14, initialYear)
    var selectedYear by rememberSaveable(currentMode) { mutableIntStateOf(initialYear.coerceIn(firstYear, lastYear)) }
    var selectedMonths by rememberSaveable(currentMode) { mutableStateOf(parseMonths(currentMode)) }
    val years = remember(firstYear, lastYear) { (lastYear downTo firstYear).toList() }
    val yearGridState = rememberLazyGridState(initialFirstVisibleItemIndex = ((lastYear - selectedYear) / 4) * 4)
    val months = remember { (1..12).toList() }
    var showCustomRange by rememberSaveable { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
            val split = maxWidth >= 740.dp && maxWidth >= maxHeight
            val yearHeight = (maxHeight * 0.33f).coerceIn(108.dp, 246.dp)
            Column(
                Modifier.widthIn(max = if (split) 1040.dp else 720.dp).fillMaxSize()
                    .padding(horizontal = 18.dp, vertical = 8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.a11y_back))
                    }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
                        Text(
                            organizerDateModeLabel(currentMode),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    TextButton(onClick = { onApply("all"); onDismiss() }) {
                        Text(stringResource(R.string.photo_filter_all))
                    }
                }
                val yearPicker: @Composable (Modifier) -> Unit = { modifier ->
                    Column(modifier) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                stringResource(R.string.organizer_select_year),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            if (allowCustomRange) {
                                TextButton(onClick = { showCustomRange = true }) {
                                    Text(stringResource(R.string.organizer_date_range))
                                }
                            }
                        }
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(4),
                            state = yearGridState,
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(years) { year ->
                                val selected = year == selectedYear
                                Surface(
                                    modifier = Modifier.combinedClickable(
                                        onClick = { selectedYear = year },
                                        onLongClick = {
                                            selectedYear = year
                                            val monthsInYear = (1..12).map { monthToken(year, it) }
                                            if (selectedMonths.any { it in monthsInYear }) {
                                                selectedMonths = selectedMonths - monthsInYear.toSet()
                                            } else {
                                                selectedMonths = selectedMonths + monthsInYear
                                            }
                                        },
                                    ),
                                    shape = RoundedCornerShape(18.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.26f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.10f)),
                                ) {
                                    Box(Modifier.fillMaxWidth().height(48.dp), contentAlignment = Alignment.Center) {
                                        Text(year.toString(), fontWeight = if (selected) FontWeight.Black else FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                }
                val monthPicker: @Composable (Modifier) -> Unit = { modifier ->
                    Column(modifier) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text(
                                    stringResource(R.string.organizer_date_year, selectedYear),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Black,
                                )
                                Text(
                                    if (selectedMonths.isEmpty()) {
                                        stringResource(R.string.organizer_month_selection_hint)
                                    } else {
                                        stringResource(R.string.organizer_selected_months, selectedMonths.size)
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(onClick = { onApply("y:" + selectedYear); onDismiss() }) {
                                Text(stringResource(R.string.organizer_full_year))
                            }
                        }

                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(months) { month ->
                                val token = monthToken(selectedYear, month)
                                val selected = token in selectedMonths
                                Surface(
                                    modifier = Modifier.combinedClickable(
                                        onClick = {
                                            if (selectedMonths.isEmpty()) {
                                                onApply("ym:" + token)
                                                onDismiss()
                                            } else if (selected) {
                                                selectedMonths = selectedMonths - token
                                            } else {
                                                selectedMonths = selectedMonths + token
                                            }
                                        },
                                        onLongClick = {
                                            selectedMonths = if (selected) selectedMonths - token else selectedMonths + token
                                        },
                                    ),
                                    shape = RoundedCornerShape(22.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.30f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.10f)),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(70.dp)
                                            .padding(horizontal = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            stringResource(R.string.organizer_month_label, month),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        if (selected) {
                                            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary) {
                                                Icon(
                                                    Icons.Rounded.Check,
                                                    contentDescription = null,
                                                    modifier = Modifier.padding(4.dp),
                                                    tint = MaterialTheme.colorScheme.onPrimary,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (split) {
                    Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        yearPicker(Modifier.weight(1f))
                        monthPicker(Modifier.weight(1.15f))
                    }
                } else {
                    yearPicker(Modifier.height(yearHeight))
                    monthPicker(Modifier.weight(1f))
                }
                Button(
                    onClick = {
                        val sorted = selectedMonths.distinct().sorted()
                        if (sorted.isNotEmpty()) onApply("multiym:" + sorted.joinToString(",")) else onApply("all")
                        onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp, bottom = 12.dp),
                    enabled = selectedMonths.isNotEmpty(),
                ) {
                    Text(stringResource(R.string.organizer_confirm_months))
                }
            }
        }
    }
    if (showCustomRange && allowCustomRange) {
        OrganizerPhotoDateRangeDialog(
            existingRange = existingRange,
            selectedYear = selectedYear,
            lastYear = lastYear,
            onDismiss = { showCustomRange = false },
            onConfirm = { range ->
                showCustomRange = false
                onApply(range.toDateMode())
                onDismiss()
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OrganizerPhotoDateRangeDialog(
    existingRange: PhotoDateRange?,
    selectedYear: Int,
    lastYear: Int,
    onDismiss: () -> Unit,
    onConfirm: (PhotoDateRange) -> Unit,
) {
    fun LocalDate.utcMillis() = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    fun Long.utcDate() = Instant.ofEpochMilli(this).atOffset(ZoneOffset.UTC).toLocalDate()

    val state = rememberDateRangePickerState(
        initialSelectedStartDateMillis = existingRange?.start?.utcMillis(),
        initialSelectedEndDateMillis = existingRange?.endInclusive?.utcMillis(),
        initialDisplayedMonthMillis = (existingRange?.start ?: LocalDate.of(selectedYear, 1, 1)).utcMillis(),
        yearRange = PhotoDateRange.MIN_YEAR..lastYear,
        initialDisplayMode = DisplayMode.Input,
    )
    val start = state.selectedStartDateMillis?.utcDate()
    val end = state.selectedEndDateMillis?.utcDate()
    val colors = DatePickerDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        colors = colors,
        tonalElevation = 0.dp,
        confirmButton = {
            TextButton(
                enabled = start != null && end != null && start <= end,
                onClick = { if (start != null && end != null) onConfirm(PhotoDateRange(start, end)) },
            ) { Text(stringResource(R.string.organizer_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.organizer_cancel)) }
        },
    ) {
        DateRangePicker(
            state = state,
            colors = colors,
            title = {
                Text(
                    stringResource(R.string.organizer_date_range),
                    modifier = Modifier.padding(start = 24.dp, top = 16.dp, end = 24.dp),
                    style = MaterialTheme.typography.titleMedium,
                )
            },
            modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OrganizerFolderPickerOverlay(
    visible: Boolean = true,
    title: String,
    folders: List<String>,
    onArchive: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var pendingFolder by remember { mutableStateOf<String?>(null) }
    val folderItems = remember(folders) {
        folders
            .filter { it.isNotBlank() }
            .distinct()
            .sortedBy { it.lowercase(Locale.getDefault()) }
    }
    LaunchedEffect(visible) {
        if (!visible) pendingFolder = null
    }

    MorphOverlay(
        visible = visible,
        background = MaterialTheme.colorScheme.background,
        onDismiss = onDismiss,
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onBackground,
        ) {
            Column(
                modifier = Modifier
                    .wrapContentWidth(Alignment.CenterHorizontally)
                    .widthIn(max = 760.dp)
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .padding(horizontal = 18.dp, vertical = 8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.a11y_close))
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
                        Text(
                            stringResource(R.string.organizer_folder_description),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(48.dp))
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(folderItems) { path ->
                        val label = folderLabel(path, stringResource(R.string.organizer_album_fallback))
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .combinedClickable(onClick = { pendingFolder = path }),
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.10f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                                    Icon(
                                        Icons.Rounded.Folder,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(9.dp),
                                    )
                                }
                                Column(Modifier.weight(1f)) {
                                    Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(path, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val target = pendingFolder
    if (target != null) {
        AlertDialog(
            onDismissRequest = { pendingFolder = null },
            icon = { Icon(Icons.Rounded.Schedule, contentDescription = null) },
            title = { Text(stringResource(R.string.organizer_archive_confirm_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.organizer_archive_confirm_text,
                        folderLabel(target, stringResource(R.string.organizer_album_fallback)),
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingFolder = null
                    onArchive(target)
                    onDismiss()
                }) {
                    Text(stringResource(R.string.organizer_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingFolder = null }) {
                    Text(stringResource(R.string.organizer_cancel))
                }
            },
        )
    }
}

fun folderLabel(path: String, fallback: String): String =
    path.trim('/').substringAfterLast('/').ifBlank { fallback }

@Composable
fun organizerDateModeLabel(mode: String): String = when {
    mode == "all" -> stringResource(R.string.organizer_date_all)
    mode == "seven_days" -> stringResource(R.string.organizer_date_recent_days, 7)
    mode == "month" -> stringResource(R.string.organizer_date_month)
    mode == "year" -> stringResource(R.string.organizer_date_year, Calendar.getInstance().get(Calendar.YEAR))
    mode.startsWith(PhotoDateRange.PREFIX) -> PhotoDateRange.fromDateMode(mode)?.let { range ->
        stringResource(R.string.organizer_date_range_value, range.start.toString(), range.endInclusive.toString())
    } ?: stringResource(R.string.organizer_date_all)
    mode.startsWith("y:") -> mode.removePrefix("y:").toIntOrNull()?.let { stringResource(R.string.organizer_date_year, it) } ?: mode.removePrefix("y:")
    mode.startsWith("ym:") -> {
        val parts = mode.removePrefix("ym:").split("-")
        val year = parts.getOrNull(0).orEmpty().toIntOrNull()
        val month = parts.getOrNull(1).orEmpty().toIntOrNull()
        if (year != null && month != null) stringResource(R.string.organizer_date_year_month, year, month) else stringResource(R.string.organizer_date_specified_month)
    }
    mode.startsWith("d:") -> mode.removePrefix("d:").replace("-", "/")
    mode.startsWith("multiym:") -> stringResource(R.string.organizer_date_multi_months, mode.removePrefix("multiym:").split(",").count { it.isNotBlank() })
    mode == "today_history" -> stringResource(R.string.organizer_date_today_history)
    else -> stringResource(R.string.organizer_date_all)
}

fun actionFeedbackColor(action: SwipeAction?, fallback: Color): Color = when (action) {
    SwipeAction.Delete -> Color(0xFFE74C4C)
    SwipeAction.Favorite -> Color(0xFFE6A63E)
    SwipeAction.Keep -> Color(0xFF74A7FF)
    null -> fallback
}

private fun parseYear(mode: String): Int? = when {
    mode.startsWith("y:") -> mode.removePrefix("y:").toIntOrNull()
    mode.startsWith("ym:") -> mode.removePrefix("ym:").substringBefore("-").toIntOrNull()
    mode.startsWith("d:") -> mode.removePrefix("d:").substringBefore("-").toIntOrNull()
    mode.startsWith("multiym:") -> mode.removePrefix("multiym:").substringBefore(",").substringBefore("-").toIntOrNull()
    else -> null
}

private fun parseMonths(mode: String): List<String> = when {
    mode.startsWith("ym:") -> listOf(mode.removePrefix("ym:")).filter { it.matches(Regex("\\d{4}-\\d{2}")) }
    mode.startsWith("multiym:") -> mode.removePrefix("multiym:").split(",").filter { it.matches(Regex("\\d{4}-\\d{2}")) }
    else -> emptyList()
}

private fun monthToken(year: Int, month: Int): String =
    year.toString() + "-" + month.toString().padStart(2, '0')
