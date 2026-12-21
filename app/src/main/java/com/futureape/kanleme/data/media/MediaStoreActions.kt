package com.futureape.kanleme.data.media

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import com.futureape.kanleme.R
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import java.util.UUID

sealed interface MediaOperationResult {
    data object Success : MediaOperationResult
    data class Failed(val reason: String) : MediaOperationResult
}

@Singleton
class MediaStoreActions @Inject constructor(
    private val resolver: ContentResolver,
    @ApplicationContext private val context: Context,
) {
    fun createWriteAuthorizationRequest(mediaUris: Collection<String>): MediaAuthorizationResult =
        createAuthorizationRequest(MediaOperationKind.WRITE, mediaUris) { uris ->
            MediaStore.createWriteRequest(resolver, uris)
        }

    fun createTrashAuthorizationRequest(
        mediaUris: Collection<String>,
        isTrashed: Boolean,
    ): MediaAuthorizationResult = createAuthorizationRequest(
        kind = if (isTrashed) MediaOperationKind.TRASH else MediaOperationKind.RESTORE,
        mediaUris = mediaUris,
    ) { uris ->
        MediaStore.createTrashRequest(resolver, uris, isTrashed)
    }

    fun createDeleteAuthorizationRequest(mediaUris: Collection<String>): MediaAuthorizationResult {
        if (mediaUris.size > 2_000 || mediaUris.any { MediaAddress.parse(it) == null }) {
            return MediaAuthorizationResult.Failed(context.getString(R.string.media_error_invalid_uri))
        }
        return createAuthorizationRequest(MediaOperationKind.PERMANENT_DELETE, mediaUris) { uris ->
            MediaStore.createDeleteRequest(resolver, uris)
        }
    }

    fun moveMediaToFolder(mediaUri: String, targetRelativePath: String): MediaOperationResult {
        val normalizedPath = normalizeRelativePath(targetRelativePath)
        val uri = runCatching { Uri.parse(mediaUri) }.getOrNull()
            ?: return MediaOperationResult.Failed(context.getString(R.string.media_error_invalid_uri))
        if (!isValidMediaStoreUri(uri)) {
            return MediaOperationResult.Failed(context.getString(R.string.media_error_invalid_uri))
        }

        return try {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.RELATIVE_PATH, normalizedPath)
            }
            val rows = resolver.update(uri, values, null, null)
            if (rows > 0) {
                MediaOperationResult.Success
            } else {
                MediaOperationResult.Failed(context.getString(R.string.media_error_move_no_rows))
            }
        } catch (security: SecurityException) {
            MediaOperationResult.Failed(context.getString(R.string.media_error_move_security))
        } catch (throwable: Throwable) {
            MediaOperationResult.Failed(throwable.message ?: context.getString(R.string.media_error_move_folder_failed))
        }
    }

    private fun createAuthorizationRequest(
        kind: MediaOperationKind,
        mediaUris: Collection<String>,
        createPendingIntent: (List<Uri>) -> android.app.PendingIntent,
    ): MediaAuthorizationResult = MediaAuthorizationRequestBuilder.build(
        kind = kind,
        mediaUris = mediaUris,
        failureReason = context.getString(R.string.media_error_authorization_failed),
        operationId = UUID.randomUUID().toString(),
        createPendingIntent = createPendingIntent,
    )

    companion object {
        internal fun isValidMediaStoreUri(uri: Uri): Boolean =
            MediaAddress.parse(uri.toString()) != null

        fun normalizeRelativePath(path: String): String {
            val clean = path.trim().replace('\\', '/').trim('/')
            return when {
                clean.isBlank() -> "Pictures/Kanleme/"
                clean.endsWith("/") -> clean
                else -> "$clean/"
            }
        }

        fun folderNameOf(relativePath: String): String =
            normalizeRelativePath(relativePath).trimEnd('/').substringAfterLast('/').ifBlank { "Kanleme" }
    }
}
