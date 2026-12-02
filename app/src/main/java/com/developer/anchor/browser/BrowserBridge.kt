package com.developer.anchor.browser

import android.accessibilityservice.AccessibilityService

object BrowserBridge {
    @Volatile var service: AccessibilityService? = null

    /**
     * Leaves a listed page that is already open: close the tab, replace the
     * address with a blank page, or step back. Does nothing when the browser
     * is not showing a listed site. Safe to call while Anchor is in front,
     * because Back is only used when the browser itself is the active window.
     */
    fun leaveListedPage() {
        (service as? AnchorAccessibilityService)?.leaveListedPage()
    }
}
