package com.futureape.kanleme.data.media

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaIdentityTest {
    private val live = MediaIdentity("content://media/external_primary/images/media/7", 123L, 45L, "epoch-a")

    @Test
    fun reusedIdOnAnotherVolumeOrInAnotherProviderGenerationDoesNotAuthorize() {
        assertTrue(live.verifies(live, legacyMetadataMatches = false))
        assertFalse(live.verifies(live.copy(epoch = "epoch-b"), legacyMetadataMatches = true))
        assertFalse(live.verifies(live.copy(generationAdded = 46L), legacyMetadataMatches = true))
        assertFalse(live.verifies(live.copy(uri = "content://media/ABCD-0123/images/media/7"), legacyMetadataMatches = true))
        assertFalse(live.verifies(live.copy(uri = "content://media/external_primary/video/media/7"), legacyMetadataMatches = true))
    }

    @Test
    fun aggregateLegacyUriRequiresDateAndFileMetadata() {
        val legacy = MediaIdentity("content://media/external/images/media/7", 123L, null, null)
        assertTrue(legacy.verifies(live, legacyMetadataMatches = true))
        assertFalse(legacy.verifies(live, legacyMetadataMatches = false))
        assertFalse(legacy.verifies(live.copy(dateAdded = 124L), legacyMetadataMatches = true))
        assertFalse(legacy.verifies(live.copy(uri = "content://media/internal/images/media/7"), legacyMetadataMatches = true))
    }
}
