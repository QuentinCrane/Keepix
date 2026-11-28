package com.futureape.kanleme.ui.screens

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.UiAutomation
import android.graphics.Rect
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.platform.app.InstrumentationRegistry

internal fun enterSystemDirectory(vararg path: String): Boolean {
    val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
    val deadline = SystemClock.uptimeMillis() + 20_000
    val info = automation.serviceInfo
    if (info.flags and AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS == 0) {
        info.flags = info.flags or AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS
        automation.serviceInfo = info
    }
    var lastFolder = ""
    while (SystemClock.uptimeMillis() < deadline) {
        val root = automation.rootInActiveWindow
        val picker = root?.packageName?.toString()
        if (root == null || picker?.endsWith(".documentsui") != true) {
            SystemClock.sleep(100)
            continue
        }
        val breadcrumbs = root.findAccessibilityNodeInfosByViewId(picker + ":id/breadcrumb_text")
        lastFolder = breadcrumbs.lastOrNull()?.text.toString()
        val current = path.indexOf(lastFolder)
        if (current == path.lastIndex) return true
        if (current == -1) {
            // The picker may restore its previous location instead of honoring EXTRA_INITIAL_URI.
            val ancestor = breadcrumbs.lastOrNull { path.contains(it.text.toString()) }
            if (ancestor != null) {
                if (!ancestor.performAction(AccessibilityNodeInfo.ACTION_CLICK)) tapNativeNode(ancestor)
                SystemClock.sleep(250)
                continue
            }
        }
        val name = path[current + 1]
        val target = root.findAccessibilityNodeInfosByViewId("android:id/title")
            .firstOrNull { it.text.toString() == name }
        if (target == null) {
            SystemClock.sleep(100)
            continue
        }
        // DocumentsUI intercepts touch in its RecyclerView. Follow the same focus
        // path as a keyboard user, in either the grid or the list layout.
        val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        val focusedLabel = focused?.findAccessibilityNodeInfosByViewId("android:id/title")?.firstOrNull()
        val key = if (focusedLabel == null) {
            "DPAD_DOWN"
        } else {
            val from = Rect().also(focusedLabel::getBoundsInScreen)
            val to = Rect().also(target::getBoundsInScreen)
            when {
                focusedLabel.text.toString() == name -> "ENTER"
                to.bottom <= from.top -> "DPAD_UP"
                to.top >= from.bottom -> "DPAD_DOWN"
                to.centerX() < from.centerX() -> "DPAD_LEFT"
                else -> "DPAD_RIGHT"
            }
        }
        automation.runInput("keyevent " + key)
        SystemClock.sleep(200)
    }
    Log.w("SystemPickerTest", "Could not navigate from " + lastFolder + " to " + path.joinToString("/"))
    return false
}

private fun UiAutomation.runInput(arguments: String) {
    ParcelFileDescriptor.AutoCloseInputStream(executeShellCommand("input " + arguments)).use { it.readBytes() }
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
                if (node.performAction(AccessibilityNodeInfo.ACTION_CLICK) || tapNativeNode(node) != null) return true
            }
        }
        SystemClock.sleep(100)
    }
    return false
}

private fun tapNativeNode(node: AccessibilityNodeInfo): Rect? {
    val bounds = Rect()
    node.getBoundsInScreen(bounds)
    if (bounds.isEmpty) return null
    val tap = "tap " + bounds.centerX() + " " + bounds.centerY()
    val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
    automation.runInput(tap)
    return bounds
}
