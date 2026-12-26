package com.bysnstudio.versealarm.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bysnstudio.versealarm.alarm.Alarm
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/** An alarm that is ringing right now, saved so a crash or restart can pick it up again. */
data class RingRecord(
    val alarmId: Int,
    val startedAt: Long,
    /** Skip the puzzle and offer a plain Stop button, because the app crashed while ringing. */
    val plain: Boolean = false,
    /** The phone's own alarm volume, to put back afterwards. */
    val restoreVolume: Int? = null,
)

/** Readable before the first unlock after a reboot, unlike normal app storage. */
fun Context.earlyStorage(): Context = createDeviceProtectedStorageContext()

/** Alarms, saved in storage that can be read before the first unlock. Use from the main thread only. */
class AlarmStore(context: Context) {
    private val prefs: SharedPreferences = context.earlyStorage().getSharedPreferences("alarms", Context.MODE_PRIVATE)

    var alarms: List<Alarm> by mutableStateOf(read())
        private set

    var ring: RingRecord? = prefs.getString("ring", null)?.let { runCatching { ringOf(JSONObject(it)) }.getOrNull() }
        set(value) {
            field = value
            save("ring", value?.let(::json)?.toString())
        }

    fun find(id: Int) = alarms.find { it.id == id }
    fun newId() = (alarms.maxOfOrNull { it.id } ?: 0) + 1

    fun put(alarm: Alarm) = replaceAll(alarms.filter { it.id != alarm.id } + alarm)
    fun remove(id: Int) = replaceAll(alarms.filter { it.id != id })

    fun replaceAll(new: List<Alarm>) {
        val sorted = new.sortedWith(compareBy({ it.time }, { it.id }))
        if (sorted == alarms) return
        alarms = sorted
        save("alarms", JSONArray(sorted.map(::json)).toString())
    }

    // commit, not apply: the process can be killed right after.
    private fun save(key: String, value: String?) {
        if (!prefs.edit().putString(key, value).commit()) Log.e("AlarmStore", "Could not save $key")
    }

    private fun read(): List<Alarm> {
        val list = runCatching { JSONArray(prefs.getString("alarms", null) ?: "[]") }.getOrElse { JSONArray() }
        // One unreadable alarm must not take the others with it.
        return (0 until list.length()).mapNotNull { i ->
            runCatching { alarmOf(list.getJSONObject(i)) }.onFailure { Log.e("AlarmStore", "Skipped an alarm", it) }.getOrNull()
        }
    }
}

private fun json(a: Alarm) = JSONObject().apply {
    put("id", a.id)
    put("time", a.time.toString())
    put("days", JSONArray(a.days.map { it.value }.sorted()))
    putOpt("date", a.date?.toString())
    put("enabled", a.enabled)
    put("label", a.label)
    put("volume", a.volume)
    put("vibrate", a.vibrate)
    put("verse", a.verse)
    putOpt("soundFile", a.soundFile)
    putOpt("soundName", a.soundName)
    putOpt("pendingAt", a.pendingAt)
    putOpt("snoozeUntil", a.snoozeUntil)
    put("snoozes", a.snoozes)
    put("skips", JSONArray(a.skips.sorted().map { it.toString() }))
}

private fun alarmOf(o: JSONObject) = Alarm(
    id = o.getInt("id"),
    time = LocalTime.parse(o.getString("time")),
    days = o.getJSONArray("days").let { d -> (0 until d.length()).map { DayOfWeek.of(d.getInt(it)) }.toSet() },
    date = o.string("date")?.let(LocalDate::parse),
    enabled = o.getBoolean("enabled"),
    label = o.optString("label"),
    volume = o.optInt("volume", 80),
    vibrate = o.optBoolean("vibrate", true),
    verse = o.optBoolean("verse", true),
    soundFile = o.string("soundFile"),
    soundName = o.string("soundName"),
    pendingAt = o.long("pendingAt"),
    snoozeUntil = o.long("snoozeUntil"),
    snoozes = o.optInt("snoozes"),
    skips = o.optJSONArray("skips")?.let { d -> (0 until d.length()).map { LocalDate.parse(d.getString(it)) }.toSet() }.orEmpty(),
)

private fun json(r: RingRecord) = JSONObject().apply {
    put("alarmId", r.alarmId)
    put("startedAt", r.startedAt)
    put("plain", r.plain)
    putOpt("restoreVolume", r.restoreVolume)
}

private fun ringOf(o: JSONObject) = RingRecord(
    alarmId = o.getInt("alarmId"),
    startedAt = o.getLong("startedAt"),
    plain = o.optBoolean("plain"),
    restoreVolume = if (o.has("restoreVolume")) o.getInt("restoreVolume") else null,
)

internal fun JSONObject.string(key: String): String? = if (has(key)) getString(key) else null
private fun JSONObject.long(key: String): Long? = if (has(key)) getLong(key) else null
