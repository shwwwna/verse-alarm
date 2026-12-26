package com.bysnstudio.versealarm.puzzle

import java.time.LocalDate
import kotlin.math.roundToInt

const val CLEAN_MORNINGS = 2
const val TOO_MANY_MISTAKES = 3
/** Days until a verse comes back: after it's learned, after a review that went badly, and at most. */
const val FIRST_GAP = 7
const val FORGOTTEN_GAP = 2
const val LONGEST_GAP = 365

data class Progress(
    val level: Int = 1,
    /** Mornings in a row without a mistake at this level. */
    val clean: Int = 0,
    val mornings: Int = 0,
    val lastDay: LocalDate? = null,
    val learned: Boolean = false,
    /** For a learned verse, days from [lastDay] until it's reviewed. */
    val gap: Int = FIRST_GAP,
    /** Mornings since it was learned. */
    val reviews: Int = 0,
) {
    /** When a learned verse comes back, or null while it's still being learned. */
    val due: LocalDate? get() = if (learned) lastDay?.plusDays(gap.toLong()) else null

    /** Only the first finish of a day counts, so two alarms in one morning can't rush a verse. */
    fun after(mistakes: Int, helped: Boolean, day: LocalDate): Progress {
        if (day == lastDay) return this
        val next = copy(mornings = mornings + 1, lastDay = day)
        val struggled = helped || mistakes >= TOO_MANY_MISTAKES
        return when {
            learned -> next.copy(reviews = reviews + 1, gap = nextGap(mistakes, struggled, day))
            struggled -> next.copy(level = maxOf(1, level - 1), clean = 0)
            mistakes > 0 -> next.copy(clean = 0)
            clean + 1 < CLEAN_MORNINGS -> next.copy(clean = clean + 1)
            level < TOP_LEVEL -> next.copy(level = level + 1, clean = 0)
            else -> next.copy(clean = 0, learned = true, gap = FIRST_GAP, reviews = 0)
        }
    }

    // The growth from schedule() in js/memory.js in Verses, without its per-verse ease.
    private fun nextGap(mistakes: Int, struggled: Boolean, day: LocalDate): Int {
        if (struggled) return FORGOTTEN_GAP
        // Seen early, because everything is learned. That says little about how long it would have stuck.
        if (due?.let { day < it } == true) return gap
        return maxOf(gap + 1, (gap * if (mistakes > 0) 1.2 else 2.5).roundToInt()).coerceAtMost(LONGEST_GAP)
    }
}

/** The verse being learned: the [chosen] one until it's learned, then the first one after it that isn't, wrapping around. */
fun learningVerse(refs: List<String>, progress: Map<String, Progress>, chosen: String?): String? {
    val start = refs.indexOf(chosen).coerceAtLeast(0)
    return (refs.drop(start) + refs.take(start)).firstOrNull { progress[it]?.learned != true }
}

/**
 * The verse an alarm on [day] asks for. Learned verses that are due come first, but never two mornings in a row, so there is
 * always time for the new one. With everything learned, the one due first.
 */
fun verseFor(day: LocalDate, refs: List<String>, progress: Map<String, Progress>, chosen: String?): String {
    val learning = learningVerse(refs, progress, chosen)
    val review = refs.filter { progress[it]?.learned == true }.minByOrNull { progress[it]?.due ?: LocalDate.MIN }
    if (learning == null) return review!!
    val isDue = review != null && progress[review]?.due.let { it == null || it <= day }
    val last = progress.values.filter { it.lastDay != null }.maxByOrNull { it.lastDay!! }
    return if (isDue && last?.let { it.reviews > 0 } != true) review!! else learning
}
