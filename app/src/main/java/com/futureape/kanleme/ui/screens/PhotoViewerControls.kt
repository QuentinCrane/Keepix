package com.futureape.kanleme.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.futureape.kanleme.R
import com.futureape.kanleme.data.local.PhotoEntity
import com.futureape.kanleme.data.local.ProcessingStatus
import com.futureape.kanleme.ui.util.PhotoExif
import com.futureape.kanleme.ui.util.formatSize
import com.futureape.kanleme.ui.util.photoMediaKindLabel
import com.futureape.kanleme.ui.util.readPhotoExif
import java.text.DateFormat
import java.util.Date

private val ViewerControlsSurface = Color(0xFF181A1E)
private val ViewerSecondaryText = Color(0xFFB8BDC6)

@Composable
internal fun PhotoViewerHeader(
    photo: PhotoEntity,
    position: Int,
    total: Int,
    actionsEnabled: Boolean,
    onBack: () -> Unit,
    onMove: () -> Unit,
    onExclude: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuOpen by remember(photo.id) { mutableStateOf(false) }
    Row(
        modifier.fillMaxWidth()
            .background(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.78f), 0.75f to Color.Black.copy(alpha = 0.66f), 1f to Color.Transparent))
            .padding(start = 6.dp, top = 6.dp, end = 6.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ViewerBackButton(onBack)
        Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
            Text(
                photo.displayName,
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val subtitle = listOf(viewerDateTime(photo.dateTaken), photo.folderName)
                .filter(String::isNotBlank).joinToString(" · ")
            if (subtitle.isNotBlank()) {
                Text(
                    subtitle, color = ViewerSecondaryText,
                    style = MaterialTheme.typography.labelMedium, maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (total > 1) {
            Text(
                stringResource(R.string.viewer_photo_position, position, total),
                style = MaterialTheme.typography.labelMedium,
                color = ViewerSecondaryText,
                maxLines = 1,
            )
        }
        Box {
            ViewerIconButton(Icons.Rounded.MoreVert, R.string.a11y_more_actions, actionsEnabled) { menuOpen = true }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.viewer_action_move)) },
                    leadingIcon = { Icon(Icons.Rounded.Folder, contentDescription = null) },
                    enabled = actionsEnabled,
                    onClick = {
                        menuOpen = false
                        onMove()
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.photo_exclude_folder)) },
                    leadingIcon = { Icon(Icons.Rounded.Block, contentDescription = null) },
                    enabled = actionsEnabled && photo.exclusionPath.isNotEmpty(),
                    onClick = {
                        menuOpen = false
                        onExclude()
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.viewer_action_pending_delete)) },
                    leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null) },
                    enabled = actionsEnabled,
                    onClick = {
                        menuOpen = false
                        onDelete()
                    },
                )
            }
        }
    }
}

@Composable
internal fun ViewerBackButton(onBack: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onBack, modifier = modifier) {
        Icon(
            Icons.AutoMirrored.Rounded.ArrowBack,
            stringResource(R.string.a11y_back),
            tint = Color.White,
            modifier = Modifier.size(23.dp),
        )
    }
}

@Composable
internal fun PhotoViewerToolbar(
    photo: PhotoEntity,
    enabled: Boolean,
    onFavorite: () -> Unit,
    onShare: () -> Unit,
    onDetails: () -> Unit,
    onGallery: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
        Surface(
            modifier = Modifier.widthIn(max = 468.dp).fillMaxWidth(),
            color = ViewerControlsSurface.copy(alpha = 0.70f),
            contentColor = Color.White,
            shape = RoundedCornerShape(26.dp),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
        ) {
            BoxWithConstraints(Modifier.padding(horizontal = 7.dp, vertical = 5.dp)) {
                val stacked = maxWidth < 314.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
                val actions: @Composable () -> Unit = {
                    val isFavorite = photo.processingStatus == ProcessingStatus.FAVORITED
                    ViewerIconButton(
                        icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        label = if (isFavorite) R.string.viewer_photo_favorited else R.string.viewer_action_favorite,
                        enabled = enabled && !isFavorite,
                        tint = if (isFavorite) Color(0xFFFFA4B3) else Color.White,
                        onClick = onFavorite,
                    )
                    ViewerIconButton(Icons.Rounded.Share, R.string.a11y_share, enabled, onClick = onShare)
                    IconButton(onClick = onDetails, enabled = enabled, modifier = Modifier.width(56.dp).height(48.dp)) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(20.dp))
                            Text(stringResource(R.string.viewer_exif_label), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                    }
                }
                if (stacked) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), content = { actions() })
                        ViewerGalleryButton(enabled, onGallery, Modifier.fillMaxWidth().padding(horizontal = 3.dp))
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        actions()
                        Spacer(Modifier.weight(1f))
                        ViewerGalleryButton(enabled, onGallery, Modifier.padding(end = 3.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ViewerGalleryButton(enabled: Boolean, onGallery: () -> Unit, modifier: Modifier = Modifier) {
    Button(
        onClick = onGallery,
        enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.15f), contentColor = Color.White),
    ) {
        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(
            stringResource(R.string.gallery_chooser_title),
            modifier = Modifier.padding(start = 8.dp),
            maxLines = 1,
        )
    }
}

