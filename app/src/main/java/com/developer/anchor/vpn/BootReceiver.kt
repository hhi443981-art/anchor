package com.developer.anchor.vpn

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.util.Log
import androidx.core.content.ContextCompat
import com.developer.anchor.AnchorApp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Starts the DNS filter again after boot when protection was left on.
 * The preference is read synchronously when it has been mirrored, so the start
 * happens while Android still allows a foreground service from this broadcast.
 * If the system refuses the start, Anchor posts a notification and turns the
 * filter on when the app is opened. The stored day count is not touched.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED &&
            action != ACTION_QUICKBOOT &&
            action != ACTION_HTC_QUICKBOOT
        ) {
            return
        }
        val app = context.applicationContext as? AnchorApp ?: return
        val known = app.store.protectionEnabledForBoot()
        if (known == false) return
        if (known == true) {
            when (bootStart(protectionEnabled = true, vpnPermissionGranted = vpnGranted(context))) {
                BootStart.Skip -> Unit
                BootStart.NeedsUser -> AnchorNotifications.postFilterNeedsOpen(context)
                BootStart.StartService -> {
                    if (startFilter(context)) AnchorNotifications.postFilterNeedsOpen(context)
                }
            }
            return
        }

        val pending = goAsync()
        Thread {
            try {
                val enabled = runBlocking {
                    withTimeoutOrNull(8_000) { app.store.settings.first().protectionEnabled } ?: false
                }
                when (bootStart(enabled, vpnGranted(context))) {
                    BootStart.Skip -> Unit
                    BootStart.NeedsUser -> AnchorNotifications.postFilterNeedsOpen(context)
                    BootStart.StartService -> {
                        if (startFilter(context)) AnchorNotifications.postFilterNeedsOpen(context)
                    }
                }
            } catch (error: Exception) {
                Log.w(TAG, "boot start failed", error)
                AnchorNotifications.postFilterNeedsOpen(context)
            } finally {
                pending.finish()
            }
        }.start()
    }

    companion object {
        private const val TAG = "Anchor"
        private const val ACTION_QUICKBOOT = "android.intent.action.QUICKBOOT_POWERON"
        private const val ACTION_HTC_QUICKBOOT = "com.htc.intent.action.QUICKBOOT_POWERON"

        internal fun vpnGranted(context: Context): Boolean = VpnService.prepare(context) == null

        /** True when Android refused the background start and the user has to open Anchor. */
        internal fun startFilter(context: Context): Boolean {
            return try {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, AnchorVpnService::class.java),
                )
                false
            } catch (error: RuntimeException) {
                Log.w(TAG, "foreground start was not allowed", error)
                true
            }
        }
    }
}
