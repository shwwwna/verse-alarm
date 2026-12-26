package com.bysnstudio.versealarm.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject

/** One time an alarm was due. */
data class RingEntry(
    val dueAt: Long,
    /** How long after [dueAt] it rang, or null if it didn't. */
    val lateMs: Long?,
)

/** The last few alarms and whether they rang on time, newest first. It shows if this phone can be trusted with alarms. */
class RingLog(context: Context) {
    private val prefs = context.earlyStorage().getSharedPreferences("rings", Context.MODE_PRIVATE)

    var entries: List<RingEntry> by mutableStateOf(read())
        private set

    fun add(dueAt: Long, lateMs: Long?) {
        entries = (listOf(RingEntry(dueAt, lateMs)) + entries).take(KEEP)
        val all = JSONArray(entries.map { JSONObject().put("dueAt", it.dueAt).putOpt("lateMs", it.lateMs) })
        prefs.edit().putString("rings", all.toString()).commit()
    }

    private fun read(): List<RingEntry> = runCatching {
        val all = JSONArray(prefs.getString("rings", null) ?: "[]")
        (0 until all.length()).map { i -> all.getJSONObject(i).run { RingEntry(getLong("dueAt"), if (has("lateMs")) getLong("lateMs") else null) } }
    }.getOrDefault(emptyList())

    private companion object { const val KEEP = 10 }
}
