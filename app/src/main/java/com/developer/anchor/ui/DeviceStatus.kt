package com.developer.anchor.ui

import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.developer.anchor.browser.AnchorAccessibilityService

data class DeviceStatus(
    val accessibilityOn: Boolean,
    val overlayOn: Boolean,
    val notificationsOn: Boolean,
    val privateDnsOff: Boolean,
    val fullScreenIntentOn: Boolean,
)

fun readDeviceStatus(context: Context): DeviceStatus {
    return DeviceStatus(
        accessibilityOn = accessibilityEnabled(context),
        overlayOn = Settings.canDrawOverlays(context),
        notificationsOn = notificationsGranted(context),
        privateDnsOff = privateDnsIsOff(context),
        fullScreenIntentOn = fullScreenIntentAllowed(context),
    )
}

fun openAccessibilitySettings(context: Context) {
    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
}

fun openOverlaySettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
        Uri.parse("package:${context.packageName}"),
    )
    context.startActivity(intent)
}

fun openAppDetails(context: Context) {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.parse("package:${context.packageName}"),
    )
    context.startActivity(intent)
}

fun openPrivateDnsSettings(context: Context) {
    val hidden = Intent("android.settings.PRIVATE_DNS_SETTINGS")
    try {
        context.startActivity(hidden)
    } catch (_: Exception) {
        try {
            context.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS))
        } catch (_: Exception) {
            context.startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }
}

fun openFullScreenIntentSettings(context: Context) {
    if (Build.VERSION.SDK_INT < 34) return
    val intent = Intent(
        Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
        Uri.parse("package:${context.packageName}"),
    )
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
        openAppDetails(context)
    }
}

private fun accessibilityEnabled(context: Context): Boolean {
    val manager = context.getSystemService(AccessibilityManager::class.java)
    if (manager?.isEnabled != true) return false
    val setting = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
    ) ?: return false
    val expected = AnchorAccessibilityService::class.java.name
    return setting.split(':').any { raw ->
        val component = ComponentName.unflattenFromString(raw) ?: return@any false
        component.packageName == context.packageName && component.className == expected
    }
}

private fun notificationsGranted(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < 33) return true
    return ContextCompat.checkSelfPermission(
        context,
        android.Manifest.permission.POST_NOTIFICATIONS,
    ) == PackageManager.PERMISSION_GRANTED
}

private fun privateDnsIsOff(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < 28) return true
    return try {
        val mode = Settings.Global.getString(context.contentResolver, "private_dns_mode")
        mode.isNullOrEmpty() || mode == "off"
    } catch (_: SecurityException) {
        true
    }
}

private fun fullScreenIntentAllowed(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < 34) return true
    return context.getSystemService(android.app.NotificationManager::class.java).canUseFullScreenIntent()
}
