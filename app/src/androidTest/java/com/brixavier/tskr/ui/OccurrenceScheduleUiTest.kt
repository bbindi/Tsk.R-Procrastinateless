package com.brixavier.tskr.ui

import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.brixavier.tskr.model.ReminderOccurrence
import com.brixavier.tskr.model.ReminderUiItem
import com.brixavier.tskr.ui.theme.ReminderAppTheme
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class OccurrenceScheduleUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun alertOptionsSubmitSnoozeAndTaskDetailsSubmitMoveSeparately() {
        val scheduled = LocalDate.now().plusDays(2)
        val task = ReminderUiItem("exact", "series", "Synthetic recurring task", scheduled.toString(), "12:00",
            "NORMAL", "", "", "", ReminderOccurrence.STATUS_PENDING, null, recurrenceType = "DAILY")
        var snoozed: Long? = null
        var moved: Pair<LocalDate, LocalTime>? = null
        compose.setContent {
            ReminderAppTheme {
                OccurrenceScheduleControls(task, true, {},
                    onSnooze = { snoozed = it; true },
                    onMove = { date, time -> moved = date to time; true })
            }
        }
        compose.onNodeWithText("Snooze reminder").performClick()
        val before = System.currentTimeMillis()
        compose.onNodeWithText("15 min").performClick()
        compose.waitUntil(5_000) { snoozed != null }
        compose.runOnIdle {
            assertTrue(checkNotNull(snoozed) >= before + 900_000L)
            assertEquals(null, moved)
        }
        compose.onNodeWithText("Reschedule").performClick()
        compose.onNode(hasText("Reschedule") and hasAnyAncestor(isDialog())).performClick()
        compose.waitUntil(5_000) { moved != null }
        compose.runOnIdle { assertEquals(scheduled to LocalTime.NOON, moved) }
    }
}
