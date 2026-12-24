package com.bysnstudio.versealarm.alarm

const val CLIMB_MS = 30_000L
const val HUSH_MS = 20_000L
private const val START = 0.12f
private const val HUSHED = 0.18f

/**
 * Player volume, 0 to 1, on top of the phone's alarm volume. Climbs over the first 30 seconds, stays low for 20 seconds after
 * each tap, and is silent in a call (it still vibrates).
 */
fun loudness(elapsed: Long, sinceTap: Long?, inCall: Boolean): Float {
    if (inCall) return 0f
    // Squared, because hearing is not linear: a straight line sounds almost full within a few seconds.
    val t = (elapsed.toFloat() / CLIMB_MS).coerceIn(0f, 1f)
    val climb = START + (1 - START) * t * t
    return if (sinceTap != null && sinceTap < HUSH_MS) minOf(climb, HUSHED) else climb
}
