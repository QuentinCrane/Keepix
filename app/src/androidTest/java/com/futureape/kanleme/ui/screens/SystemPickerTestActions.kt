package com.futureape.kanleme.ui.screens

import android.graphics.Rect
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry

internal fun clickNativeText(vararg labels: String): Boolean {
    val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
    val deadline = SystemClock.uptimeMillis() + 20_000
    while (SystemClock.uptimeMillis() < deadline) {
        val root = automation.rootInActiveWindow
        if (root != null) {
            for (label in labels) {
                val node = root.findAccessibilityNodeInfosByText(label).firstOrNull {
                    it.isVisibleToUser && it.isEnabled && it.text.toString().equals(label, ignoreCase = true)
                } ?: continue
                // DocumentsUI handles folder taps on its RecyclerView, even when the row
                // and all its accessibility ancestors report isClickable = false.
                val bounds = Rect()
                node.getBoundsInScreen(bounds)
                if (bounds.isEmpty) continue
                val tap = "input tap " + bounds.centerX() + " " + bounds.centerY()
                ParcelFileDescriptor.AutoCloseInputStream(automation.executeShellCommand(tap)).use { it.readBytes() }
                return true
            }
        }
        SystemClock.sleep(100)
    }
    return false
}
