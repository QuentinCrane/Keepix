package com.futureape.kanleme.ui.screens

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.futureape.kanleme.R
import com.futureape.kanleme.data.local.VideoEntity
import com.futureape.kanleme.data.settings.AppSettings
import com.futureape.kanleme.data.settings.VideoDisplayMode
import com.futureape.kanleme.ui.theme.KanlemeTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class VideoActionRailTest {
    @get:Rule val composeRule = createComposeRule()
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun narrowRailKeepsThreePrimaryActionsAndMoreInAdjacentTouchTargets() {
        val mode = VideoDisplayMode.IMMERSIVE_CROP
        val clicks = mutableListOf<String>()
        composeRule.setContent {
            KanlemeTheme {
                Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.Center) {
                    Box(Modifier.width(320.dp), contentAlignment = Alignment.CenterEnd) {
                        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 1.6f)) {
                            ReelActionRail(
                                muted = false,
                                displayMode = mode,
                                chromeVisible = true,
                                sessionActionCount = 12,
                                onToggleChrome = { clicks += "chrome" },
                                onMute = { clicks += "mute" },
                                onToggleDisplayMode = { clicks += "display" },
                                onFavorite = { clicks += "favorite" },
                                onDelete = { clicks += "delete" },
                                onUndo = { clicks += "undo" },
                                onShare = { clicks += "share" },
                                modifier = Modifier.testTag("video-action-rail"),
                            )
                        }
                    }
                }
            }
        }

        val labels = listOf(
            context.getString(R.string.swipe_action_favorite),
            context.getString(R.string.swipe_action_delete),
            context.getString(R.string.a11y_share),
            context.getString(R.string.a11y_more_actions),
        )
        val rail = composeRule.onNodeWithTag("video-action-rail").fetchSemanticsNode().boundsInRoot
        val targets = labels.map { label ->
            composeRule.onNodeWithContentDescription(label)
                .assertIsDisplayed().assertHasClickAction()
                .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        }
        val bounds = targets.map { it.fetchSemanticsNode().boundsInRoot }
        assertEquals(rail.top, bounds.first().top, 1f)
        bounds.zipWithNext().forEach { (upper, lower) -> assertEquals(upper.bottom, lower.top, 1f) }
        assertEquals(rail.bottom, bounds.last().bottom, 1f)

        val more = targets.last()
        targets.dropLast(1).forEach { it.performTouchInput { click() } }
        for (label in listOf(
            context.getString(R.string.a11y_back_to_previous_video),
            context.getString(R.string.video_action_mute),
            context.getString(R.string.settings_video_display_ratio),
            context.getString(R.string.video_action_hide),
        )) {
            composeRule.onNodeWithText(label).assertDoesNotExist()
            more.performTouchInput { click() }
            composeRule.onNodeWithText(label).assertIsDisplayed().performTouchInput { click() }
        }
        composeRule.runOnIdle {
            assertEquals(listOf("favorite", "delete", "share", "undo", "mute", "display", "chrome"), clicks)
        }
    }

    @Test
    fun shortWindowPlacesActionsAboveInfoAndProgress() {
        val settings = AppSettings()
        val video = VideoEntity(
            mediaStoreId = 1L,
            uri = "",
            displayName = "sample.mp4",
            size = 1L,
            duration = 10_000L,
            dateTaken = 0L,
            dateAdded = 0L,
            dateModified = 0L,
            folderPath = "Movies/",
            folderName = "Rail fixture",
            mimeType = "video/mp4",
            width = 720,
            height = 1280,
        )
        composeRule.setContent {
            KanlemeTheme {
                Box(Modifier.size(320.dp, 360.dp)) {
                    VideoReelOverlays(
                        video = video,
                        settings = settings,
                        chromeVisible = true,
                        bottomContentPadding = VideoReelDockContentPadding,
                        progress = { 0.5f },
                        onProgressChange = {},
                        onProgressChangeFinished = {},
                        onRestoreActionRail = {},
                    ) { horizontal ->
                        ReelActionRail(
                            muted = false,
                            displayMode = settings.videoDisplayMode,
                            chromeVisible = true,
                            sessionActionCount = 0,
                            onToggleChrome = {},
                            onMute = {},
                            onToggleDisplayMode = {},
                            onFavorite = {},
                            onDelete = {},
                            onUndo = {},
                            onShare = {},
                            horizontal = horizontal,
                        )
                    }
                }
            }
        }

        val favorite = composeRule.onNodeWithContentDescription(context.getString(R.string.swipe_action_favorite))
            .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val more = composeRule.onNodeWithContentDescription(context.getString(R.string.a11y_more_actions))
            .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val info = composeRule.onNodeWithText(video.folderName)
            .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val progress = composeRule.onNodeWithContentDescription(context.getString(R.string.a11y_video_progress))
            .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertEquals(favorite.top, more.top, 1f)
        assertTrue(favorite.right <= more.left)
        assertTrue(more.bottom <= info.top)
        assertTrue(info.bottom <= progress.top)
    }
}
