package com.futureape.kanleme.data.settings

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FolderRulesTest {
    @Test
    fun folderExclusionRespectsTheConfirmedPathBoundary() {
        val rules = setOf("Pictures/Exports/")
        assertTrue(isExcludedFolder("Pictures/Exports", rules))
        assertTrue(isExcludedFolder("/Pictures\\Exports\\2026/", rules))
        assertFalse(isExcludedFolder("Pictures/Exports2/", rules))
        assertFalse(isExcludedFolder("DCIM/Exports/", rules))
        assertFalse(isExcludedFolder("Backup/Pictures/Exports/", rules))
        assertTrue(isExcludedFolder("DCIM/Camera/", setOf("camera")))
        assertFalse(isExcludedFolder("DCIM/Camera/", setOf("Camera/")))
        assertFalse(isExcludedFolder(null, rules))
        assertFalse(isExcludedFolder("DCIM/", setOf("/", "")))
    }
}
