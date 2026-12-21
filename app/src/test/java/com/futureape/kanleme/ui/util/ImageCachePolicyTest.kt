package com.futureape.kanleme.ui.util

import androidx.compose.ui.unit.IntSize
import com.futureape.kanleme.data.local.PhotoEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageCachePolicyTest {
    @Test
    fun largeHeapsStillRespectAbsoluteCacheLimits() {
        val largeHeap = 2L * 1024 * 1024 * 1024
        assertEquals(96L * 1024 * 1024, imageMemoryCacheMaxBytes(largeHeap, false))
        assertEquals(24L * 1024 * 1024, imageMemoryCacheMaxBytes(largeHeap, true))
    }

    @Test
    fun smallHeapsKeepTheDeviceAwareFractionRatherThanAllocatingTheFullLimit() {
        val heap = 64L * 1024 * 1024
        val normal = imageMemoryCacheMaxBytes(heap, false)
        val lowRam = imageMemoryCacheMaxBytes(heap, true)
        assertTrue(normal < 24L * 1024 * 1024)
        assertTrue(lowRam < normal)
    }

    @Test
    fun surfaceSpecificRequestsShareTheSameGridAndViewerCacheKeys() {
        assertEquals(normalizedPhotoCacheSuffix("photo_grid"), normalizedPhotoCacheSuffix("favorite_photo_tile"))
        assertEquals(normalizedPhotoCacheSuffix("photo_grid"), normalizedPhotoCacheSuffix("day_memory_grid"))
        assertEquals(normalizedPhotoCacheSuffix("viewer_photo"), normalizedPhotoCacheSuffix("favorite_preview"))
    }

    @Test
    fun reusedMediaStoreIdsDoNotReuseCachedThumbnailsOrMotionClips() {
        val original = PhotoEntity(
            id = 31, mediaStoreId = 7, uri = "content://media/external_primary/images/media/7",
            displayName = "image.jpg", size = 34_000L, dateTaken = 100L, dateAdded = 100L,
            dateModified = 100L, folderPath = "DCIM/", folderName = "DCIM",
            mimeType = "image/jpeg", width = 1200, height = 900, identityEpoch = "older",
        )
        val replacement = original.copy(id = 32, identityEpoch = "newer")

        assertNotEquals(photoCacheKey(original, "thumb"), photoCacheKey(replacement, "thumb"))
        assertNotEquals(motionPhotoCacheIdentity(original), motionPhotoCacheIdentity(replacement))
    }

    @Test
    fun deckDecodesOnlyTheNeededSizeWithinTheDisplayBudget() {
        assertEquals(IntSize(640, 896), photoDeckDecodeSize(535, 850))
        assertEquals(IntSize(640, 896), photoDeckDecodeSize(554, 873))
        assertEquals(IntSize(1080, 1440), photoDeckDecodeSize(4_000, 4_000))
        assertEquals(IntSize(128, 128), photoDeckDecodeSize(0, 0))
    }

    @Test
    fun normalDeviceUsesTheConfiguredGridPrefetchBudget() {
        assertEquals(0.30, imageMemoryCachePercent(isLowRamDevice = false), 0.0)
        assertEquals(
            ImagePrefetchPolicy(48, 12, 54),
            imagePrefetchPolicy(isLowRamDevice = false),
        )
    }

    @Test
    fun lowRamDeviceUsesSmallerCacheAndPrefetchBudget() {
        assertEquals(0.15, imageMemoryCachePercent(isLowRamDevice = true), 0.0)
        val policy = imagePrefetchPolicy(isLowRamDevice = true)

        assertTrue(policy.initialGridCount < 48)
        assertTrue(policy.visibleAfterCount < 54)
    }
}
