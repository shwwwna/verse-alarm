package com.bysnstudio.versealarm.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.bysnstudio.versealarm.MainActivity
import com.bysnstudio.versealarm.R
import com.bysnstudio.versealarm.ui.RingActivity

object Notifications {
    const val RINGING = 1
    private const val MISSED = 2
    private const val RING_CHANNEL = "ringing"
    private const val MISSED_CHANNEL = "missed"

    fun ringing(context: Context, session: Session): Notification {
        val ring = NotificationChannel(
            RING_CHANNEL, context.getString(R.string.channel_ringing), NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            // The service makes the noise itself.
            setSound(null, null)
            enableVibration(false)
        }
        manager(context).createNotificationChannel(ring)
        val open = PendingIntent.getActivity(
            context, 1,
            Intent(context, RingActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = NotificationCompat.Builder(context, RING_CHANNEL)
            .setSmallIcon(R.drawable.ic_alarm)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(context.getString(R.string.tap_to_open))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setOngoing(true)
            .setContentIntent(open)
            .setFullScreenIntent(open, true)
        if (session.snoozesLeft > 0) {
            val snooze = PendingIntent.getService(
                context, 2,
                Intent(context, RingService::class.java).setAction(RingService.SNOOZE),
                PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(0, context.getString(R.string.snooze), snooze)
        }
        return builder.build()
    }

    fun missed(context: Context) {
        manager(context).createNotificationChannel(
            NotificationChannel(
                MISSED_CHANNEL, context.getString(R.string.channel_missed), NotificationManager.IMPORTANCE_DEFAULT,
            ),
        )
        val open = PendingIntent.getActivity(
            context, 3, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        manager(context).notify(
            MISSED,
            NotificationCompat.Builder(context, MISSED_CHANNEL)
                .setSmallIcon(R.drawable.ic_alarm)
                .setContentTitle(context.getString(R.string.missed_alarm))
                .setContentText(context.getString(R.string.missed_alarm_text))
                .setContentIntent(open)
                .setAutoCancel(true)
                .build(),
        )
    }

    private fun manager(context: Context) = context.getSystemService(NotificationManager::class.java)
}
