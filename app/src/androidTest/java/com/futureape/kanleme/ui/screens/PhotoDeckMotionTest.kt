package com.futureape.kanleme.ui.screens

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.futureape.kanleme.data.local.PhotoEntity
import com.futureape.kanleme.data.repository.SwipeAction
import com.futureape.kanleme.data.settings.AppSettings
import com.futureape.kanleme.data.settings.HapticLevel
import com.futureape.kanleme.ui.theme.KanlemeTheme
import com.futureape.kanleme.ui.util.rememberHapticKit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
class PhotoDeckMotionTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun shortDragDoesNotCommitAndQualifiedSwipeAdvancesBeforeTheAnimationFinishes() {
        val photos = mutableStateOf(listOf(photo(1), photo(2), photo(3)))
        val actions = mutableListOf<Pair<Long, SwipeAction>>()
        val settings = AppSettings(hapticLevel = HapticLevel.OFF)
        composeRule.setContent {
            KanlemeTheme {
                PhotoDeckStage(
                    photos = photos.value,
                    settings = settings,
                    haptics = rememberHapticKit(settings),
                    modifier = Modifier.fillMaxWidth().height(400.dp).testTag("photo-deck"),
                    onAction = { photo, action, _, _ ->
                        actions += photo.id to action
                        photos.value = photos.value.drop(1)
                        true
                    },
                )
            }
        }
        val deck = composeRule.onNodeWithTag("photo-deck")

        deck.performTouchInput {
            swipe(center, center + Offset(width * 0.10f, 0f), durationMillis = 350)
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle { assertEquals(emptyList<Pair<Long, SwipeAction>>(), actions) }

        composeRule.mainClock.autoAdvance = false
        deck.performTouchInput {
            swipe(Offset(width * 0.16f, center.y), Offset(width * 0.80f, center.y), durationMillis = 250)
        }
        composeRule.runOnIdle {
            assertEquals(listOf(1L to SwipeAction.Keep), actions)
            assertEquals(2L, photos.value.first().id)
        }
        composeRule.mainClock.advanceTimeBy(64)
        val promoted = composeRule.onNodeWithContentDescription("Fixture 2")
        val firstBounds = promoted.fetchSemanticsNode().boundsInRoot
        composeRule.mainClock.advanceTimeBy(400)
        val settledBounds = promoted.fetchSemanticsNode().boundsInRoot
        assertTrue("Card width should grow from $firstBounds to $settledBounds", settledBounds.width > firstBounds.width)
        assertTrue("Card should rise from $firstBounds to $settledBounds", settledBounds.center.y < firstBounds.center.y)
        composeRule.runOnIdle { assertEquals(1, actions.size) }
    }

    @Test
    fun dayMemoryStaysWithTheSourcePhotoWhenOlderPhotosLoad() {
        val zone = ZoneId.systemDefault()
        val day = LocalDate.of(2025, 9, 18)
        val anchor = photo(20).copy(dateTaken = day.atStartOfDay(zone).toInstant().toEpochMilli())
        val older = (1L..14L).map { id ->
            photo(id).copy(dateTaken = day.minusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() + id)
        }
        val photos = mutableStateOf(listOf(anchor))
        composeRule.setContent {
            KanlemeTheme {
                KeepixDayMemoryOverlay(
                    visible = true,
                    currentPhoto = anchor,
                    photos = photos.value,
                    onDismiss = {},
                    onOpen = {},
                    onDelete = {},
                    onUndo = {},
                    onApply = {},
                )
            }
        }
        composeRule.onNodeWithContentDescription(anchor.displayName).assertIsDisplayed()
        composeRule.runOnIdle { photos.value = older + anchor }
        composeRule.onNodeWithContentDescription(anchor.displayName).assertIsDisplayed()
        composeRule.onNodeWithText("2025/09/18").assertIsDisplayed()
    }

    @Test
    fun dayMemoryPinchMovesBetweenTwoAndThreeRowsBeforeClosing() {
        val visible = mutableStateOf(true)
        val photos = (1L..24L).map { photo(it) }
        composeRule.setContent {
            KanlemeTheme {
                KeepixDayMemoryOverlay(
                    visible = visible.value,
                    currentPhoto = photos[11],
                    photos = photos,
                    onDismiss = { visible.value = false },
                    onOpen = {},
                    onDelete = {},
                    onUndo = {},
                    onApply = {},
                )
            }
        }

        waitForRows(2)
        pinchMemory(0.64f, 0.34f, 0.64f)
        waitForRows(2)
        pinchMemory(0.64f, 0.34f)
        waitForRows(3)
        pinchMemory(0.64f, 0.34f)
        waitForRows(3)
        pinchMemory(0.34f, 0.64f)
        waitForRows(2)
        pinchMemory(0.34f, 0.64f)
        composeRule.waitUntil(5_000) { !visible.value }
    }

    private fun waitForRows(count: Int) {
        val tiles = composeRule.onAllNodes(hasContentDescription("Fixture", substring = true))
        composeRule.waitUntil(5_000) {
            tiles.fetchSemanticsNodes()
                .map { it.boundsInRoot }
                .filter { !it.isEmpty }
                .map { it.top.toInt() }
                .distinct().size == count
        }
    }

    private fun pinchMemory(vararg spans: Float) {
        composeRule.onRoot().performTouchInput {
            down(0, center - Offset(width * spans.first() / 2f, 0f))
            down(1, center + Offset(width * spans.first() / 2f, 0f))
            spans.asList().zipWithNext { start, end ->
                for (step in 1..12) {
                    val offset = Offset(width * (start + (end - start) * step / 12f) / 2f, 0f)
                    updatePointerTo(0, center - offset)
                    updatePointerTo(1, center + offset)
                    move(delayMillis = 16)
                }
            }
            up(0)
            up(1)
        }
    }

    private fun photo(id: Long) = PhotoEntity(
        id = id,
        mediaStoreId = id,
        uri = "android.resource://android/" + android.R.drawable.ic_menu_gallery,
        displayName = "Fixture " + id,
        size = 100,
        dateTaken = id,
        dateAdded = id,
        dateModified = id,
        folderPath = "Pictures/Fixture",
        folderName = "Fixture",
        mimeType = "image/png",
        width = 400,
        height = 400,
    )
}
