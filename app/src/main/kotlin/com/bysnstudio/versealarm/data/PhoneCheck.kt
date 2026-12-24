package com.bysnstudio.versealarm.data

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import com.bysnstudio.versealarm.alarm.Notices

enum class Check { NOTIFICATIONS, FULL_SCREEN, EXACT, BATTERY, SILENCED }

/** Settings on this phone that can stop an alarm from ringing, or from being seen. */
object PhoneCheck {
    /** Each check that applies to this Android version, and whether it's fine. */
    fun run(context: Context): Map<Check, Boolean> = buildMap {
        val notices = context.getSystemService(NotificationManager::class.java)
        val channel = notices.getNotificationChannel(Notices.RINGING)
        put(
            Check.NOTIFICATIONS,
            notices.areNotificationsEnabled() && (channel == null || channel.importance >= NotificationManager.IMPORTANCE_HIGH),
        )
        if (Build.VERSION.SDK_INT >= 34) put(Check.FULL_SCREEN, notices.canUseFullScreenIntent())
        if (Build.VERSION.SDK_INT in 31..32) {
            put(Check.EXACT, context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms())
        }
        put(Check.BATTERY, context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName))
        // "Total silence" mutes alarms as well.
        if (notices.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_NONE) put(Check.SILENCED, false)
    }

    /** Phones that stop background apps unless told not to, beyond what Android itself can report. */
    val needsAutostart = Build.MANUFACTURER.lowercase() in
        setOf("xiaomi", "redmi", "poco", "oppo", "realme", "oneplus", "vivo", "iqoo", "samsung", "huawei", "honor", "tecno", "infinix", "itel")

    fun openFix(context: Context, check: Check) {
        val pkg = Uri.parse("package:${context.packageName}")
        val fix = when (check) {
            Check.NOTIFICATIONS ->
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            Check.FULL_SCREEN -> Intent("android.settings.MANAGE_APP_USE_FULL_SCREEN_INTENT", pkg)
            Check.EXACT -> Intent("android.settings.REQUEST_SCHEDULE_EXACT_ALARM", pkg)
            Check.BATTERY -> Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg)
            Check.SILENCED -> Intent("android.settings.ZEN_MODE_SETTINGS")
        }
        try {
            context.startActivity(fix)
        } catch (e: ActivityNotFoundException) {
            openAppInfo(context)
        }
    }

    fun openAppInfo(context: Context) = context.startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")),
    )
}
