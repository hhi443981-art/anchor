package com.jimmyyung.anchor.domain

/**
 * How Anchor leaves a listed page that is already on screen.
 * Closing the tab is the strongest step the accessibility service can take.
 * Replacing the address with a blank page is next. Back is the fallback when
 * the browser is the active window and neither of those is available.
 * Anchor does not read the page.
 */
enum class LeaveStep {
    CloseTab,
    ReplaceWithBlank,
    Back,
}

const val BLANK_PAGE = "about:blank"

fun leaveSteps(
    closeTabAvailable: Boolean,
    addressBarWritable: Boolean,
    listedHostShown: Boolean,
): List<LeaveStep> {
    if (!listedHostShown) return emptyList()
    if (closeTabAvailable) return listOf(LeaveStep.CloseTab)
    if (addressBarWritable) return listOf(LeaveStep.ReplaceWithBlank)
    return listOf(LeaveStep.Back)
}

/** What to try if the preferred step could not be performed. */
fun leaveFallback(failed: LeaveStep, addressBarWritable: Boolean): LeaveStep? = when (failed) {
    LeaveStep.CloseTab -> if (addressBarWritable) LeaveStep.ReplaceWithBlank else LeaveStep.Back
    LeaveStep.ReplaceWithBlank -> LeaveStep.Back
    LeaveStep.Back -> null
}

private val closeTabLabel = Regex("""(?i)^close (this )?tab\b""")
private val closeWord = Regex("""(?i)^close\b""")

/**
 * True for a browser-chrome control that closes the current tab.
 * A bare "Close" is not enough, unless the view id itself is a tab-close control.
 */
fun isCloseTabControl(viewId: String?, contentDescription: String?, text: String?): Boolean {
    val id = viewId?.lowercase().orEmpty()
    val idSaysCloseTab = id.contains("close_tab") ||
        id.contains("tab_close") ||
        id.contains("closetab") ||
        (id.contains("tab") && (id.contains("close") || id.contains("dismiss")))
    if (idSaysCloseTab) return true
    val label = listOfNotNull(contentDescription, text).joinToString(" ").trim()
    if (label.isEmpty()) return false
    if (closeTabLabel.containsMatchIn(label)) return true
    return id.contains("tab") && closeWord.containsMatchIn(label)
}
