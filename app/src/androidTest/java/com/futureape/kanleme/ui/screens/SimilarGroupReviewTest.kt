package com.futureape.kanleme.ui.screens

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.futureape.kanleme.R
import com.futureape.kanleme.data.local.PhotoEntity
import com.futureape.kanleme.ui.theme.KanlemeTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SimilarGroupReviewTest {
    @get:Rule val composeRule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun changingKeeperClearsItsSelectionAndMovingPhotosRequiresConfirmation() {
        val original = photo(1)
        val alternative = photo(2)
        var photos by mutableStateOf(listOf(original, alternative))
        val requests = mutableListOf<Pair<Long, Set<Long>>>()
        val move = context.getString(R.string.similar_move_selected)
        val markOriginal = context.getString(R.string.similar_mark_for_trash, original.displayName)
        val markAlternative = context.getString(R.string.similar_mark_for_trash, alternative.displayName)

        composeRule.setContent {
            KanlemeTheme {
                AdvancedProfileTheme {
                    SimilarGroupReviewContent(
                        groupId = "group", photos = photos, editing = false,
                        onDismiss = {}, onOpenPhoto = {},
                        onChooseKeeper = { id -> photos = photos.sortedBy { it.id != id } },
                        onTrash = { keeper, selected -> requests += keeper to selected },
                    )
                }
            }
        }

        composeRule.onNodeWithContentDescription(markOriginal).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(markAlternative).assertIsOff().performTouchInput { click() }
        composeRule.onNodeWithContentDescription(markAlternative).assertIsOn()
        composeRule.onNodeWithContentDescription(context.getString(R.string.similar_choose_keeper_named, alternative.displayName))
            .performTouchInput { click() }
        composeRule.onNodeWithContentDescription(markAlternative).assertDoesNotExist()
        composeRule.onNodeWithText(move).assertIsNotEnabled()

        composeRule.onNodeWithContentDescription(markOriginal).assertIsOff().performTouchInput { click() }
        composeRule.onNodeWithText(move).performTouchInput { click() }
        composeRule.onNode(hasText(context.getString(android.R.string.cancel)) and hasAnyAncestor(isDialog()))
            .performTouchInput { click() }
        composeRule.runOnIdle { assertTrue(requests.isEmpty()) }
        composeRule.onNodeWithText(move).performTouchInput { click() }
        composeRule.onNode(hasText(move) and hasAnyAncestor(isDialog())).performTouchInput { click() }
        composeRule.runOnIdle { assertEquals(listOf(alternative.id to setOf(original.id)), requests) }
    }

    private fun photo(id: Long) = PhotoEntity(
        id = id, mediaStoreId = id, uri = "android.resource://android/" + android.R.drawable.ic_menu_gallery,
        displayName = "review-" + id + ".jpg", size = 1024L, dateTaken = 1L, dateAdded = 1L, dateModified = 1L,
        folderPath = "Pictures/Fixture/", folderName = "Fixture", mimeType = "image/jpeg", width = 1200, height = 900,
    )
}
