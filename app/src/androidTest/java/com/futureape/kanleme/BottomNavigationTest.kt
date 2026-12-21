package com.futureape.kanleme

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.LayoutDirection
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.futureape.kanleme.ui.components.FloatingGlassNav
import com.futureape.kanleme.ui.components.LocalMorphAnimationsEnabled
import com.futureape.kanleme.ui.components.MorphMotion
import com.futureape.kanleme.ui.navigation.Destinations
import com.futureape.kanleme.ui.navigation.NavigationContract
import com.futureape.kanleme.ui.navigation.primaryTabEnter
import com.futureape.kanleme.ui.navigation.primaryTabPopExit
import com.futureape.kanleme.ui.navigation.selectPrimaryDestination
import com.futureape.kanleme.ui.theme.KanlemeTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BottomNavigationTest {
    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var navController: NavHostController

    @Test
    fun videosCanSwitchToProfileAndBackWithoutLosingProfileState() {
        setContent()

        tapTab("影片")
        composeRule.onNodeWithText("Video screen").assertIsDisplayed()
        tapTab("我的")
        composeRule.onNodeWithText("Profile 0").performTouchInput { click() }
        tapTab("影片")
        composeRule.onNodeWithText("Video screen").assertIsDisplayed()
        tapTab("我的")
        composeRule.onNodeWithText("Profile 1").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("我的").assertIsSelected()
        tapTab("照片")
        composeRule.onNodeWithText("Photo screen").assertIsDisplayed()
    }

    @Test
    fun profileOpensFromAnExistingOrSavedStackWithVideosAboveIt() {
        setContent()
        composeRule.runOnIdle {
            navController.navigate(Destinations.ME)
            navController.navigate(Destinations.VIDEO)
        }
        tapTab("我的")
        composeRule.onNodeWithText("Profile 0").assertIsDisplayed()

        composeRule.runOnIdle {
            navController.navigate(Destinations.VIDEO)
            navController.popBackStack(Destinations.HOME, inclusive = false, saveState = true)
        }
        tapTab("影片")
        tapTab("我的")
        composeRule.onNodeWithText("Profile 0").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("我的").assertIsSelected()
    }

    @Test
    fun peerPagesMoveInBothDirectionsAndCanBeInterruptedByAnotherTab() {
        setContent()
        val photos = composeRule.onNodeWithText("Photo screen")
        val videos = composeRule.onNodeWithText("Video screen")
        val profile = composeRule.onNodeWithText("Profile 0")
        val center = photos.fetchSemanticsNode().boundsInRoot.center.x
        composeRule.mainClock.autoAdvance = false

        tapTab("影片")
        composeRule.mainClock.advanceTimeBy(96L)
        photos.assertExists()
        assertTrue(videos.fetchSemanticsNode().boundsInRoot.center.x > center + 1f)
        composeRule.mainClock.advanceTimeBy(MorphMotion.PageMillis.toLong())
        photos.assertDoesNotExist()
        assertEquals(center, videos.fetchSemanticsNode().boundsInRoot.center.x, 1f)

        tapTab("照片")
        composeRule.mainClock.advanceTimeBy(96L)
        photos.assertExists()
        assertTrue(videos.fetchSemanticsNode().boundsInRoot.center.x > center + 1f)
        tapTab("我的")
        composeRule.mainClock.advanceTimeBy(MorphMotion.PageMillis + 64L)
        profile.assertIsDisplayed()
        videos.assertDoesNotExist()
        photos.assertDoesNotExist()
        composeRule.onNodeWithContentDescription("我的").assertIsSelected()

        tapTab("照片")
        composeRule.mainClock.advanceTimeBy(96L)
        profile.assertExists()
        photos.assertExists()
        val outgoingCenter = profile.fetchSemanticsNode().boundsInRoot.center.x
        val incomingCenter = photos.fetchSemanticsNode().boundsInRoot.center.x
        assertTrue(outgoingCenter > center + 1f || incomingCenter < center - 1f)
        composeRule.mainClock.advanceTimeBy(MorphMotion.PageMillis.toLong())
        profile.assertDoesNotExist()
        photos.assertIsDisplayed()
    }

    @Test
    fun disabledMotionSwapsPrimaryPagesWithoutKeepingAnOutgoingPage() {
        setContent(animationsEnabled = false)
        composeRule.mainClock.autoAdvance = false

        tapTab("影片")
        composeRule.mainClock.advanceTimeBy(64L)
        composeRule.onNodeWithText("Video screen").assertIsDisplayed()
        composeRule.onNodeWithText("Photo screen").assertDoesNotExist()

        tapTab("照片")
        composeRule.mainClock.advanceTimeBy(64L)
        composeRule.onNodeWithText("Photo screen").assertIsDisplayed()
        composeRule.onNodeWithText("Video screen").assertDoesNotExist()
    }

    private fun tapTab(label: String) {
        composeRule.onNodeWithContentDescription(label).performTouchInput { click() }
    }

    private fun setContent(animationsEnabled: Boolean = true) {
        composeRule.setContent {
            KanlemeTheme {
                val controller = rememberNavController()
                SideEffect { navController = controller }
                val entry by controller.currentBackStackEntryAsState()
                val current = entry?.destination?.route ?: Destinations.HOME
                CompositionLocalProvider(LocalMorphAnimationsEnabled provides animationsEnabled) {
                    Box(Modifier.fillMaxSize()) {
                        NavHost(
                            controller,
                            startDestination = Destinations.HOME,
                            enterTransition = {
                                if (animationsEnabled) primaryTabEnter(LayoutDirection.Ltr) ?: EnterTransition.None
                                else EnterTransition.None
                            },
                            exitTransition = {
                                if (animationsEnabled) ExitTransition.KeepUntilTransitionsFinished else ExitTransition.None
                            },
                            popEnterTransition = { EnterTransition.None },
                            popExitTransition = {
                                if (animationsEnabled) primaryTabPopExit(LayoutDirection.Ltr) ?: ExitTransition.None
                                else ExitTransition.None
                            },
                        ) {
                            composable(Destinations.HOME) { CenteredTestPage { Text("Photo screen") } }
                            composable(Destinations.VIDEO) { CenteredTestPage { Text("Video screen") } }
                            composable(Destinations.ME) {
                                CenteredTestPage {
                                    var count by rememberSaveable { mutableIntStateOf(0) }
                                    TextButton(onClick = { count++ }) { Text("Profile $count") }
                                }
                            }
                        }
                        FloatingGlassNav(
                            selectedIndex = NavigationContract.primaryRoutes.indexOf(current),
                            items = listOf(
                                "照片" to Icons.Rounded.PhotoLibrary,
                                "影片" to Icons.Rounded.Movie,
                                "我的" to Icons.Rounded.Person,
                            ),
                            onSelected = { controller.selectPrimaryDestination(NavigationContract.primaryRoutes[it]) },
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CenteredTestPage(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }
}
