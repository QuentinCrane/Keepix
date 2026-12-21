package com.futureape.kanleme.ui.components

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveLayoutTest {
    @Test
    fun navigationFollowsWindowSizeAcrossRotationAndSplitScreen() {
        assertTrue(usesNavigationRail(1280.dp, 800.dp))
        assertTrue(usesNavigationRail(800.dp, 1280.dp))
        assertTrue(usesNavigationRail(600.dp, 840.dp))
        assertFalse(usesNavigationRail(599.dp, 840.dp))
        assertFalse(usesNavigationRail(390.dp, 844.dp))
        assertFalse(usesNavigationRail(900.dp, 320.dp))
    }

    @Test
    fun photoControlsUseAvailableSpaceAfterInsets() {
        assertTrue(useSideControls(1200.dp, 760.dp))
        assertTrue(useSideControls(808.dp, 540.dp))
        assertTrue(useSideControls(640.dp, 340.dp))
        assertFalse(useSideControls(720.dp, 1120.dp))
        assertFalse(useSideControls(358.dp, 716.dp))
    }

    @Test
    fun favoriteColumnChoicesGrowWithAvailableWidth() {
        assertEquals(2 to 3, favoriteColumnOptions(346.dp))
        assertEquals(3 to 5, favoriteColumnOptions(756.dp))
        assertEquals(5 to 8, favoriteColumnOptions(1136.dp))
    }
}
