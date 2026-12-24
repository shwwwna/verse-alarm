package com.bysnstudio.versealarm.puzzle

import kotlin.random.Random

val BLANKS_AT_LEVEL = listOf(3, 5, 7, 9)
const val TOP_LEVEL = 4
const val DECOYS = 2
/** Wrong taps before help is offered. */
const val HELP_AFTER_MISTAKES = 5
const val HELP_AFTER_MS = 2 * 60_000L

/** A verse with words taken out, and the tiles to put them back. */
data class Puzzle(
    val tokens: List<Token>,
    /** Positions in [tokens], in reading order. */
    val blanks: List<Int>,
    val tiles: List<String>,
)

/**
 * Hides the longest words first, so the blanks aren't all "and" and "the". At least two words always stay visible.
 * [others] supplies the decoys. A decoy never matches a word in this verse, so a right-looking tile is never wrong.
 */
fun makePuzzle(text: String, level: Int, others: List<String>, random: Random = Random.Default): Puzzle {
    val tokens = tokenize(text.replace('\n', ' '))
    val words = tokens.indices.filter { tokens[it].isWord }
    require(words.isNotEmpty()) { "No words" }
    val count = BLANKS_AT_LEVEL[level.coerceIn(1, TOP_LEVEL) - 1].coerceAtMost(words.size - 2).coerceAtLeast(1)
    val blanks = words.shuffled(random).sortedByDescending { tokens[it].text.length }.take(count).sorted()

    val here = words.map { fold(tokens[it].text) }.toSet()
    val shortest = blanks.minOf { tokens[it].text.length }.coerceAtMost(5)
    val decoys = others.shuffled(random).asSequence()
        .flatMap { other -> tokenize(other).filter { it.isWord && it.text.length >= shortest }.shuffled(random).take(1) }
        .map { it.text }.filter { fold(it) !in here }.distinctBy(::fold).take(DECOYS)
    return Puzzle(tokens, blanks, (blanks.map { tokens[it].text } + decoys).shuffled(random))
}

/** A puzzle being solved, one blank at a time from the start of the verse. */
data class Game(
    val puzzle: Puzzle,
    /** Tiles used, in order. The first [used] blanks are filled. */
    val used: List<Int> = emptyList(),
    val mistakes: Int = 0,
    val helped: Boolean = false,
    /** The last tile tapped, if it was wrong. */
    val wrong: Int? = null,
) {
    val filled get() = used.size
    val done get() = filled == puzzle.blanks.size
    /** The token the next tile has to match, or null when done. */
    val current get() = puzzle.blanks.getOrNull(filled)

    /** Any tile with the right word fits, whichever blank it was cut from. A wrong tap counts, but resets nothing. */
    fun tap(tile: Int): Game {
        val blank = current ?: return this
        if (tile in used || tile !in puzzle.tiles.indices) return this
        return if (fold(puzzle.tiles[tile]) == fold(puzzle.tokens[blank].text)) copy(used = used + tile, wrong = null)
        else copy(mistakes = mistakes + 1, wrong = tile)
    }

    /** Shows the missing words. They still have to be tapped in. */
    fun help() = copy(helped = true)
}