@Composable
private fun ViewerIconButton(
    icon: ImageVector,
    label: Int,
    enabled: Boolean,
    tint: Color = Color.White,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick, enabled = enabled) {
        Icon(icon, stringResource(label), tint = tint, modifier = Modifier.size(23.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PhotoViewerDetails(photo: PhotoEntity, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val exif by produceState<PhotoExif?>(null, photo, context) {
        value = readPhotoExif(context, photo)
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.align(Alignment.CenterHorizontally).widthIn(max = 596.dp).fillMaxWidth()
                .verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.exif_title), style = MaterialTheme.typography.headlineSmall)
            Text(photo.displayName, style = MaterialTheme.typography.titleMedium)
            HorizontalDivider()
            val fields = listOf(
                R.string.viewer_date_taken to exif?.takenAt.orEmpty(),
                R.string.exif_device to (exif?.camera ?: listOfNotNull(photo.exifMake, photo.exifModel).joinToString(" ")),
                R.string.exif_lens to (exif?.lens ?: photo.exifLensModel.orEmpty()),
                R.string.exif_focal_length to (exif?.focalLength ?: photo.exifFocalLength.orEmpty()),
                R.string.exif_aperture to (exif?.aperture ?: photo.exifAperture.orEmpty()),
                R.string.exif_iso to (exif?.iso ?: photo.exifIso.orEmpty()),
                R.string.exif_shutter to (exif?.shutter ?: photo.exifExposureTime.orEmpty()),
            ).filter { it.second.isNotBlank() }
            if (fields.isNotEmpty()) {
                fields.forEach { (label, value) -> PhotoDetailRow(label, value) }
            } else {
                val status = when {
                    exif == null -> R.string.viewer_exif_loading
                    exif?.readable == true -> R.string.viewer_exif_empty
                    else -> R.string.viewer_exif_unavailable
                }
                Text(stringResource(status), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            HorizontalDivider()
            Text(stringResource(R.string.viewer_photo_details), style = MaterialTheme.typography.titleMedium)
            if (exif?.takenAt == null) PhotoDetailRow(R.string.viewer_date_taken, viewerDateTime(photo.dateTaken))
            PhotoDetailRow(R.string.exif_album, photo.folderName)
            PhotoDetailRow(R.string.exif_type, photoMediaKindLabel(photo))
            if (photo.width > 0 && photo.height > 0) {
                PhotoDetailRow(R.string.exif_dimensions, photo.width.toString() + " × " + photo.height)
            }
            if (photo.size > 0) PhotoDetailRow(R.string.exif_size, formatSize(photo.size))
            PhotoDetailRow(R.string.exif_path, viewerPhotoDisplayPath(photo))
        }
    }
}

@Composable
private fun PhotoDetailRow(label: Int, value: String) {
    if (value.isBlank()) return
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(
            stringResource(label),
            modifier = Modifier.weight(0.30f),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(value, modifier = Modifier.weight(0.70f), style = MaterialTheme.typography.bodyMedium)
    }
}

private fun viewerPhotoDisplayPath(photo: PhotoEntity): String {
    val folder = (photo.relativePath ?: photo.folderPath).replace('\\', '/').trim().trim('/')
    return listOf(folder, photo.displayName).filter(String::isNotBlank).joinToString("/")
}

@Composable
private fun viewerDateTime(timeMillis: Long): String {
    val locale = LocalConfiguration.current.locales[0]
    return remember(timeMillis, locale) {
        if (timeMillis <= 0L) "" else DateFormat
            .getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale).format(Date(timeMillis))
    }
}
