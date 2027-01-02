package com.brixavier.tskr.ui

import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.Density
import com.brixavier.tskr.bloc.SkipReview
import com.brixavier.tskr.data.SkipCommand
import com.brixavier.tskr.data.SkipTarget
import com.brixavier.tskr.engine.RecurrenceEngine
import com.brixavier.tskr.model.ActivitySessionToken
import com.brixavier.tskr.model.Reminder
import com.brixavier.tskr.model.ReminderOccurrence
import com.brixavier.tskr.ui.theme.ReminderAppTheme
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SkipConfirmationUiTest {
    @get:Rule val compose = createComposeRule()

    private val task = Reminder(title = "Long recurring title ".repeat(12), date = "2030-01-01",
        time = "06:00", recurrenceType = "DAILY")
    private val row = ReminderOccurrence(templateId = task.id, title = task.title, date = task.date, time = task.time)
    private val next = RecurrenceEngine.skipSuccessor(task, row, Instant.EPOCH, ZoneOffset.UTC)

    @Test fun standardCancelAndActiveKeepWorkingAreSeparateFromConfirmation() {
        var active by mutableStateOf(false)
        var busy by mutableStateOf(false)
        var cancellations = 0
        var submissions = 0
        compose.setContent {
            ReminderAppTheme(darkTheme = active) {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1.6f)) {
                    val command = SkipCommand(row, task, next,
                        stopAndSkip = if (active) ActivitySessionToken("session", 2) else null)
                    SkipConfirmation(SkipReview(SkipTarget(row.id, task.id), command, active), busy,
                        { cancellations++ }, { submissions++; busy = true })
                }
            }
        }
        compose.onNodeWithText("Skip this occurrence?").assertExists()
        compose.onNodeWithText("Next reminder").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Cancel", ignoreCase = true).performClick()
        compose.runOnIdle { active = true }
        compose.onNodeWithText("Stop this activity and skip?").assertExists()
        compose.onNodeWithText("Keep working").performClick()
        compose.runOnIdle {
            assertEquals(2, cancellations)
            assertEquals(0, submissions)
        }
        compose.onNodeWithText("Stop and skip").performClick()
        compose.onNodeWithText("Skipping…").assertIsNotEnabled()
        compose.onNodeWithText("Keep working").assertIsNotEnabled()
        compose.runOnIdle { assertEquals(1, submissions) }
    }
}
