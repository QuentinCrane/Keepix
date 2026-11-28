package com.futureape.kanleme.ui.screens

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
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
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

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
        composeRule.mainClock.advanceTimeBy(400)
        composeRule.runOnIdle { assertEquals(1, actions.size) }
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
