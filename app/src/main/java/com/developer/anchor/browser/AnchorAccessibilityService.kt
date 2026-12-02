package com.developer.anchor.browser

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.developer.anchor.AnchorApp
import com.developer.anchor.domain.BLANK_PAGE
import com.developer.anchor.domain.BROWSER_PACKAGES
import com.developer.anchor.domain.LeaveStep
import com.developer.anchor.domain.addressBarViewIds
import com.developer.anchor.domain.hostMatches
import com.developer.anchor.domain.isCloseTabControl
import com.developer.anchor.domain.leaveFallback
import com.developer.anchor.domain.leaveSteps
import com.developer.anchor.domain.textToHost
import com.developer.anchor.vpn.InterventionLauncher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Watches the address bar of known browsers and opens the pause when it matches a listed site.
 * Page content inside WebView is not read. Nodes are not recycled: the platform reclaims them,
 * and recycling them crashes on current Android. Nothing is sent off the phone.
 */
class AnchorAccessibilityService : AccessibilityService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val store by lazy { (application as AnchorApp).store }

    @Volatile private var rules: List<String> = emptyList()
    @Volatile private var protectionEnabled: Boolean = false
    private var lastWalkElapsed: Long = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        BrowserBridge.service = this
        val info = serviceInfo
        info.flags = info.flags or
            AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS or
            AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS or
            AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
        info.packageNames = BROWSER_PACKAGES.toTypedArray()
        serviceInfo = info
        scope.launch {
            store.settings.collect { settings ->
                rules = settings.sites
                protectionEnabled = settings.protectionEnabled
            }
        }
        scope.launch {
            val current = store.settings.first()
            rules = current.sites
            protectionEnabled = current.protectionEnabled
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || !protectionEnabled) return
        val packageName = event.packageName?.toString() ?: return
        if (packageName !in BROWSER_PACKAGES) return
        val currentRules = rules
        if (currentRules.isEmpty()) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastWalkElapsed < 300L) return
        lastWalkElapsed = now

        try {
            val host = browserRoots(event).firstNotNullOfOrNull { root ->
                val pkg = root.packageName?.toString() ?: return@firstNotNullOfOrNull null
                if (pkg !in BROWSER_PACKAGES) return@firstNotNullOfOrNull null
                findAddressHost(root, pkg)
            } ?: return
            if (currentRules.none { hostMatches(host, it) }) return
            Log.i(TAG, "Address bar matched $host")
            InterventionLauncher.show(this, host, leaveBrowser = true)
        } catch (error: Exception) {
            Log.w(TAG, "address bar walk failed", error)
        }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (BrowserBridge.service === this) BrowserBridge.service = null
        scope.cancel()
        super.onDestroy()
    }

    /**
     * Closes or leaves a tab whose address bar still shows a listed site.
     * Called when a pause opens and again when it closes, so a page that
     * already loaded does not stay available while protection is on.
     */
    fun leaveListedPage() {
        if (!protectionEnabled || rules.isEmpty()) return
        val activePackage = try {
            rootInActiveWindow?.packageName?.toString()
        } catch (_: Exception) {
            null
        }
        try {
            var pressedBack = false
            for (root in browserRoots(event = null)) {
                val pkg = root.packageName?.toString() ?: continue
                if (pkg !in BROWSER_PACKAGES) continue
                val host = findAddressHost(root, pkg) ?: continue
                if (rules.none { hostMatches(host, it) }) continue
                val writable = findAddressNode(root, pkg) != null
                val close = findNode(root, 0, intArrayOf(160)) { node ->
                    isCloseTabControl(
                        node.viewIdResourceName,
                        node.contentDescription?.toString(),
                        node.text?.toString(),
                    )
                } != null
                var step = leaveSteps(close, writable, listedHostShown = true).firstOrNull()
                while (step != null) {
                    if (step == LeaveStep.Back && pressedBack) break
                    val done = when (step) {
                        LeaveStep.CloseTab -> clickCloseTab(root)
                        LeaveStep.ReplaceWithBlank -> replaceAddress(root, pkg)
                        LeaveStep.Back -> activePackage in BROWSER_PACKAGES &&
                            performGlobalAction(GLOBAL_ACTION_BACK)
                    }
                    if (step == LeaveStep.Back && done) pressedBack = true
                    if (done) break
                    step = leaveFallback(step, writable)
                }
            }
        } catch (error: Exception) {
            Log.w(TAG, "leave page failed", error)
        }
    }

    private fun browserRoots(event: AccessibilityEvent?): List<AccessibilityNodeInfo> {
        val roots = ArrayList<AccessibilityNodeInfo>(4)
        val source = event?.source
        if (source != null && source.packageName?.toString() in BROWSER_PACKAGES) {
            roots += source
        }
        val active = try {
            rootInActiveWindow
        } catch (_: Exception) {
            null
        }
        if (active != null && active.packageName?.toString() in BROWSER_PACKAGES) {
            roots += active
        }
        val windows = try {
            windows
        } catch (_: Exception) {
            null
        }
        windows?.forEach { window ->
            val root = window.root ?: return@forEach
            if (root.packageName?.toString() in BROWSER_PACKAGES) roots += root
        }
        return roots
    }

    private fun findAddressHost(root: AccessibilityNodeInfo, packageName: String): String? {
        val node = findAddressNode(root, packageName) ?: return walkToolbar(root, depth = 0, budget = intArrayOf(80))
        return hostFrom(node) ?: walkToolbar(root, depth = 0, budget = intArrayOf(80))
    }

    private fun findAddressNode(root: AccessibilityNodeInfo, packageName: String): AccessibilityNodeInfo? {
        for (id in addressBarViewIds(packageName)) {
            val nodes = try {
                root.findAccessibilityNodeInfosByViewId(id)
            } catch (_: Exception) {
                null
            } ?: continue
            val found = nodes.firstOrNull { hostFrom(it) != null || it.isEditable }
            if (found != null) return found
        }
        return null
    }

    private fun walkToolbar(node: AccessibilityNodeInfo, depth: Int, budget: IntArray): String? {
        if (budget[0] <= 0 || depth > 8) return null
        budget[0]--
        val className = node.className?.toString().orEmpty()
        if (className.contains("WebView", ignoreCase = true)) return null
        val viewId = node.viewIdResourceName?.lowercase().orEmpty()
        if (BAR_HINTS.any { viewId.contains(it) }) {
            val host = hostFrom(node)
            if (host != null) return host
        }
        for (index in 0 until node.childCount) {
            if (budget[0] <= 0) return null
            val child = node.getChild(index) ?: continue
            val found = walkToolbar(child, depth + 1, budget)
            if (found != null) return found
        }
        return null
    }

    private fun clickCloseTab(root: AccessibilityNodeInfo): Boolean {
        val node = findNode(root, 0, intArrayOf(160)) {
            isCloseTabControl(it.viewIdResourceName, it.contentDescription?.toString(), it.text?.toString())
        } ?: return false
        if (node.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
        return node.parent?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
    }

    private fun replaceAddress(root: AccessibilityNodeInfo, packageName: String): Boolean {
        val node = findAddressNode(root, packageName) ?: return false
        val args = Bundle()
        args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, BLANK_PAGE)
        if (!node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) return false
        if (Build.VERSION.SDK_INT >= 30) {
            node.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
        }
        val go = findNode(root, 0, intArrayOf(40)) { candidate ->
            val id = candidate.viewIdResourceName?.lowercase().orEmpty()
            val label = candidate.contentDescription?.toString()?.trim().orEmpty()
            id.endsWith("action_go") || id.contains("url_bar_action") || label.equals("Go", ignoreCase = true)
        }
        go?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        return true
    }

    private fun findNode(
        node: AccessibilityNodeInfo,
        depth: Int,
        budget: IntArray,
        predicate: (AccessibilityNodeInfo) -> Boolean,
    ): AccessibilityNodeInfo? {
        if (budget[0] <= 0 || depth > 12) return null
        budget[0]--
        val className = node.className?.toString().orEmpty()
        if (className.contains("WebView", ignoreCase = true)) return null
        if (predicate(node)) return node
        for (index in 0 until node.childCount) {
            if (budget[0] <= 0) return null
            val child = node.getChild(index) ?: continue
            val found = findNode(child, depth + 1, budget, predicate)
            if (found != null) return found
        }
        return null
    }

    private fun hostFrom(node: AccessibilityNodeInfo): String? {
        return textToHost(node.text?.toString()) ?: textToHost(node.contentDescription?.toString())
    }

    companion object {
        private const val TAG = "Anchor"
        private val BAR_HINTS = listOf("url", "omnibar", "address", "location")
    }
}
