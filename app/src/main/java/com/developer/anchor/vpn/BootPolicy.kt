package com.developer.anchor.vpn

enum class BootStart {
    StartService,
    Skip,
    NeedsUser,
}

/**
 * Protection comes back after a restart only when the user left it on and
 * Android still has the VPN consent. Otherwise Anchor asks them to open the app
 * rather than pretending the filter is running.
 */
fun bootStart(protectionEnabled: Boolean, vpnPermissionGranted: Boolean): BootStart {
    if (!protectionEnabled) return BootStart.Skip
    if (!vpnPermissionGranted) return BootStart.NeedsUser
    return BootStart.StartService
}

/**
 * Opening Anchor starts the filter again when protection was left on and this
 * process has not already tried. A running or in-flight filter is left alone,
 * so turning it off is not undone.
 */
fun shouldRestoreProtection(
    protectionEnabled: Boolean,
    running: Boolean,
    starting: Boolean,
    alreadyTried: Boolean,
): Boolean = protectionEnabled && !running && !starting && !alreadyTried

fun isBackgroundStartBlocked(error: Throwable): Boolean {
    var current: Throwable? = error
    while (current != null) {
        val name = current.javaClass.name
        if (name == "android.app.ForegroundServiceStartNotAllowedException") return true
        if (current is SecurityException || current is IllegalStateException) return true
        current = current.cause
    }
    return false
}
