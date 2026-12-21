package com.futureape.kanleme.ui.screens

import com.futureape.kanleme.data.settings.AppSettings
import com.futureape.kanleme.data.settings.PhotoCleanMode
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoCleanRuntimePolicyTest {
    @Test
    fun normalModeFollowsImmersiveBackgroundSwitch() {
        assertTrue(AppSettings().toPhotoCleanRuntimePolicy().showImmersiveBackground)
        assertFalse(AppSettings(immersiveBackground = false).toPhotoCleanRuntimePolicy().showImmersiveBackground)
    }

    @Test
    fun diagnosticModeShowsDiagnosticsAndRetainsTheVisuals() {
        val policy = AppSettings(photoCleanMode = PhotoCleanMode.DIAGNOSTIC).toPhotoCleanRuntimePolicy()

        assertTrue(policy.showImmersiveBackground)
        assertTrue(policy.animateEntry)
        assertTrue(policy.showDiagnostics)
    }

    @Test
    fun performanceModeDisablesExpensiveVisuals() {
        val policy = AppSettings(photoCleanMode = PhotoCleanMode.PERFORMANCE).toPhotoCleanRuntimePolicy()

        assertFalse(policy.showImmersiveBackground)
        assertFalse(policy.animateEntry)
        assertFalse(policy.showDiagnostics)
    }
}
