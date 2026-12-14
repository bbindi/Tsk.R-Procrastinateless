package com.brixavier.tskr.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.brixavier.tskr.bloc.PeriodSelection
import com.brixavier.tskr.bloc.TaskEditor
import com.brixavier.tskr.bloc.TaskEditorSave
import com.brixavier.tskr.model.InsightsPeriod
import com.brixavier.tskr.model.RecordedCompletions
import com.brixavier.tskr.model.Reminder
import com.brixavier.tskr.model.ReminderOccurrence
import com.brixavier.tskr.model.WorkPeriod
import com.brixavier.tskr.model.WorkPeriodReminderConfig
import com.brixavier.tskr.model.WorkPeriodResult
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReadPersonalInsightsTest {
    @Test fun canonicalRoomSnapshotTracksCompletionRestoreDeletionAndPeriodBoundaries() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), ReminderDatabase::class.java)
            .allowMainThreadQueries().build()
        try {
            val dao = db.reminderDao()
            val day = LocalDate.parse("2026-12-14")
            val clock = Clock.fixed(Instant.parse("2026-12-14T12:00:00Z"), ZoneOffset.UTC)
            suspend fun create(id: String, date: LocalDate? = null, time: String? = null) {
                val dateText = date?.toString()
                dao.createReminderWithOccurrence(
                    Reminder(id = id, title = "Same title", date = dateText, time = time),
                    ReminderOccurrence(id = "$id-occ", templateId = id, title = "Same title", date = dateText, time = time)
                )
            }
            create("loose")
            create("point", day, "11:59")
            create("all-day", day, "08:00")
            create("timed", day, "08:00")
            val editor = TaskEditor(db) { clock }
            suspend fun convert(id: String, period: WorkPeriod) {
                val target = checkNotNull(editor.target(id))
                assertEquals(WorkPeriodResult.Success, editor.save(TaskEditorSave(
                    target.template, target, editingExisting = true,
                    period = PeriodSelection(period, WorkPeriodReminderConfig(endEnabled = false)),
                    confirmConversion = true
                )))
            }
            convert("all-day-occ", WorkPeriod.DateOnly(day.minusDays(1), day))
            convert("timed-occ", WorkPeriod.Timed(day.atTime(10, 0), day.atTime(12, 0)))
            suspend fun today() = db.readPersonalInsights(InsightsPeriod.TODAY, clock)
            val initial = today().outstanding
            assertEquals(4, initial.total)
            assertEquals(1, initial.looseEnds)
            assertEquals(3, initial.scheduled)
            assertEquals(2, initial.overdue)

            dao.completeOccurrenceTransaction("loose-occ", clock.millis() - 1)
            assertEquals(RecordedCompletions(1, 0), today().recordedCompletions)
            assertEquals(0, today().outstanding.looseEnds)

            dao.restoreOccurrenceTransaction("loose-occ")
            assertEquals(RecordedCompletions(0, 0), today().recordedCompletions)
            assertEquals(1, today().outstanding.looseEnds)

            dao.completeOccurrenceTransaction("loose-occ", clock.millis() - 1)
            dao.deleteTemplateTransaction("loose")
            assertEquals(RecordedCompletions(1, 0), today().recordedCompletions)
            dao.deleteOccurrence(checkNotNull(dao.getOccurrenceById("loose-occ")))
            assertEquals(RecordedCompletions(0, 0), today().recordedCompletions)
        } finally {
            db.close()
        }
    }
}
