package com.developer.anchor.vpn

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import com.developer.anchor.InterventionActivity
import com.developer.anchor.browser.BrowserBridge

object InterventionLauncher {
    fun show(context: Context, host: String, leaveBrowser: Boolean) {
        if (!InterventionSignals.gate.shouldLaunch()) return
        val app = context.applicationContext
        Handler(Looper.getMainLooper()).post {
            if (leaveBrowser) {
                // Leave the page before Anchor opens. Back is only pressed while
                // the browser is still the active window, so it does not close Anchor.
                BrowserBridge.leaveListedPage()
            }
            AnchorNotifications.postIntervention(app, host)
            val intent = Intent(app, InterventionActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(InterventionActivity.EXTRA_HOST, host)
                putExtra(InterventionActivity.EXTRA_PRACTICE, false)
            }
            try {
                app.startActivity(intent)
            } catch (_: Exception) {
                // The notification stays, and a tap on it opens the pause.
            }
        }
    }
}
