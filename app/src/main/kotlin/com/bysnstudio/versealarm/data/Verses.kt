package com.bysnstudio.versealarm.data

import android.content.Context
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bysnstudio.versealarm.puzzle.FIRST_GAP
import com.bysnstudio.versealarm.puzzle.Progress
import com.bysnstudio.versealarm.puzzle.learningVerse
import com.bysnstudio.versealarm.puzzle.verseFor
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

enum class Translation(val label: String) { KJV("KJV"), WEB("WEB") }

data class Verse(val ref: String, val kjv: String, val web: String) {
    fun text(t: Translation) = if (t == Translation.KJV) kjv else web
}

/** The verses that ship with the app, in learning order. Built by scripts/build_verses.py. */
fun loadVerses(context: Context): List<Verse> {
    val list = JSONArray(context.assets.open("verses.json").bufferedReader().use { it.readText() })
    return (0 until list.length()).map { i -> list.getJSONObject(i).run { Verse(getString("ref"), getString("kjv"), getString("web")) } }
}

/** What you're learning and how far you are. In early storage too: the puzzle has to work before the first unlock. */
class ProgressStore(context: Context) {
    private val prefs = context.earlyStorage().getSharedPreferences("progress", Context.MODE_PRIVATE)

    var progress: Map<String, Progress> by mutableStateOf(read())
        private set
    var chosen: String? by mutableStateOf(prefs.getString("chosen", null))
        private set
    var translation: Translation by mutableStateOf(
        Translation.entries.find { it.name == prefs.getString("translation", null) } ?: Translation.KJV,
    )
        private set

    fun of(ref: String) = progress[ref] ?: Progress()
    /** The verse being learned, or null when all of them are. */
    fun learning(verses: List<Verse>): Verse? = learningVerse(verses.map { it.ref }, progress, chosen)?.let { ref -> verses.first { it.ref == ref } }
    /** The verse an alarm on [day] asks for, which can be a review of a learned one. */
    fun forDay(day: LocalDate, verses: List<Verse>): Verse =
        verseFor(day, verses.map { it.ref }, progress, chosen).let { ref -> verses.first { it.ref == ref } }

    /** Records a finished puzzle and returns the new progress. Only the first verse finished on a day counts, whichever it is. */
    fun finished(ref: String, mistakes: Int, helped: Boolean, day: LocalDate): Progress {
        if (progress.values.any { it.lastDay == day }) return of(ref)
        val next = of(ref).after(mistakes, helped, day)
        save(progress + (ref to next))
        return next
    }

    /** Makes [ref] the verse to learn. One already learned starts over. */
    fun choose(ref: String) {
        if (of(ref).learned) save(progress - ref)
        chosen = ref
        prefs.edit().putString("chosen", ref).apply()
    }

    fun use(t: Translation) {
        translation = t
        prefs.edit().putString("translation", t.name).apply()
    }

    private fun save(new: Map<String, Progress>) {
        progress = new
        val all = JSONObject()
        for ((ref, p) in new) all.put(
            ref,
            JSONObject().put("level", p.level).put("clean", p.clean).put("mornings", p.mornings)
                .putOpt("lastDay", p.lastDay?.toString()).put("learned", p.learned).put("gap", p.gap).put("reviews", p.reviews),
        )
        prefs.edit().putString("verses", all.toString()).commit()
    }

    private fun read(): Map<String, Progress> {
        val all = runCatching { JSONObject(prefs.getString("verses", null) ?: "{}") }.getOrElse { JSONObject() }
        return all.keys().asSequence().toList().mapNotNull { ref ->
            runCatching {
                val o = all.getJSONObject(ref)
                ref to Progress(
                    o.getInt("level").coerceIn(1, 4), o.optInt("clean"), o.optInt("mornings"),
                    o.string("lastDay")?.let(LocalDate::parse), o.optBoolean("learned"),
                    o.optInt("gap", FIRST_GAP), o.optInt("reviews"),
                )
            }.onFailure { Log.e("ProgressStore", "Skipped $ref", it) }.getOrNull()
        }.toMap()
    }
}
