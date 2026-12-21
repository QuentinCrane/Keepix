package com.futureape.kanleme.ui.util

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import com.futureape.kanleme.data.local.PhotoEntity
import com.futureape.kanleme.data.media.MediaStoreScanner

internal fun createViewerPhotoFixture(
    context: Context,
    withExif: Boolean = false,
    width: Int = 64,
    height: Int = 80,
    paint: (Bitmap) -> Unit = {},
): PhotoEntity {
    val resolver = context.contentResolver
    val name = "KeepixViewerTest-" + System.nanoTime() + ".jpg"
    val values = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, name)
        put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
        put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/KeepixViewerTest/")
        put(MediaStore.MediaColumns.IS_PENDING, 1)
    }
    val uri = requireNotNull(resolver.insert(MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values))
    try {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        try {
            paint(bitmap)
            requireNotNull(resolver.openOutputStream(uri)).use { check(bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it)) }
        } finally {
            bitmap.recycle()
        }
        if (withExif) {
            requireNotNull(resolver.openFileDescriptor(uri, "rw")).use { descriptor ->
                ExifInterface(descriptor.fileDescriptor).apply {
                    setAttribute(ExifInterface.TAG_MAKE, "Keepix Test Camera")
                    setAttribute(ExifInterface.TAG_MODEL, "Fixture 42")
                    setAttribute(ExifInterface.TAG_LENS_MODEL, "Sample Lens")
                    setAttribute(ExifInterface.TAG_F_NUMBER, "2.8")
                    setAttribute(ExifInterface.TAG_FOCAL_LENGTH, "35/1")
                    setAttribute(ExifInterface.TAG_EXPOSURE_TIME, "0.008")
                    setAttribute(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY, "320")
                    saveAttributes()
                }
            }
        }
        resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        val live = requireNotNull(MediaStoreScanner(resolver, context).readLiveMedia(uri.toString()))
        val id = ContentUris.parseId(uri)
        return PhotoEntity(
            id = id,
            mediaStoreId = id,
            uri = live.identity.uri,
            displayName = live.displayName,
            size = live.sizeBytes,
            dateTaken = live.identity.dateAdded * 1_000,
            dateAdded = live.identity.dateAdded,
            dateModified = live.identity.dateAdded,
            relativePath = live.relativePath,
            folderPath = live.relativePath,
            folderName = "KeepixViewerTest",
            mimeType = "image/jpeg",
            width = width,
            height = height,
            generationAdded = live.identity.generationAdded,
            identityEpoch = live.identity.epoch,
        )
    } catch (error: Throwable) {
        resolver.delete(uri, null, null)
        throw error
    }
}
