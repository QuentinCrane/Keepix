package com.futureape.kanleme.ui.screens

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.futureape.kanleme.R
import com.futureape.kanleme.data.local.PhotoEntity
import com.futureape.kanleme.data.settings.AppSettings
import com.futureape.kanleme.data.settings.HapticLevel
import com.futureape.kanleme.data.settings.PhotoCleanMode
import com.futureape.kanleme.ui.theme.KanlemeTheme
import com.futureape.kanleme.ui.util.createViewerPhotoFixture
import com.futureape.kanleme.ui.util.rememberHapticKit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs
import kotlin.math.roundToInt

private const val TestDateRange = "September 2025 through November 2026"

@RunWith(AndroidJUnit4::class)
class PhotoCleanControlsTest {
    @get:Rule val composeRule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun narrowPortraitAtLargeFontKeepsBothFiltersAndFooterVisible() {
        checkControls(width = 320.dp, height = 690.dp, fontScale = 1.65f)
    }

    @Test
    fun shortLandscapeKeepsThePortraitPhotoLargeBesideTheControls() {
        checkControls(width = 684.dp, height = 350.dp, fontScale = 1.25f)
    }

    @Test
    fun tabletLandscapeCentersThePhotoBetweenTheTopAndBottomControls() {
        checkControls(width = 1280.dp, height = 800.dp, fontScale = 1.25f)
    }

    @Test
    fun tabletPortraitKeepsControlsAboveAndBelowThePhoto() {
        checkControls(width = 800.dp, height = 1280.dp, fontScale = 1.25f)
    }

    @Test
    fun originalMotionIconFloatsBelowThePhoto() {
        checkControls(width = 375.dp, height = 720.dp, fontScale = 1f, motionPhoto = true)
    }

    @Test
    fun panoramaKeepsItsFourCornersVisible() {
        checkPhotoCorners(width = 640, height = 160)
    }

    @Test
    fun longImageKeepsItsFourCornersVisible() {
        checkPhotoCorners(width = 160, height = 640)
    }

    private fun checkControls(width: Dp, height: Dp, fontScale: Float, motionPhoto: Boolean = false) {
        val folderName = "Concert and portrait photos"
        val photo = PhotoEntity(
            id = 1,
            mediaStoreId = 1,
            uri = "android.resource://android/" + android.R.drawable.ic_menu_gallery,
            displayName = "Tall portrait fixture",
            size = 100,
            dateTaken = 1,
            dateAdded = 1,
            dateModified = 1,
            folderPath = "Pictures/Fixture",
            folderName = folderName,
            mimeType = "image/png",
            width = 600,
            height = 1200,
            isMotionPhoto = motionPhoto,
        )
        val actions = mutableListOf<String>()
        renderOrganizer(photo, width, height, fontScale, actions)

        val window = composeRule.onNodeWithTag("photo-window").fetchSemanticsNode().boundsInRoot
        val photoBounds = composeRule.onNodeWithContentDescription(photo.displayName)
            .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        if (motionPhoto) {
            val hint = button(R.string.media_kind_motion)
                .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            assertTrue("Motion hint $hint overlaps $photoBounds", hint.top > photoBounds.bottom)
        }
        if (width > height) {
            assertTrue("Photo $photoBounds takes less than half of $window vertically", photoBounds.height >= window.height / 2)
        }
        if (width >= 600.dp && height >= 480.dp) {
            assertEquals(window.center.x, photoBounds.center.x, 2f)
        }
        val media = button(R.string.photo_filter_title)
        val date = button(R.string.photo_date_filter)
        val folder = composeRule.onNodeWithText(folderName)
        val back = button(R.string.a11y_back)
        button(R.string.immersive_day_memory_return).assertDoesNotExist()
        val focus = button(R.string.photo_hide_controls)
        val share = button(R.string.a11y_share)
        val undo = button(R.string.action_undo)
        listOf(back, focus, media, date, folder, share, undo).forEach { node ->
            val bounds = node.assertIsDisplayed().assertHasClickAction().fetchSemanticsNode().boundsInRoot
            assertInside(window, bounds)
            assertFalse("Control $bounds overlaps the photo at $photoBounds", bounds.overlaps(photoBounds))
            val gap = if (width > height && height < 420.dp) bounds.left - photoBounds.right
                else maxOf(photoBounds.top - bounds.bottom, bounds.top - photoBounds.bottom)
            assertTrue("Expected a clear gap between $bounds and $photoBounds", gap >= window.width / width.value * 9f)
        }

        val dateLayouts = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithText(TestDateRange, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(dateLayouts) }
        assertFalse(dateLayouts.single().hasVisualOverflow)

        date.performTouchInput { click() }
        folder.performTouchInput { click() }
        focus.performTouchInput { click() }
        share.performTouchInput { click() }
        undo.performTouchInput { click() }
        media.performTouchInput { click() }
        composeRule.onNodeWithText("Screenshots").performTouchInput { click() }
        back.performTouchInput { click() }
        composeRule.runOnIdle {
            assertEquals(listOf("date", "folder", "focus", "share", "undo", "media:1", "back"), actions)
        }
    }

