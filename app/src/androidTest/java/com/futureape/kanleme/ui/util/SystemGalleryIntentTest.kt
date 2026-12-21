package com.futureape.kanleme.ui.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.futureape.kanleme.data.local.PhotoEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SystemGalleryIntentTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var original: PhotoEntity

    @Before
    fun setUp() {
        original = createViewerPhotoFixture(context)
    }

    @After
    fun cleanUp() {
        if (::original.isInitialized) context.contentResolver.delete(Uri.parse(original.uri), null, null)
    }

    @Test
    fun motionPhotoPrefersSingleItemReviewWithItsOriginalImageAndReadGrant() = runBlocking {
        val recording = RecordingContext(context)

        openPhotoInSystemGallery(recording, original.copy(
            isMotionPhoto = true,
            isSeparateVideo = true,
            motionVideoUri = "content://media/1234-5678/video/media/43",
        ))

        val intent = recording.intents.single()
        assertEquals(MediaStore.ACTION_REVIEW, intent.action)
        assertEquals(Uri.parse(original.uri), intent.data)
        assertEquals("image/jpeg", intent.type)
        assertEquals(intent.data, intent.clipData!!.getItemAt(0).uri)
        assertFalse(intent.hasExtra(Intent.EXTRA_STREAM))
        assertTrue(intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        assertFalse(intent.flags and Intent.FLAG_GRANT_WRITE_URI_PERMISSION != 0)
        assertTrue(intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
    }

    @Test
    fun unsupportedReviewFallsBackToViewOfTheSameImage() = runBlocking {
        val recording = RecordingContext(context) { intent ->
            if (intent.action != Intent.ACTION_VIEW) throw ActivityNotFoundException()
        }

        openPhotoInSystemGallery(recording, original)

        assertEquals(MediaStore.ACTION_REVIEW, recording.intents.first().action)
        assertEquals(Intent.ACTION_VIEW, recording.intents.last().action)
        assertTrue(recording.intents.all { it.data == Uri.parse(original.uri) && it.clipData!!.getItemAt(0).uri == it.data })
    }

    @Test
    fun rejectedExactMimeRetriesBroadMimeWithTheOriginalUri() = runBlocking {
        val recording = RecordingContext(context) { intent ->
            if (intent.type == "image/jpeg") throw SecurityException()
        }

        openPhotoInSystemGallery(recording, original)

        assertEquals(2, recording.intents.size)
        assertEquals(MediaStore.ACTION_REVIEW, recording.intents.last().action)
        assertEquals("image/*", recording.intents.last().type)
        assertTrue(recording.intents.all { it.data == Uri.parse(original.uri) })
    }

    @Test
    fun missingStoredUriResolvesTheSameItemInItsSpecificVolume() = runBlocking {
        val recording = RecordingContext(context)

        openPhotoInSystemGallery(recording, original.copy(uri = ""))

        assertEquals(Uri.parse(original.uri), recording.intents.single().data)
    }

    @Test
    fun aStoredCollectionAndStaleMimeAreReplacedWithTheExactItemAndLiveType() = runBlocking {
        val recording = RecordingContext(context)
        val legacyPhoto = original.copy(uri = "content://media/external/images/media", mimeType = "video/mp4")
        openPhotoInSystemGallery(recording, legacyPhoto)

        val intent = recording.intents.single()
        assertEquals(Uri.parse(original.uri), intent.data)
        assertEquals("image/jpeg", intent.type)
    }

    @Test
    fun staleCatalogIdentityCannotOpenAnotherPhoto() = runBlocking {
        val recording = RecordingContext(context)
        val stalePhoto = original.copy(generationAdded = (original.generationAdded ?: 1L) + 1L)

        openPhotoInSystemGallery(recording, stalePhoto)

        assertTrue(recording.intents.isEmpty())
    }

    private class RecordingContext(
        base: Context,
        private val onLaunch: (Intent) -> Unit = {},
    ) : ContextWrapper(base) {
        val intents = mutableListOf<Intent>()

        override fun startActivity(intent: Intent) {
            intents += intent
            onLaunch(intent)
        }
    }

}
