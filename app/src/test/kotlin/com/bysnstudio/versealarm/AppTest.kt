package com.bysnstudio.versealarm

import android.content.Intent
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.bysnstudio.versealarm.alarm.AlarmReceiver
import com.bysnstudio.versealarm.alarm.RingActivity
import com.bysnstudio.versealarm.alarm.RingService
import com.bysnstudio.versealarm.alarm.Stage
import com.bysnstudio.versealarm.puzzle.fold
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.DayOfWeek

/** The real activities, from setting an alarm to stopping it. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h740dp-xhdpi")
class AppTest {
    @get:Rule val rule = createEmptyComposeRule()
    private val app = RuntimeEnvironment.getApplication() as App

    @Test fun setAnAlarmThenAnswerIt() {
        val main = Robolectric.buildActivity(MainActivity::class.java).setup()
        rule.onNodeWithText("Add alarm").performClick()
        rule.onNodeWithContentDescription("Friday").performScrollTo().performClick()
        rule.onNodeWithText("Save").performClick()
        rule.onNodeWithText("Next one rings in", substring = true).assertIsDisplayed()
        val alarm = app.alarms.alarms.single()
        assertEquals(setOf(DayOfWeek.FRIDAY), alarm.days)
        assertTrue(alarm.pendingAt!! > System.currentTimeMillis())
        main.pause().stop()

        while (shadowOf(app).nextStartedService != null) Unit
        AlarmReceiver().onReceive(app, Intent(AlarmReceiver.FIRE).putExtra(AlarmReceiver.ID, alarm.id))
        Robolectric.buildService(RingService::class.java, shadowOf(app).nextStartedService).create().startCommand(0, 1)
        val ring = Robolectric.buildActivity(RingActivity::class.java).setup()
        rule.waitUntil(5_000) { shadowOf(Looper.getMainLooper()).idle(); app.ringer.session?.stage is Stage.Solving }

        ring.get().onBackPressedDispatcher.onBackPressed()
        assertFalse("Back doesn't close a ringing alarm", ring.get().isFinishing)
        while (true) {
            val g = (app.ringer.session!!.stage as? Stage.Solving ?: break).game
            val word = g.puzzle.tiles.first { fold(it) == fold(g.puzzle.tokens[g.current!!].text) }
            rule.onNodeWithText(word).performScrollTo().performClick()
        }
        assertFalse(app.ringer.active)
        rule.onNodeWithText("One more morning", substring = true).assertIsDisplayed()
        rule.onNodeWithText("Good morning").performClick()
        rule.waitForIdle()
        assertTrue(ring.get().isFinishing)
    }

    @Test fun pickAVerseAndPractice() {
        Robolectric.buildActivity(MainActivity::class.java).setup()
        rule.onNodeWithText("Verses").performClick()
        rule.waitUntil(5_000) { shadowOf(Looper.getMainLooper()).idle(); rule.onAllNodesWithText("Up next").fetchSemanticsNodes().isNotEmpty() }
        val second = app.verses[1].ref
        rule.onAllNodesWithText(second).onFirst().performScrollTo().performClick()
        rule.onNodeWithText("Learn this one now").performClick()
        assertEquals(second, app.progress.chosen)
        rule.onNodeWithText("Practice").performClick()
        rule.onNodeWithText("Practice, level 1").assertIsDisplayed()
        rule.onNodeWithContentDescription("Back").performClick()
        rule.onNodeWithText("Your next alarm asks for this one", substring = true).assertIsDisplayed()
    }
}
