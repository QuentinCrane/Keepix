package com.futureape.kanleme.ui.screens

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.futureape.kanleme.R
import com.futureape.kanleme.data.settings.AppSettings
import com.futureape.kanleme.ui.theme.KanlemeTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OrganizerDisplayPreviewTest {
    @get:Rule val composeRule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun photoPreviewUsesOrganizerFiltersAndUpdatesFocusMode() {
        val settings = mutableStateOf(AppSettings())
        composeRule.setContent {
            KanlemeTheme {
                Box(Modifier.width(240.dp)) {
                    PhotoOrganizerDisplayPreview(
                        settings = settings.value,
                        onToggleFocus = { settings.value = settings.value.copy(photoFocusMode = !settings.value.photoFocusMode) },
                        onToggleTopBar = {},
                        onToggleFilterChips = { settings.value = settings.value.copy(photoShowFilterChips = false) },
                        onToggleFolderChips = {},
                        onToggleActionRail = {},
                        onToggleInfoBar = {},
                        onToggleGestureHint = {},
                    )
                }
            }
        }

        val type = description(R.string.photo_filter_title)
        val date = description(R.string.photo_date_filter)
        val share = description(R.string.a11y_share)
        type.assertIsDisplayed()
        date.assertIsDisplayed()
        share.assertIsDisplayed()
        description(R.string.immersive_day_memory_return).assertDoesNotExist()

        description(R.string.photo_hide_controls).performTouchInput { click() }
        type.assertDoesNotExist()
        date.assertDoesNotExist()
        share.assertDoesNotExist()
        description(R.string.action_undo).assertIsDisplayed()
        description(R.string.photo_show_controls).performTouchInput { click() }
        type.assertIsDisplayed().performTouchInput { click() }
        date.assertDoesNotExist()
    }

    @Test
    fun videoPreviewUsesLowerActionsAndReactsToVisibilityChanges() {
        val settings = mutableStateOf(AppSettings())
        composeRule.setContent {
            KanlemeTheme {
                Box(Modifier.width(240.dp)) {
                    VideoOrganizerDisplayPreview(
                        settings = settings.value,
                        onToggleTopBar = {},
                        onToggleActionRail = {
                            settings.value = settings.value.copy(videoShowActionRail = !settings.value.videoShowActionRail)
                        },
                        onToggleInfoPanel = {},
                        onToggleFolderChips = {},
                        onToggleProgressBar = { settings.value = settings.value.copy(videoShowProgressBar = false) },
                    )
                }
            }
        }

        val more = description(R.string.a11y_more_actions)
        val share = description(R.string.a11y_share)
        val scrubber = description(R.string.a11y_video_progress)
        more.assertIsDisplayed()
        share.assertIsDisplayed().performTouchInput { click() }
        more.assertDoesNotExist()
        share.assertDoesNotExist()
        val restore = description(R.string.video_restore_action_rail)
        restore.assertIsDisplayed().performTouchInput { click() }
        more.assertIsDisplayed()
        restore.assertDoesNotExist()
        scrubber.assertIsDisplayed().performTouchInput { click() }
        scrubber.assertDoesNotExist()

        composeRule.runOnIdle {
            settings.value = settings.value.copy(videoShowActionRail = true, videoShowProgressBar = true, videoChromeVisible = false)
        }
        more.assertIsDisplayed().performTouchInput { click() }
        composeRule.onNodeWithText(context.getString(R.string.video_action_show)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.a11y_back_to_previous_video)).assertIsDisplayed()
        scrubber.assertDoesNotExist()
        composeRule.onNodeWithText(context.getString(R.string.video_archive_label)).assertDoesNotExist()
    }

    private fun description(label: Int) = composeRule.onNodeWithContentDescription(context.getString(label))
}
