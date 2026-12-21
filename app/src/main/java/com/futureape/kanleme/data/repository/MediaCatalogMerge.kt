package com.futureape.kanleme.data.repository

import com.futureape.kanleme.data.local.PhotoEntity
import com.futureape.kanleme.data.local.VideoEntity
import com.futureape.kanleme.data.media.MediaAddress
import java.util.Locale

/** MediaStore supplies metadata. The latest Room row owns all committed cleanup state. */
internal fun PhotoEntity.mergeCatalogMetadata(
    incoming: PhotoEntity,
    scannedFrom: Long,
    incremental: Boolean,
): PhotoEntity {
    val sameFileContent = dateModified == incoming.dateModified && size == incoming.size
    val keepCompanion = incremental && incoming.motionVideoUri == null && isSeparateVideo &&
        folderPath == incoming.folderPath && displayName == incoming.displayName
    val metadata = if (updatedAt <= scannedFrom) copy(
        stableMediaKey = incoming.stableMediaKey,
        displayName = incoming.displayName,
        size = incoming.size,
        dateTaken = incoming.dateTaken,
        dateAdded = incoming.dateAdded.takeIf { it > 0L } ?: dateAdded,
        dateModified = incoming.dateModified,
        relativePath = incoming.relativePath,
        folderPath = incoming.folderPath,
        folderName = incoming.folderName,
        mimeType = incoming.mimeType,
        width = incoming.width,
        height = incoming.height,
        exifOrientation = incoming.exifOrientation,
        isScreenshot = incoming.isScreenshot,
        isSelfie = incoming.isSelfie,
        isMotionPhoto = incoming.isMotionPhoto || keepCompanion,
        motionVideoUri = if (keepCompanion) motionVideoUri else incoming.motionVideoUri,
        motionVideoOffset = if (sameFileContent) motionVideoOffset else incoming.motionVideoOffset,
        motionVideoSize = if (sameFileContent) motionVideoSize else incoming.motionVideoSize,
        isSeparateVideo = incoming.isSeparateVideo || keepCompanion,
        motionPhotoNeedsDetection = incoming.motionPhotoNeedsDetection,
        isGif = incoming.isGif,
        isRaw = incoming.isRaw,
        isLongImage = incoming.isLongImage,
    ) else this
    return metadata.copy(
        uri = incoming.uri,
        identityEpoch = incoming.identityEpoch ?: identityEpoch,
        generationAdded = incoming.generationAdded ?: generationAdded,
        missingSince = null,
        accessVisible = true,
    )
}

internal fun VideoEntity.mergeCatalogMetadata(
    incoming: VideoEntity,
    scannedFrom: Long,
    incremental: Boolean,
): VideoEntity {
    val metadata = if (updatedAt <= scannedFrom) copy(
        stableMediaKey = incoming.stableMediaKey,
        displayName = incoming.displayName,
        size = incoming.size,
        dateTaken = incoming.dateTaken,
        dateAdded = incoming.dateAdded.takeIf { it > 0L } ?: dateAdded,
        dateModified = incoming.dateModified,
        folderPath = incoming.folderPath,
        folderName = incoming.folderName,
        duration = incoming.duration,
        mimeType = incoming.mimeType,
        width = incoming.width,
        height = incoming.height,
        isMotionPhotoVideo = incoming.isMotionPhotoVideo ||
            (incremental && isMotionPhotoVideo && folderPath == incoming.folderPath && displayName == incoming.displayName),
    ) else this
    return metadata.copy(
        uri = incoming.uri,
        identityEpoch = incoming.identityEpoch ?: identityEpoch,
        generationAdded = incoming.generationAdded ?: generationAdded,
        missingSince = null,
        accessVisible = true,
    )
}

internal fun linkSeparateDynamicPhotoPairs(
    photos: List<PhotoEntity>,
    videos: List<VideoEntity>,
): Pair<List<PhotoEntity>, List<VideoEntity>> {
    if (photos.isEmpty() || videos.isEmpty()) return photos to videos
    val shortVideosByKey = videos.asSequence()
        .filter { it.duration in 500L..12_000L && it.size in 1L..80L * 1024L * 1024L }
        .mapNotNull { video -> motionPairKey(video.uri, video.folderPath, video.displayName)?.let { it to video } }
        .groupBy({ it.first }, { it.second })
    val pairedVideos = mutableSetOf<String>()
    val pairedPhotos = photos.map { photo ->
        val key = motionPairKey(photo.uri, photo.folderPath, photo.displayName) ?: return@map photo
        val companion = shortVideosByKey[key]?.firstOrNull() ?: return@map photo
        pairedVideos += companion.uri
        photo.copy(
            isMotionPhoto = true,
            motionVideoUri = companion.uri,
            isSeparateVideo = true,
            motionPhotoNeedsDetection = true,
        )
    }
    return pairedPhotos to videos.map { video ->
        if (video.uri in pairedVideos) video.copy(isMotionPhotoVideo = true) else video
    }
}

private data class MotionPairKey(val volume: String, val folder: String, val stem: String)

private fun motionPairKey(uri: String, folderPath: String, displayName: String): MotionPairKey? {
    val volume = MediaAddress.parse(uri)?.volume?.takeUnless { it == "external" } ?: return null
    val folder = folderPath.trim('/')
    val stem = displayName.substringBeforeLast('.', displayName).lowercase(Locale.ROOT)
        .removeSuffix("_mp")
        .removeSuffix("_motion")
        .removeSuffix("_live")
        .removeSuffix("_dynamic")
        .removeSuffix("_video")
        .removeSuffix("-motion")
        .removeSuffix("-live")
        .removeSuffix("-video")
    return MotionPairKey(volume, folder, stem)
}
