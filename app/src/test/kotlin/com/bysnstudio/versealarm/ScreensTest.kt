package com.bysnstudio.versealarm

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.bysnstudio.versealarm.data.Store
import com.bysnstudio.versealarm.ui.RingScreen
import androidx.activity.ComponentActivity
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp")
class EditorTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Test fun addingAnAlarmSavesAndListsIt() {
        rule.onNodeWithText("Add alarm").performClick()
        rule.onNodeWithText("Save").performScrollTo().performClick()
        rule.onNodeWithText("Once").assertIsDisplayed()
        assertEquals(6, Store(rule.activity).alarms().single().hour)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RingScreenTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun stopIsAlwaysThereAndSnoozeGoesWhenUsedUp() {
        var stopped = false
        rule.setContent { RingScreen(snoozesLeft = 0, onSnooze = {}, onStop = { stopped = true }) }
        rule.onNodeWithText("Snooze 5 minutes").assertDoesNotExist()
        rule.onNodeWithText("Stop").performClick()
        assertEquals(true, stopped)
    }
}
