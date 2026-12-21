package com.futureape.kanleme.ui.screens

import android.content.Context
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.futureape.kanleme.R
import com.futureape.kanleme.data.local.PhotoEntity
import com.futureape.kanleme.ui.theme.KanlemeTheme
import com.futureape.kanleme.ui.util.MotionPhotoPlaybackSource
import com.futureape.kanleme.ui.util.createViewerPhotoFixture
import com.futureape.kanleme.ui.util.motionPhotoCacheIdentity
import com.futureape.kanleme.ui.util.resolveMotionPhotoPlaybackSource
import kotlinx.coroutines.runBlocking
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PhotoViewerTest {
    @get:Rule val compose = createComposeRule()
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun selectedPhotoOutsideAContextNeverDisplaysAnUnrelatedPhoto() {
        val selected = photo(25L)
        val others = listOf(photo(1L), photo(2L))
        assertEquals(listOf(selected), photoViewerPages(selected, others))
        assertTrue(photoViewerPages(null, others).isEmpty())
        assertEquals(
            listOf(others.first(), selected),
            photoViewerPages(selected, listOf(others.first(), selected.copy(displayName = "Outdated metadata"))),
        )
    }

    @Test
    fun missingOriginalDoesNotPlayAnExistingCachedMotionPreview() = runBlocking {
        val missing = photo(51L).copy(
            mediaStoreId = Int.MAX_VALUE.toLong(),
            uri = "content://media/external_primary/images/media/" + Int.MAX_VALUE,
            isMotionPhoto = true,
        )
        val key = motionPhotoCacheIdentity(missing)
        val cache = File(File(context.cacheDir, "motion_photo_preview").apply { mkdirs() }, key + ".mp4")
        try {
            cache.writeBytes(ByteArray(32 * 1024))
            assertTrue(resolveMotionPhotoPlaybackSource(context, missing) is MotionPhotoPlaybackSource.Unavailable)
        } finally {
            cache.delete()
        }
    }

    @Test
    fun pagingZoomAndHiddenControlsKeepGalleryOnTheDisplayedPhoto() {
        val first = photo(1L)
        val selected = photo(2L)
        val next = photo(3L)
        val opened = mutableListOf<Long>()
        compose.setContent {
            KanlemeTheme {
                PhotoViewerContent(
                    photos = listOf(first, selected, next),
                    initialPhotoId = selected.id,
                    onBack = {}, onFavorite = {}, onShare = {}, onMove = {}, onDelete = {},
                    onGallery = { opened += it.id },
                )
            }
        }
        val galleryLabel = context.getString(R.string.gallery_chooser_title)
        val gallery = compose.onNodeWithText(galleryLabel)
        val selectedImage = compose.onNodeWithContentDescription(selected.displayName)
        selectedImage.assertIsDisplayed()
        gallery.performTouchInput { click() }
        selectedImage.performTouchInput { doubleClick() }
        compose.mainClock.advanceTimeBy(260)
        selectedImage.performTouchInput { swipeLeft() }
        selectedImage.assertIsDisplayed()
        gallery.performTouchInput { click() }

        selectedImage.performTouchInput { doubleClick() }
        compose.mainClock.advanceTimeBy(260)
        val imageBounds = selectedImage.fetchSemanticsNode().boundsInRoot
        selectedImage.performTouchInput { click() }
        compose.waitUntil(5_000) { compose.onAllNodesWithText(galleryLabel).fetchSemanticsNodes().isEmpty() }
        assertEquals(imageBounds, selectedImage.fetchSemanticsNode().boundsInRoot)
        selectedImage.performTouchInput { click() }
        compose.waitUntil(5_000) { compose.onAllNodesWithText(galleryLabel).fetchSemanticsNodes().isNotEmpty() }
        gallery.assertIsDisplayed()

        selectedImage.performTouchInput { swipeLeft() }
        compose.onNodeWithContentDescription(next.displayName).assertIsDisplayed()
        gallery.performTouchInput { click() }
        compose.runOnIdle { assertEquals(listOf(selected.id, selected.id, next.id), opened) }
    }

    @Test
    fun visibleExifActionReadsCaptureDetailsFromTheOriginalFile() {
        val photo = createViewerPhotoFixture(context, withExif = true)
        try {
            compose.setContent {
                KanlemeTheme {
                    PhotoViewerContent(
                        photos = listOf(photo), initialPhotoId = photo.id,
                        onBack = {}, onFavorite = {}, onShare = {}, onMove = {}, onDelete = {}, onGallery = {},
                    )
                }
            }
            compose.onNodeWithText(context.getString(R.string.viewer_exif_label))
                .assertIsDisplayed().performTouchInput { click() }
            val camera = "Keepix Test Camera Fixture 42"
            compose.waitUntil(5_000) { compose.onAllNodesWithText(camera).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText(context.getString(R.string.exif_title)).assertIsDisplayed()
            for (value in listOf(camera, "Sample Lens", "35 mm", "f/2.8", "320", "1/125 s")) {
                compose.onNodeWithText(value).assertIsDisplayed()
            }
        } finally {
            context.contentResolver.delete(Uri.parse(photo.uri), null, null)
        }
    }

    private fun photo(id: Long) = PhotoEntity(
        id = id, mediaStoreId = 0L, uri = "android.resource://android/" + android.R.drawable.ic_menu_gallery,
        displayName = "viewer-" + id + ".jpg", size = 1024L, dateTaken = 1L, dateAdded = 1L, dateModified = 1L,
        folderPath = "Pictures/Fixture/", folderName = "Fixture", mimeType = "image/jpeg", width = 1200, height = 900,
    )
}
