package com.futureape.kanleme.ui.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.request.ImageRequest
import com.futureape.kanleme.R
import com.futureape.kanleme.data.local.PhotoEntity
import com.futureape.kanleme.data.settings.normalizeFolderRule
import com.futureape.kanleme.ui.util.photoCompatibilityRequest
import com.futureape.kanleme.ui.util.photoThumbnailImageRequest
import java.io.FileNotFoundException

internal val PhotoEntity.exclusionPath: String
    get() = normalizeFolderRule(folderPath.ifBlank { relativePath.orEmpty() })

@Composable
internal fun ExcludePhotoFolderDialog(photo: PhotoEntity, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    val path = photo.exclusionPath
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Block, null) },
        title = { Text(stringResource(R.string.photo_exclude_folder)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(path, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.photo_exclude_body))
            }
        },
        confirmButton = {
            TextButton(enabled = path.isNotEmpty(), onClick = { onConfirm(path) }) {
                Text(stringResource(R.string.photo_exclude_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.organizer_cancel)) }
        },
    )
}

private enum class DecodeStep { ORIGINAL, COMPATIBLE, THUMBNAIL }

internal class PhotoLoad(private val photo: PhotoEntity) {
    private var step by mutableStateOf(DecodeStep.ORIGINAL)
    var thumbnailOnly by mutableStateOf(false)
        private set
    @get:StringRes
    var failure by mutableStateOf<Int?>(null)
        private set
    private var reason = R.string.photo_unsupported

    @Composable
    fun request(original: ImageRequest): ImageRequest {
        val context = LocalContext.current
        return when (step) {
            DecodeStep.ORIGINAL -> original
            DecodeStep.COMPATIBLE -> remember(context, photo) { photoCompatibilityRequest(context, photo) }
            DecodeStep.THUMBNAIL -> remember(context, photo) { photoThumbnailImageRequest(context, photo) }
        }
    }

    fun succeeded() {
        thumbnailOnly = step == DecodeStep.THUMBNAIL
    }

    fun failed(error: Throwable) {
        if (failure != null) return
        val causes = generateSequence(error) { it.cause }.take(8).toList()
        when {
            causes.any { it is SecurityException } -> failure = R.string.photo_access_denied
            step == DecodeStep.THUMBNAIL -> failure = reason
            causes.any { it is FileNotFoundException } -> {
                reason = R.string.photo_source_missing
                step = DecodeStep.THUMBNAIL
            }
            step == DecodeStep.ORIGINAL -> step = DecodeStep.COMPATIBLE
            else -> step = DecodeStep.THUMBNAIL
        }
    }
}

@Composable
internal fun rememberPhotoLoad(photo: PhotoEntity, attempt: Int = 0) =
    remember(photo.uri, photo.updatedAt, photo.dateModified, photo.size, attempt) { PhotoLoad(photo) }

@Composable
internal fun PhotoLoadNotice(load: PhotoLoad, photo: PhotoEntity, tapForDetails: Boolean) {
    val failure = load.failure
    if (failure != null) {
        BoxWithConstraints(
            Modifier.fillMaxSize().background(Color(0xFF191D23)).padding(12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(R.string.viewer_photo_unavailable), color = Color.White,
                    style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center,
                )
                Text(photo.displayName, color = Color.White, style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                if (this@BoxWithConstraints.maxHeight > 164.dp) {
                    Text(photo.exclusionPath.ifEmpty { stringResource(R.string.photo_unknown_path) },
                        color = Color.White.copy(alpha = 0.70f), style = MaterialTheme.typography.bodySmall,
                        maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                    Text(stringResource(failure), color = Color.White.copy(alpha = 0.70f),
                        style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                }
                if (tapForDetails) {
                    Text(stringResource(R.string.photo_tap_details), color = Color(0xFFAFC5FF),
                        style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    } else if (load.thumbnailOnly) {
        Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.BottomCenter) { ThumbnailNotice() }
    }
}

@Composable
internal fun ThumbnailNotice() {
    Text(
        stringResource(R.string.photo_thumbnail_only),
        Modifier.widthIn(max = 340.dp).background(Color.Black.copy(alpha = 0.68f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 7.dp),
        color = Color.White, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center,
    )
}
