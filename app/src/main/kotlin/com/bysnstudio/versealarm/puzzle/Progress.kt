package com.bysnstudio.versealarm.puzzle

import java.time.LocalDate

const val CLEAN_MORNINGS = 2
const val TOO_MANY_MISTAKES = 3

data class Progress(
    val level: Int = 1,
    /** Mornings in a row without a mistake at this level. */
    val clean: Int = 0,
    val mornings: Int = 0,
    val lastDay: LocalDate? = null,
    val learned: Boolean = false,
) {
    /** Only the first finish of a day counts, so two alarms in one morning can't rush a verse. */
    fun after(mistakes: Int, helped: Boolean, day: LocalDate): Progress {
        if (day == lastDay) return this
        val next = copy(mornings = mornings + 1, lastDay = day)
        return when {
            learned -> next
            helped || mistakes >= TOO_MANY_MISTAKES -> next.copy(level = maxOf(1, level - 1), clean = 0)
            mistakes > 0 -> next.copy(clean = 0)
            clean + 1 < CLEAN_MORNINGS -> next.copy(clean = clean + 1)
            level < TOP_LEVEL -> next.copy(level = level + 1, clean = 0)
            else -> next.copy(clean = 0, learned = true)
        }
    }
}

/**
 * The verse to ask next: the [chosen] one until it's learned, then the first one after it that isn't, wrapping around.
 * With everything learned, the one not seen for longest.
 */
fun currentVerse(refs: List<String>, progress: Map<String, Progress>, chosen: String?): String {
    val start = refs.indexOf(chosen).coerceAtLeast(0)
    val fromChosen = refs.drop(start) + refs.take(start)
    return fromChosen.firstOrNull { progress[it]?.learned != true }
        ?: refs.minBy { progress[it]?.lastDay ?: LocalDate.MIN }
}
