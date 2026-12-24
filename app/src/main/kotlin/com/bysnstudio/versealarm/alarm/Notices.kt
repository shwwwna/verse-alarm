package com.bysnstudio.versealarm.alarm

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.text.format.DateFormat
import androidx.core.app.NotificationCompat
import com.bysnstudio.versealarm.R
import com.bysnstudio.versealarm.app
import java.util.Date

object Notices {
    const val RINGING_ID = 1
    private const val MISSED_ID = 1_000_000
    private const val SNOOZED_ID = 2_000_000
    const val RINGING = "ringing"
    private const val INFO = "info"

    fun createChannels(context: Context) {
        val ringing = NotificationChannel(RINGING, "Ringing alarm", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Opens the alarm over the lock screen. If this is off, you hear the alarm but don't see it."
            // Ringer plays the sound and vibrates.
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        val info = NotificationChannel(INFO, "Snoozed and missed alarms", NotificationManager.IMPORTANCE_DEFAULT)
            .apply { setSound(null, null) }
        manager(context).createNotificationChannels(listOf(ringing, info))
    }

    fun ringing(context: Context, alarm: Alarm): Notification {
        val open = PendingIntent.getActivity(context, 1, RingActivity.intent(context), FLAGS)
        val b = base(context, RINGING)
            .setContentTitle(alarm.label.ifBlank { "Alarm" })
            .setContentText(if (alarm.verse) "Tap to finish the verse" else "Tap to stop")
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setOngoing(true)
            .setContentIntent(open)
            .setFullScreenIntent(open, true)
            .setDeleteIntent(service(context, RingService.SHOW))
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        if (context.app.ringer.canSnooze(alarm)) b.addAction(0, "Snooze 5 min", service(context, RingService.SNOOZE))
        return b.build()
    }

    fun snoozed(context: Context, alarm: Alarm) {
        val until = alarm.snoozeUntil ?: return
        post(
            context, SNOOZED_ID + alarm.id,
            base(context, INFO).setContentTitle("Snoozed until ${clock(context, until)}")
                .setContentText(alarm.label.ifBlank { "Tap to see your alarms" })
                .setTimeoutAfter(SNOOZE_MS),
        )
    }

    fun cancelSnoozed(context: Context, id: Int) = manager(context).cancel(SNOOZED_ID + id)

    fun missed(context: Context, alarm: Alarm, at: Long, poweredOff: Boolean) {
        val why = if (poweredOff) "The phone was off or the app was stopped." else "It rang for 15 minutes with no answer."
        post(
            context, MISSED_ID + alarm.id,
            base(context, INFO).setContentTitle("Missed alarm, ${clock(context, at)}")
                .setContentText(listOf(alarm.label, why).filter { it.isNotBlank() }.joinToString(". ")),
        )
    }

    private fun base(context: Context, channel: String) = NotificationCompat.Builder(context, channel)
        .setSmallIcon(R.drawable.ic_alarm)
        .setColor(context.getColor(R.color.icon_background))
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setContentIntent(openApp(context))
        .setAutoCancel(true)

    // Without the notification permission this does nothing, and the setup screen says so.
    @SuppressLint("MissingPermission")
    private fun post(context: Context, id: Int, b: NotificationCompat.Builder) = manager(context).notify(id, b.build())

    private fun service(context: Context, action: String) = PendingIntent.getService(
        context, 2, Intent(context, RingService::class.java).setAction(action), FLAGS,
    )

    private fun manager(context: Context) = context.getSystemService(NotificationManager::class.java)
    private const val FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
}

fun clock(context: Context, at: Long): String = DateFormat.getTimeFormat(context).format(Date(at))
