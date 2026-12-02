package com.jimmyyung.anchor.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.jimmyyung.anchor.InterventionActivity
import com.jimmyyung.anchor.MainActivity
import com.jimmyyung.anchor.R

object AnchorNotifications {
    const val PROTECTION_ID = 41
    const val INTERVENTION_ID = 42
    const val RESTART_ID = 43
    const val CHANNEL_PROTECTION = "anchor_protection"
    const val CHANNEL_INTERVENTION = "anchor_pause"

    fun ensure(context: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val manager = context.getSystemService(NotificationManager::class.java)
        val protection = NotificationChannel(
            CHANNEL_PROTECTION,
            context.getString(R.string.protection_channel),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = context.getString(R.string.protection_channel_desc)
            setShowBadge(false)
        }
        val pause = NotificationChannel(
            CHANNEL_INTERVENTION,
            context.getString(R.string.intervention_channel),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.intervention_channel_desc)
            setShowBadge(false)
        }
        manager.createNotificationChannel(protection)
        manager.createNotificationChannel(pause)
    }

    fun protection(context: Context, stopIntent: PendingIntent): Notification {
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(context, CHANNEL_PROTECTION)
            .setSmallIcon(R.drawable.ic_stat_anchor)
            .setContentTitle(context.getString(R.string.protection_notification_title))
            .setContentText(context.getString(R.string.protection_notification_text))
            .setContentIntent(open)
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .addAction(0, context.getString(R.string.turn_off), stopIntent)
            .build()
    }

    fun postIntervention(context: Context, host: String) {
        ensure(context)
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
            .setContentTitle(context.getString(R.string.intervention_notification_title))
            .setContentText(context.getString(R.string.intervention_notification_text, host))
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

    fun postFilterNeedsOpen(context: Context) {
        ensure(context)
        val open = PendingIntent.getActivity(
            context,
            4,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_INTERVENTION)
            .setSmallIcon(R.drawable.ic_stat_anchor)
            .setContentTitle(context.getString(R.string.restart_notification_title))
            .setContentText(context.getString(R.string.restart_notification_text))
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
}
