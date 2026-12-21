package com.futureape.kanleme.ui.util

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import com.futureape.kanleme.data.local.PhotoEntity
import com.futureape.kanleme.data.media.MediaAddress
import com.futureape.kanleme.data.media.MediaStoreScanner
import com.futureape.kanleme.data.media.mediaIdentity

/** Resolve catalog entries on an IO thread before reading or launching the original. */
internal fun resolveOriginalPhotoUri(context: Context, photo: PhotoEntity): Uri? {
    val uri = photoContentUri(photo)
    if (uri.scheme != ContentResolver.SCHEME_CONTENT || uri.authority.isNullOrBlank()) return null
    if (uri.authority != MediaStore.AUTHORITY) return uri
    val address = MediaAddress.parse(uri.toString()) ?: return null
    if (address.collection != "images") return null

    val scanner = MediaStoreScanner(context.contentResolver, context.applicationContext)
    val live = runCatching { scanner.readLiveMedia(uri.toString()) }.getOrNull() ?: return null
    val expected = photo.mediaIdentity.copy(uri = uri.toString())
    val matchesMetadata = photo.displayName.isNotBlank() && photo.displayName == live.displayName &&
        photo.size > 0 && photo.size == live.sizeBytes
    val hasCatalogIdentity = expected.dateAdded > 0L || expected.generationAdded != null || expected.epoch != null
    val matchesOriginal = if (hasCatalogIdentity) {
        expected.verifies(live.identity, matchesMetadata)
    } else {
        expected.matchesCatalogRow(live.identity) && matchesMetadata
    }
    return if (matchesOriginal) Uri.parse(live.identity.uri) else null
}