    private fun renderOrganizer(
        photo: PhotoEntity,
        width: Dp,
        height: Dp,
        fontScale: Float,
        actions: MutableList<String> = mutableListOf(),
    ) {
        val settings = AppSettings(
            hapticLevel = HapticLevel.OFF,
            photoCleanMode = PhotoCleanMode.PERFORMANCE,
            autoMoveOnKeepFavorite = true,
        )
        composeRule.setContent {
            KanlemeTheme {
                BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
                    val density = minOf(
                        LocalDensity.current.density,
                        constraints.maxWidth / width.value,
                        constraints.maxHeight / height.value,
                    )
                    CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                        Box(Modifier.size(width, height).testTag("photo-window")) {
                            ImmersivePhotoCleanContent(
                                photos = listOf(photo, photo.copy(id = photo.id + 1, mediaStoreId = photo.mediaStoreId + 1)),
                                currentPhoto = photo,
                                settings = settings,
                                displayOptions = settings.toPhotoCleanDisplayOptions(),
                                mediaFilters = listOf("Motion photos" to "10242", "Screenshots" to "321"),
                                onMediaSelected = { actions += "media:$it" },
                                haptics = rememberHapticKit(settings),
                                progressPercent = 42,
                                remaining = 10242,
                                sessionActionCount = 2,
                                undoAnimation = null,
                                onBack = { actions += "back" },
                                onOpenPhoto = {},
                                onSwipeFeedbackChanged = {},
                                photoSwipeFeedback = { PhotoSwipeFeedback() },
                                onGuideTargetPositioned = { _, _ -> },
                                onUndoAnimationConsumed = {},
                                onAction = { _, _, _, _ -> false },
                                onDeckExitFinished = {},
                                onShare = { actions += "share" },
                                onUndo = { actions += "undo" },
                                onToggleFocus = { actions += "focus" },
                                dateFilterLabel = TestDateRange,
                                onDateClick = { actions += "date" },
                                onFolderClick = { actions += "folder" },
                            )
                        }
                    }
                }
            }
        }
    }

    @Test
    fun progressStaysAboveThePhotoWhenTheyOverlapDuringADrag() {
        val photo = createViewerPhotoFixture(context, width = 360, height = 720) { bitmap ->
            bitmap.eraseColor(Color(0xFFE12727).toArgb())
        }
        try {
            renderOrganizer(photo, width = 392.dp, height = 760.dp, fontScale = 1f)
            val art = composeRule.onNodeWithContentDescription(photo.displayName, useUnmergedTree = true).assertIsDisplayed()
            composeRule.waitUntil(8_000) {
                val pixels = art.captureToImage().toPixelMap()
                val center = pixels[pixels.width / 2, pixels.height / 2]
                center.red > 0.75f && center.green < 0.30f
            }
            val progress = composeRule.onNodeWithText(context.getString(R.string.immersive_progress_target, 42))
            val progressBounds = progress.fetchSemanticsNode().boundsInRoot
            val originalWhite = countWhitePixels(progress)
            assertTrue("Progress text should be visible before dragging", originalWhite > 10)
            val move = progressBounds.center.y - art.fetchSemanticsNode().boundsInRoot.center.y
            art.performTouchInput {
                down(center)
                moveBy(Offset(0f, move))
            }
            try {
                val moved = art.fetchSemanticsNode().boundsInRoot
                assertTrue("The dragged photo $moved must reach the progress controls $progressBounds",
                    moved.contains(progressBounds.center))
                assertTrue("The progress text must remain visible above the photo",
                    countWhitePixels(progress) >= originalWhite * 0.75f)
            } finally {
                composeRule.onNodeWithTag("photo-window").performTouchInput { cancel() }
            }
        } finally {
            context.contentResolver.delete(Uri.parse(photo.uri), null, null)
        }
    }

    private fun countWhitePixels(node: SemanticsNodeInteraction): Int {
        val pixels = node.captureToImage().toPixelMap()
        return (0 until pixels.height).sumOf { y ->
            (0 until pixels.width).count { x ->
                val pixel = pixels[x, y]
                pixel.red > 0.90f && pixel.green > 0.90f && pixel.blue > 0.90f
            }
        }
    }

    private fun checkPhotoCorners(width: Int, height: Int) {
        val cornerColors = listOf(Color.Red, Color.Green, Color.Blue, Color.Yellow)
        val photo = createViewerPhotoFixture(context, width = width, height = height) { bitmap ->
            bitmap.eraseColor(Color.DarkGray.toArgb())
            val canvas = Canvas(bitmap)
            val paint = Paint()
            val edgeWidth = width * 0.15f
            val edgeHeight = height * 0.15f
            cornerColors.forEachIndexed { index, color ->
                paint.color = color.toArgb()
                val left = if (index % 2 == 0) 0f else width - edgeWidth
                val top = if (index < 2) 0f else height - edgeHeight
                canvas.drawRect(left, top, left + edgeWidth, top + edgeHeight, paint)
            }
        }
        val backdrop = Color(0xFF33506A)
        try {
            val settings = AppSettings(photoCleanMode = PhotoCleanMode.PERFORMANCE)
            composeRule.setContent {
                KanlemeTheme {
                    Box(
                        Modifier.fillMaxSize().safeDrawingPadding()
                            .testTag("photo-deck-backdrop").background(backdrop),
                    ) {
                        PhotoDeckStage(
                            photos = listOf(photo),
                            settings = settings,
                            haptics = rememberHapticKit(settings),
                            modifier = Modifier.fillMaxSize().padding(16.dp),
                            onAction = { _, _, _, _ -> false },
                        )
                    }
                }
            }
            val image = composeRule.onNodeWithContentDescription(photo.displayName, useUnmergedTree = true)
                .assertIsDisplayed()
            composeRule.waitUntil(8_000) {
                val pixels = image.captureToImage().toPixelMap()
                val insetX = (pixels.width * 0.10f).toInt()
                val insetY = (pixels.height * 0.10f).toInt()
                cornerColors.withIndex().all { (index, expected) ->
                    val x = if (index % 2 == 0) insetX else pixels.width - 1 - insetX
                    val y = if (index < 2) insetY else pixels.height - 1 - insetY
                    val actual = pixels[x, y]
                    abs(actual.red - expected.red) < 0.16f && abs(actual.green - expected.green) < 0.16f &&
                        abs(actual.blue - expected.blue) < 0.16f
                }
            }
            val backdropNode = composeRule.onNodeWithTag("photo-deck-backdrop")
            val origin = backdropNode.fetchSemanticsNode().boundsInRoot.topLeft
            val art = image.fetchSemanticsNode().boundsInRoot.translate(-origin)
            val pixels = backdropNode.captureToImage().toPixelMap()
            assertEquals("The rounded corner should show the page background",
                backdrop.toArgb(), pixels[art.left.roundToInt() + 1, art.top.roundToInt() + 1].toArgb())
            val frameProbes = listOf(
                art.center.x.roundToInt() to art.top.roundToInt() - 4,
                art.center.x.roundToInt() to art.bottom.roundToInt() + 4,
                art.left.roundToInt() - 4 to art.center.y.roundToInt(),
                art.right.roundToInt() + 4 to art.center.y.roundToInt(),
            )
            frameProbes.forEach { (x, y) ->
                assertEquals("The photo edge at ($x, $y) should meet the page background",
                    backdrop.toArgb(), pixels[x, y].toArgb())
            }
        } finally {
            context.contentResolver.delete(Uri.parse(photo.uri), null, null)
        }
    }

    private fun button(label: Int): SemanticsNodeInteraction = composeRule.onNodeWithContentDescription(context.getString(label))

    private fun assertInside(window: Rect, control: Rect) {
        assertTrue("$control extends outside $window", control.left >= window.left && control.top >= window.top &&
            control.right <= window.right && control.bottom <= window.bottom)
    }
}
