package com.bysnstudio.versealarm.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.down
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.bysnstudio.versealarm.alarm.Alarm
import com.bysnstudio.versealarm.alarm.RingSession
import com.bysnstudio.versealarm.alarm.Stage
import com.bysnstudio.versealarm.data.Translation
import com.bysnstudio.versealarm.data.Verse
import com.bysnstudio.versealarm.data.loadVerses
import com.bysnstudio.versealarm.puzzle.Game
import com.bysnstudio.versealarm.puzzle.Progress
import com.bysnstudio.versealarm.puzzle.fold
import com.bysnstudio.versealarm.puzzle.makePuzzle
import com.bysnstudio.versealarm.puzzle.tokenize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.LocalTime
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h740dp-xhdpi")
class PuzzleScreensTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val verses = loadVerses(RuntimeEnvironment.getApplication())
    private val alarm = Alarm(1, LocalTime.of(6, 0), label = "Work")
    private val time = LocalTime.of(6, 1)

    private fun game(verse: Verse, level: Int) =
        Game(makePuzzle(verse.kjv, level, (verses - verse).map { it.kjv }, Random(4)))

    private fun right(g: Game) = g.puzzle.tiles.indices.first {
        it !in g.used && fold(g.puzzle.tiles[it]) == fold(g.puzzle.tokens[g.current!!].text)
    }
    private fun wrong(g: Game) = g.puzzle.tiles.indices.first {
        it !in g.used && fold(g.puzzle.tiles[it]) != fold(g.puzzle.tokens[g.current!!].text)
    }

    private fun ring(verse: Verse, g: Game, helpReady: Boolean = false) =
        RingSession(alarm, 0, Stage.Solving(verse.ref, verse.kjv, g), canSnooze = true, helpReady)

    @Test fun solveByTapping() {
        val verse = verses[1]
        var g by mutableStateOf(game(verse, 1))
        rule.show(dark = true) { RingScreen(ring(verse, g), time, RingActions(tap = { g = g.tap(it) })) }
        rule.shot("puzzle-1")
        rule.onNodeWithText(g.puzzle.tiles[0]).assertHeightIsAtLeast(56.dp)
        rule.onNodeWithText(g.puzzle.tiles[wrong(g)]).performClick()
        rule.onNodeWithText("Not “", substring = true).assertIsDisplayed()
        assertEquals(1, g.mistakes)
        rule.onNodeWithText(g.puzzle.tiles[right(g)]).performClick()
        assertEquals(1, g.filled)
        rule.shot("puzzle-1-tapped")
    }

    private val longest = verses.maxBy { tokenize(it.kjv).size }

    @Test fun longestVerseWithHelp() {
        var g = game(longest, 4)
        repeat(3) { g = g.tap(right(g)) }
        rule.show(dark = true) { RingScreen(ring(longest, g, helpReady = true), time, RingActions()) }
        rule.shot("puzzle-long")
        rule.onNodeWithText("Show the missing words").assertIsDisplayed()
        rule.onNodeWithText("Hold 10 s to stop").assertIsDisplayed()
    }

    @Test @Config(qualifiers = "w320dp-h568dp-xhdpi") fun smallPhoneWithLargeText() {
        val g = game(longest, 4).help()
        rule.show(dark = true) {
            CompositionLocalProvider(LocalDensity provides Density(2f, 1.5f)) { RingScreen(ring(longest, g), time, RingActions()) }
        }
        rule.shot("puzzle-small")
        rule.onNodeWithText("Hold 10 s to stop").assertIsDisplayed()
        for (tile in g.puzzle.tiles.indices) if (g.puzzle.tiles.count { it == g.puzzle.tiles[tile] } == 1) {
            rule.onNodeWithText(g.puzzle.tiles[tile]).performScrollTo().assertIsDisplayed()
        }
    }

    @Test fun holdingStopsAfterTenSecondsOnly() {
        var stopped = false
        rule.show(dark = true) { HoldToStop({ stopped = true }) }
        rule.mainClock.autoAdvance = false
        val button = rule.onNodeWithText("Hold 10 s to stop")
        fun hold() {
            button.performTouchInput { down(center) }
            // With the clock paused, the touch has to land before time moves on.
            rule.waitForIdle()
            rule.mainClock.advanceTimeBy(100)
            rule.onNodeWithText("Keep holding", substring = true).assertIsDisplayed()
        }
        hold()
        rule.mainClock.advanceTimeBy(9_000)
        assertFalse(stopped)
        rule.onRoot().performTouchInput { up() }
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(5_000)
        assertFalse("Letting go starts over", stopped)
        hold()
        rule.mainClock.advanceTimeBy(10_000)
        assertTrue(stopped)
    }

    @Test fun talkBackCanStopWithAConfirmation() {
        var stopped = false
        rule.show(dark = true) { HoldToStop({ stopped = true }) }
        rule.onNodeWithText("Hold 10 s to stop").performSemanticsAction(SemanticsActions.OnClick)
        assertFalse(stopped)
        rule.onNodeWithText("Stop").performClick()
        assertTrue(stopped)
    }

    @Test fun finished() {
        val stage = Stage.Finished(verses[1].ref, verses[1].kjv, Progress(level = 1, clean = 1))
        rule.show(dark = true) { RingScreen(RingSession(alarm, 0, stage, false), time, RingActions()) }
        rule.shot("finished")
        rule.onNodeWithText("One more morning", substring = true).assertIsDisplayed()
    }

    @Test fun loadingAlreadyHasAWayOut() {
        rule.show(dark = true) { RingScreen(RingSession(alarm, 0, Stage.Loading, true), time, RingActions()) }
        rule.onNodeWithText("Hold 10 s to stop").assertIsDisplayed()
    }

    @Test fun verseList() {
        val progress = mapOf(verses[2].ref to Progress(level = 2, clean = 1), verses[0].ref to Progress(4, learned = true, lastDay = LocalDate.now().minusDays(9)))
        var opened: Verse? = null
        rule.show { VersesScreen(verses, verses[2], verses[0], progress, Translation.KJV, {}, { opened = it }) }
        rule.shot("verses")
        rule.onNodeWithText("Next alarm, a review").assertIsDisplayed()
        rule.onNodeWithText("Search", substring = true).performTextInput("my father are one")
        rule.onNodeWithText("John 10:30").performClick()
        assertEquals("John 10:30", opened?.ref)
    }

    @Test fun verse() {
        rule.show { VerseScreen(verses[5], Translation.WEB, Progress(), false, verses[0], {}, {}, {}) }
        rule.shot("verse")
        rule.onNodeWithText("Learn this one now").assertIsDisplayed()
    }

    @Test fun learnedVerse() {
        val p = Progress(4, mornings = 11, learned = true, lastDay = LocalDate.now(), gap = 45, reviews = 2)
        rule.show { VerseScreen(verses[5], Translation.KJV, p, false, verses[0], {}, {}, {}) }
        rule.shot("verse-learned")
        rule.onNodeWithText("Learned in 9 mornings. Back on ", substring = true).assertIsDisplayed()
        rule.onNodeWithText("Learn it again").assertIsDisplayed()
    }

    @Test fun review() {
        val stage = Stage.Solving(verses[1].ref, verses[1].kjv, game(verses[1], 4), review = true)
        rule.show(dark = true) { RingScreen(RingSession(alarm, 0, stage, true), time, RingActions()) }
        rule.shot("puzzle-review")
        rule.onNodeWithText("${verses[1].ref} · Review").assertIsDisplayed()
    }

    @Test fun practice() {
        rule.show { PracticeScreen(verses[5], Translation.KJV, 2, verses, {}) }
        rule.shot("practice")
        rule.onNodeWithText("Practice, level 2").assertIsDisplayed()
    }
}
