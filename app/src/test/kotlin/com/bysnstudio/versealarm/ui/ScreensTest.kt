package com.bysnstudio.versealarm.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.bysnstudio.versealarm.alarm.Alarm
import com.bysnstudio.versealarm.alarm.RingSession
import com.bysnstudio.versealarm.alarm.Stage
import com.bysnstudio.versealarm.data.Check
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h740dp-xhdpi")
class ScreensTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val now = ZonedDateTime.parse("2026-12-24T22:40:00+08:00[Asia/Manila]")
    private val soon = now.plusHours(7).plusMinutes(20).toInstant().toEpochMilli()
    private val alarms = listOf(
        Alarm(1, LocalTime.of(6, 0), days = DayOfWeek.entries.toSet().minus(DayOfWeek.SATURDAY).minus(DayOfWeek.SUNDAY), pendingAt = soon),
        Alarm(2, LocalTime.of(6, 30), label = "Early shift", enabled = false, snoozeUntil = now.plusMinutes(4).toInstant().toEpochMilli()),
        Alarm(3, LocalTime.of(8, 15), label = "Church", days = setOf(DayOfWeek.SUNDAY), enabled = false),
    )

    @Test fun list() {
        var edited: Alarm? = null
        rule.show { AlarmListScreen(alarms, now, 2, AlarmListActions(edit = { edited = it })) }
        rule.shot("list")
        rule.onNodeWithText("Snoozed until", substring = true).assertIsDisplayed()
        rule.onNodeWithText("Church", substring = true).performClick()
        assertEquals(3, edited?.id)
    }

    @Test fun listDark() { rule.show(dark = true) { AlarmListScreen(alarms, now, 0, AlarmListActions()) }; rule.shot("list-dark") }
    @Test fun listEmpty() { rule.show { AlarmListScreen(emptyList(), now, 0, AlarmListActions()) }; rule.shot("list-empty") }

    @Test fun edit() {
        var saved: Alarm? = null
        rule.show { EditAlarmScreen(alarms[2], false, now, EditActions(save = { saved = it }, delete = {})) }
        rule.shot("edit")
        rule.onNodeWithContentDescription("Monday").performScrollTo().performClick()
        rule.onNodeWithText("Vibrate").performScrollTo()
        rule.shot("edit-bottom")
        rule.onNodeWithText("Save").performClick()
        assertEquals(setOf(DayOfWeek.SUNDAY, DayOfWeek.MONDAY), saved?.days)
        assertEquals(LocalTime.of(8, 15), saved?.time)
    }

    @Test fun setup() {
        val fixed = mutableListOf<Check>()
        val checks = mapOf(Check.NOTIFICATIONS to true, Check.FULL_SCREEN to false, Check.BATTERY to false)
        rule.show { SetupScreen(checks, autostart = true, SetupActions(fix = { fixed += it })) }
        rule.shot("setup")
        rule.onNodeWithText("Ring a test alarm").performScrollTo().performClick()
        rule.onNodeWithText("Test set. Lock the phone now").assertIsDisplayed()
        rule.shot("setup-bottom")
    }

    @Test fun plainRing() {
        var stopped = false
        val session = RingSession(alarms[0], 0, Stage.Plain, canSnooze = true)
        rule.show(dark = true) { RingScreen(session, LocalTime.of(6, 0), RingActions(stop = { stopped = true })) }
        rule.shot("ring-plain")
        rule.onNodeWithText("Snooze 5 min").assertIsDisplayed()
        rule.onNodeWithText("Stop").performClick()
        assertTrue(stopped)
    }

    @Test fun dayNames() {
        val today = now.toLocalDate()
        assertEquals("Weekdays", whenText(alarms[0], today))
        assertEquals("Tomorrow", whenText(alarms[1].copy(date = today.plusDays(1)), today))
        assertEquals("Every day", whenText(alarms[1].copy(days = DayOfWeek.entries.toSet()), today))
        assertEquals("Sun", whenText(alarms[2], today))
    }
}
