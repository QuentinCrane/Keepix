package com.futureape.kanleme.ui.screens

import android.graphics.Rect
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry

internal fun enterSystemDirectory(name: String): Boolean {
    if (!clickNativeText(name)) return false
    val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
    val deadline = SystemClock.uptimeMillis() + 15_000
    while (SystemClock.uptimeMillis() < deadline) {
        val entries = automation.rootInActiveWindow?.findAccessibilityNodeInfosByText(name).orEmpty()
        if (entries.any {
            it.isVisibleToUser && it.text.toString().equals(name, ignoreCase = true) &&
                it.viewIdResourceName?.endsWith("/breadcrumb_text") == true
        }) return true
        SystemClock.sleep(100)
    }
    return false
}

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
