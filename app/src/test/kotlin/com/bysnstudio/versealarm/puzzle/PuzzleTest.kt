package com.bysnstudio.versealarm.puzzle

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import kotlin.random.Random

class PuzzleTest {
    private val shepherd = "The LORD is my shepherd; I shall not want. He maketh me to lie down in green pastures: he leadeth me beside the still waters."
    private val others = listOf("Rejoice evermore. Pray without ceasing.", "Jesus Christ the same yesterday, and to day, and for ever.", "I and my Father are one.")
    private fun puzzle(text: String = shepherd, level: Int = 1, seed: Int = 1) = makePuzzle(text, level, others, Random(seed))
    private fun Puzzle.hidden() = blanks.map { tokens[it].text }

    /** Taps the right tile until it's done. */
    private fun solve(start: Game): Game {
        var g = start
        while (!g.done) {
            val want = fold(g.puzzle.tokens[g.current!!].text)
            g = g.tap(g.puzzle.tiles.indices.first { it !in g.used && fold(g.puzzle.tiles[it]) == want })
        }
        return g
    }

    // Both from tests/memory.test.mjs in Verses.
    @Test fun tokenizeSplitsWordsFromGaps() {
        val text = "“The LORD’S burnt-offering—é, 144!”"
        val t = tokenize(text)
        assertEquals(listOf("The", "LORD’S", "burnt-offering", "é", "144"), t.filter { it.isWord }.map { it.text })
        assertEquals(text, t.joinToString("") { it.text })
        assertEquals(listOf(" ", " ", " ", ":\n", " "), tokenize("Yahweh is my shepherd:\nI shall").filter { !it.isWord }.map { it.text })
    }

    @Test fun foldIgnoresCaseAndAccents() = assertEquals("elan", fold("ÉLAN"))

    @Test fun levelsHide3579Words() {
        assertEquals(listOf(3, 5, 7, 9), (1..4).map { puzzle(level = it).blanks.size })
    }

    @Test fun hidesLongWordsFirst() {
        assertEquals(setOf("shepherd", "pastures", "leadeth"), puzzle().hidden().toSet())
        for (level in 1..4) {
            val p = puzzle(level = level)
            val visible = p.tokens.filterIndexed { i, t -> t.isWord && i !in p.blanks }
            assertTrue(p.hidden().minOf { it.length } >= visible.maxOf { it.text.length })
        }
    }

    @Test fun shortVersesKeepTwoWordsVisible() {
        assertEquals(4, puzzle("I and my Father are one.", level = 4).blanks.size)
        assertEquals(1, puzzle("Jesus wept.").blanks.size)
        assertEquals(1, puzzle("Amen").blanks.size)
    }

    @Test fun bankHasTheMissingWordsAndTwoDecoysFromOtherVerses() {
        repeat(50) { seed ->
            val p = puzzle(level = 4, seed = seed)
            assertEquals(11, p.tiles.size)
            val decoys = p.tiles.toMutableList().apply { p.hidden().forEach { remove(it) } }
            val here = p.tokens.map { fold(it.text) }
            assertTrue(decoys.none { fold(it) in here })
            assertEquals(2, decoys.map(::fold).toSet().size)
        }
    }

    @Test fun noOtherVersesStillWorks() = assertEquals(3, makePuzzle(shepherd, 1, emptyList()).tiles.size)

    @Test fun eitherCopyOfARepeatedWordFitsEitherBlank() {
        val p = puzzle("Blessed are they; blessed be he.", level = 1)
        assertEquals(listOf("Blessed", "blessed"), p.hidden().filter { fold(it) == "blessed" })
        val second = p.tiles.indexOf("blessed")
        val g = Game(p).tap(second)
        assertEquals(1, g.filled)
        assertEquals(0, g.mistakes)
    }

    @Test fun aWrongTapCountsButResetsNothing() {
        val g = Game(puzzle())
        val want = fold(g.puzzle.tokens[g.current!!].text)
        val one = g.tap(g.puzzle.tiles.indices.first { fold(g.puzzle.tiles[it]) == want })
        val wrongTile = g.puzzle.tiles.indices.first { it !in one.used && fold(g.puzzle.tiles[it]) != fold(g.puzzle.tokens[one.current!!].text) }
        val two = one.tap(wrongTile)
        assertEquals(1, two.filled)
        assertEquals(1, two.mistakes)
        assertEquals(wrongTile, two.wrong)
        assertNull(solve(two).wrong)
        assertEquals(1, solve(two).mistakes)
        // Used tiles and taps after the end do nothing.
        assertEquals(one, one.tap(one.used.single()))
        assertEquals(solve(two), solve(two).tap(0))
    }

    @Test fun helpShowsWordsButDoesNotFillThem() {
        val g = Game(puzzle()).help()
        assertTrue(g.helped)
        assertFalse(g.done)
        assertTrue(solve(g).done)
    }

    private val day = LocalDate.of(2026, 12, 24)

    @Test fun twoCleanMorningsMoveUpAndTwoAtTheTopMeanLearned() {
        var p = Progress()
        val levels = (0L..7L).map { p = p.after(0, false, day.plusDays(it)); p.level to p.learned }
        assertEquals(listOf(1, 2, 2, 3, 3, 4, 4, 4), levels.map { it.first })
        assertEquals(7, levels.count { !it.second })
        assertTrue(p.learned)
        assertEquals(8, p.mornings)
    }

    @Test fun mistakesAndHelpMoveDown() {
        val p = Progress(level = 3, clean = 1)
        assertEquals(3 to 0, p.after(1, false, day).run { level to clean })
        assertEquals(3 to 0, p.after(2, false, day).run { level to clean })
        assertEquals(2 to 0, p.after(3, false, day).run { level to clean })
        assertEquals(2 to 0, p.after(0, true, day).run { level to clean })
        assertEquals(1, Progress().after(9, true, day).level)
    }

    @Test fun onlyTheFirstFinishOfADayCounts() {
        val once = Progress().after(0, false, day)
        assertEquals(once, once.after(0, false, day))
        assertEquals(once, once.after(9, true, day))
        assertEquals(2, once.after(0, false, day.plusDays(1)).level)
    }

    @Test fun theNextVerseFollowsTheChosenOne() {
        val refs = listOf("a", "b", "c", "d")
        val done = Progress(learned = true, lastDay = day)
        assertEquals("a", currentVerse(refs, emptyMap(), null))
        assertEquals("c", currentVerse(refs, emptyMap(), "c"))
        assertEquals("d", currentVerse(refs, mapOf("c" to done), "c"))
        assertEquals("a", currentVerse(refs, mapOf("c" to done, "d" to done), "c"))
        assertEquals("a", currentVerse(refs, emptyMap(), "gone"))
        // All learned: the one not seen for longest.
        val all = refs.associateWith { done } + ("b" to done.copy(lastDay = day.minusDays(3)))
        assertEquals("b", currentVerse(refs, all, "c"))
    }
}
