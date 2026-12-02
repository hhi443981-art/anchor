package com.developer.anchor.domain

/**
 * Android cannot grant "appear over other apps" silently.
 * Open the system screen once when it is missing. Coming back without it,
 * or turning it off later, does not open that screen again during this visit.
 * The pause window needs the permission. The DNS filter does not.
 */
data class OverlayGuidance(
    val openSystemScreen: Boolean,
    val pauseWillNotAppear: Boolean,
)

fun overlayGuidance(granted: Boolean, promptedThisVisit: Boolean): OverlayGuidance {
    if (granted) {
        return OverlayGuidance(openSystemScreen = false, pauseWillNotAppear = false)
    }
    return OverlayGuidance(
        openSystemScreen = !promptedThisVisit,
        pauseWillNotAppear = true,
    )
}
