package com.bysnstudio.versealarm.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.bysnstudio.versealarm.alarm.Alarm
import com.bysnstudio.versealarm.alarm.MINUTE
import com.bysnstudio.versealarm.alarm.RingSession
import com.bysnstudio.versealarm.alarm.Stage
import com.bysnstudio.versealarm.alarm.plan
import com.bysnstudio.versealarm.data.Check
import com.bysnstudio.versealarm.data.Maker
import com.bysnstudio.versealarm.data.RingEntry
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

    @Test fun skipTheNextRing() {
        val shown = mutableStateOf(alarms.filter { !it.snoozed })
        val calls = mutableListOf<Boolean>()
        rule.show {
            AlarmListScreen(shown.value, now, 0, AlarmListActions(skip = { a, on ->
                calls += on
                shown.value = shown.value.map { if (it == a) plan(if (on) a.skippingNext(now) else a.copy(skips = emptySet()), now).alarm else it }
            }))
        }
        rule.onNodeWithText("Skip it").performClick()
        // Friday is skipped, so the next one is Monday.
        rule.onNodeWithText("Tomorrow skipped").assertIsDisplayed()
        rule.onNodeWithText("Next one rings in 3 days", substring = true).assertIsDisplayed()
        rule.onNodeWithText("Skip it").performClick()
        rule.onNodeWithText("Tomorrow, Mon 28 Dec skipped").assertIsDisplayed()
        rule.shot("list-skipped")
        rule.onNodeWithText("Don't skip").performClick()
        rule.onNodeWithText("Next one rings in 7 h 20 min").assertIsDisplayed()
        assertEquals(listOf(true, true, false), calls)
    }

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
        val rings = listOf(RingEntry(soon, 300), RingEntry(soon - 24 * 60 * MINUTE, 130_000), RingEntry(soon - 48 * 60 * MINUTE, null))
        rule.show { SetupScreen(checks, Maker.SAMSUNG, rings, SetupActions(fix = { fixed += it })) }
        rule.shot("setup")
        rule.onNodeWithText("Never sleeping apps").assertExists()
        rule.onNodeWithText("3 min late").assertExists()
        rule.onNodeWithText("Didn't ring").assertExists()
        rule.onNodeWithText("Ring a test alarm").performScrollTo().performClick()
        rule.onNodeWithText("Test set. Lock the phone now").assertIsDisplayed()
        rule.shot("setup-bottom")
        rule.onNodeWithText("Keep your usual alarm", substring = true).performScrollTo()
        rule.shot("setup-log")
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
