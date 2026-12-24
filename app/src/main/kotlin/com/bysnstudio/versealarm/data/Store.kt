package com.bysnstudio.versealarm.data

import android.content.Context
import com.bysnstudio.versealarm.alarm.Alarm
import com.bysnstudio.versealarm.alarm.Session
import java.time.DayOfWeek
import org.json.JSONArray
import org.json.JSONObject

/** Alarms live in device-protected storage, so they can be read after a reboot before unlocking. */
class Store(context: Context) {
    private val prefs = context.createDeviceProtectedStorageContext()
        .getSharedPreferences("alarms", Context.MODE_PRIVATE)

    fun alarms(): List<Alarm> {
        val array = JSONArray(prefs.getString("alarms", "[]"))
        return (0 until array.length()).map { array.getJSONObject(it).toAlarm() }
    }

    fun alarm(id: Int) = alarms().firstOrNull { it.id == id }

    fun put(alarm: Alarm) = save(alarms().filterNot { it.id == alarm.id } + alarm)

    fun remove(id: Int) = save(alarms().filterNot { it.id == id })

    fun newId(): Int {
        val id = prefs.getInt("lastId", 0) + 1
        prefs.edit().putInt("lastId", id).commit()
        return id
    }

    var session: Session?
        get() = prefs.getString("session", null)?.let { JSONObject(it).toSession() }
        set(value) {
            prefs.edit().putString("session", value?.toJson()?.toString()).commit()
        }

    /** The phone's alarm volume before we changed it, to put back afterwards. */
    var volumeBefore: Int?
        get() = prefs.getInt("volumeBefore", -1).takeIf { it >= 0 }
        set(value) {
            prefs.edit().putInt("volumeBefore", value ?: -1).commit()
        }

    // commit, not apply: the process can be killed straight after a broadcast.
    private fun save(alarms: List<Alarm>) {
        val sorted = alarms.sortedWith(compareBy({ it.hour }, { it.minute }, { it.id }))
        prefs.edit().putString("alarms", JSONArray(sorted.map { it.toJson() }).toString()).commit()
    }
}

private fun Alarm.toJson() = JSONObject()
    .put("id", id).put("hour", hour).put("minute", minute)
    .put("days", JSONArray(days.map { it.value }))
    .put("enabled", enabled).put("volume", volume)
    .putOpt("nextAt", nextAt)

private fun JSONObject.toAlarm(): Alarm {
    val days = getJSONArray("days")
    return Alarm(
        id = getInt("id"),
        hour = getInt("hour"),
        minute = getInt("minute"),
        days = (0 until days.length()).map { DayOfWeek.of(days.getInt(it)) }.toSet(),
        enabled = getBoolean("enabled"),
        volume = getInt("volume"),
        nextAt = if (has("nextAt")) getLong("nextAt") else null,
    )
}

private fun Session.toJson() = JSONObject()
    .put("alarmId", alarmId).put("volume", volume).put("startedAt", startedAt)
    .put("snoozesUsed", snoozesUsed).putOpt("snoozedUntil", snoozedUntil)

private fun JSONObject.toSession() = Session(
    alarmId = getInt("alarmId"),
    volume = getInt("volume"),
    startedAt = getLong("startedAt"),
    snoozesUsed = getInt("snoozesUsed"),
    snoozedUntil = if (has("snoozedUntil")) getLong("snoozedUntil") else null,
)
