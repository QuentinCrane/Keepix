package com.futureape.kanleme.data.repository

import com.futureape.kanleme.data.local.PhotoEntity
import com.futureape.kanleme.data.local.VideoEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionPhotoPairingTest {
    private val still = PhotoEntity(
        mediaStoreId = 3, uri = "content://media/external_primary/images/media/3", displayName = "IMG_003.jpg",
        size = 1000, dateTaken = 30, dateAdded = 30, dateModified = 30, folderPath = "DCIM/Camera/",
        folderName = "Camera", mimeType = "image/jpeg", width = 120, height = 90,
    )
    private val clip = VideoEntity(
        mediaStoreId = 8, uri = "content://media/external_primary/video/media/8", displayName = "IMG_003_motion.mp4",
        size = 8000, duration = 601, dateTaken = 30, dateAdded = 30, dateModified = 30,
        folderPath = "DCIM/Camera/", folderName = "Camera", mimeType = "video/mp4", width = 120, height = 90,
    )
    private val cardClip = clip.copy(mediaStoreId = 9, uri = "content://media/1234-5678/video/media/9")

    @Test
    fun companionUsesTheOriginalVolumeAndFolderEvenWithIdenticalOtherNames() {
        val otherFolder = clip.copy(mediaStoreId = 90, uri = clip.uri.replace("/8", "/90"), folderPath = "Pictures/Camera/")
        val (photos, videos) = linkSeparateDynamicPhotoPairs(listOf(still), listOf(cardClip, otherFolder, clip))

        assertEquals(clip.uri, photos.single().motionVideoUri)
        assertTrue(photos.single().isSeparateVideo)
        assertEquals(listOf(false, false, true), videos.map { it.isMotionPhotoVideo })
    }

    @Test
    fun noCompanionIsAttachedWhenOnlyADifferentVolumeHasThatName() {
        val (photos, videos) = linkSeparateDynamicPhotoPairs(listOf(still), listOf(cardClip))

        assertNull(photos.single().motionVideoUri)
        assertFalse(videos.single().isMotionPhotoVideo)
    }
}
