package com.developer.anchor.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.developer.anchor.InterventionActivity
import com.developer.anchor.MainActivity
import com.developer.anchor.R
import com.developer.anchor.domain.AppLanguage
import com.developer.anchor.domain.UiText
import com.developer.anchor.locale.AppLocale

object AnchorNotifications {
    const val PROTECTION_ID = 41
    const val INTERVENTION_ID = 42
    const val RESTART_ID = 43
    const val CHANNEL_PROTECTION = "anchor_protection"
    const val CHANNEL_INTERVENTION = "anchor_pause"

    fun ensure(context: Context, language: AppLanguage = languageOf(context)) {
        if (Build.VERSION.SDK_INT < 26) return
        val text = UiText(language)
        val manager = context.getSystemService(NotificationManager::class.java)
        val protection = NotificationChannel(
            CHANNEL_PROTECTION,
            text.protectionChannel,
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = text.protectionChannelDesc
            setShowBadge(false)
        }
        val pause = NotificationChannel(
            CHANNEL_INTERVENTION,
            text.interventionChannel,
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = text.interventionChannelDesc
            setShowBadge(false)
        }
        manager.createNotificationChannel(protection)
        manager.createNotificationChannel(pause)
    }

    fun protection(
        context: Context,
        stopIntent: PendingIntent,
        language: AppLanguage = languageOf(context),
    ): Notification {
        val text = UiText(language)
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(context, CHANNEL_PROTECTION)
            .setSmallIcon(R.drawable.ic_stat_anchor)
            .setContentTitle(text.protectionNotificationTitle)
            .setContentText(text.protectionNotificationText)
            .setContentIntent(open)
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .addAction(0, text.turnOff, stopIntent)
            .build()
    }

    fun postIntervention(context: Context, host: String, language: AppLanguage = languageOf(context)) {
        ensure(context, language)
        val text = UiText(language)
        val open = Intent(context, InterventionActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(InterventionActivity.EXTRA_HOST, host)
            putExtra(InterventionActivity.EXTRA_PRACTICE, false)
        }
        val pending = PendingIntent.getActivity(
            context,
            2,
            open,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_INTERVENTION)
            .setSmallIcon(R.drawable.ic_stat_anchor)
            .setContentTitle(text.interventionNotificationTitle)
            .setContentText(text.interventionNotificationText(host))
            .setContentIntent(pending)
            .setFullScreenIntent(pending, true)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.notify(INTERVENTION_ID, notification)
    }

    fun postFilterNeedsOpen(context: Context, language: AppLanguage = languageOf(context)) {
        ensure(context, language)
        val text = UiText(language)
        val open = PendingIntent.getActivity(
            context,
            4,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_INTERVENTION)
            .setSmallIcon(R.drawable.ic_stat_anchor)
            .setContentTitle(text.restartNotificationTitle)
            .setContentText(text.restartNotificationText)
            .setContentIntent(open)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .build()
        context.getSystemService(NotificationManager::class.java).notify(RESTART_ID, notification)
    }

    fun cancelIntervention(context: Context) {
        context.getSystemService(NotificationManager::class.java).cancel(INTERVENTION_ID)
    }

    private fun languageOf(context: Context): AppLanguage = AppLocale.resolve(context, AppLocale.peek(context))
}
