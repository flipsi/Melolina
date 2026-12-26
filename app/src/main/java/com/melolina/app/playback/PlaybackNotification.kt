package com.melolina.app.playback

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import com.melolina.app.MainActivity
import com.melolina.app.R

/** The ongoing notification a foreground service needs. */
object PlaybackNotification {
    private const val CHANNEL_ID = "playback"
    private const val NOTIFICATION_ID = 1

    /** Posts the notification and moves [service] to the foreground. */
    fun startForeground(service: Service) {
        val nm = service.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, service.getString(R.string.notification_channel), NotificationManager.IMPORTANCE_LOW)
            )
        }
        val open = PendingIntent.getActivity(
            service, 0, Intent(service, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val builder = if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(service, CHANNEL_ID)
        } else {
            // Channels don't exist before API 26, so the plain constructor is the right one there.
            @Suppress("DEPRECATION")
            Notification.Builder(service)
        }
        val notification = builder
            .setSmallIcon(R.drawable.ic_play)
            .setContentTitle(service.getString(R.string.app_name))
            .setContentText(service.getString(R.string.notification_text))
            .setContentIntent(open)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 29) {
            service.startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            service.startForeground(NOTIFICATION_ID, notification)
        }
    }
}
