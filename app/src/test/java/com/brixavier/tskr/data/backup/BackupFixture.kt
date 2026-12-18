package com.brixavier.tskr.data.backup

internal object BackupFixture {
    const val NOW = 1797000000000L
    val empty = BackupSnapshot("2.2.0", 22, NOW)
    private val task = BackupTask("task-1", "Synthetic — café 🧪", "2026-12-12", "10:00",
        true, "IMPORTANT", "Synthetic notes", "[ ] Read|[x] Write", "Sample",
        "NONE", 1, true, false, true, "plan-1", "", "DAY_OF_MONTH",
        "SPECIFIC_DATE", "", "", 0, NOW - 10)
    private val occurrence = BackupOccurrence("occ-1", task.id, task.title, task.priority, task.date,
        task.time, "PENDING", null, "[x] Read|[ ] Write", null, true, false, true,
        task.planId, 0, null, null)
    private val capture = task.copy(id = "task-capture", date = null, time = null, planId = null,
        notify7Days = false, notifyDueNow = false, createdAtMs = null)
    private val series = task.copy(id = "task-series", recurrenceType = "WEEKLY")
    private val moved = occurrence.copy(id = "occ-moved", templateId = series.id, date = "2026-12-13",
        nominalRecurrenceDate = "2026-12-12")
    private val snoozed = moved.copy(id = "occ-snoozed", date = "2026-12-19",
        nominalRecurrenceDate = "2026-12-19", snoozedUntilMs = NOW + 500, snoozeCount = 2)
    private val dateRange = occurrence.copy(id = "occ-date-range", templateId = "task-date-range")
    private val timedRange = occurrence.copy(id = "occ-timed-range", templateId = "task-timed-range",
        status = "COMPLETED", completedAtMs = NOW - 5)
    private val active = BackupSession("session-active", occurrence.id, "WORKING", NOW - 100,
        500L, NOW + 400L, null, null)

    val mixed = empty.copy(
        tasks = listOf(task, capture, series, task.copy(id = "task-date-range"),
            task.copy(id = "task-timed-range", isActive = false)),
        occurrences = listOf(
            occurrence,
            occurrence.copy(id = "occ-capture", templateId = capture.id, date = null, time = null,
                planId = null, notify7Days = false, notifyDueNow = false),
            moved.copy(status = "COMPLETED", completedAtMs = NOW - 1),
            snoozed,
            dateRange,
            timedRange,
            occurrence.copy(id = "occ-legacy-completion", templateId = null, status = "COMPLETED", completedAtMs = null),
        ),
        plans = listOf(BackupPlan("plan-1", "Sample Plan", "Description", "sample", "2026-12-30",
            "ACTIVE", NOW - 5000, "WORK", "MANUAL", "BLUE", "CATEGORY", null)),
        planNotes = listOf(BackupPlanNote("note-1", "plan-1", "Sample note",
            """{"v":1,"blocks":[{"type":"p","text":"Écriture 🧪"}]}""", 0, NOW - 500, NOW - 50)),
        planSteps = listOf(BackupPlanStep("step-1", "plan-1", "Sample step", true, 0, NOW - 10, NOW)),
        workPeriods = listOf(
            BackupWorkPeriod(dateRange.id, "DATE_ONLY", "2026-12-11", "2026-12-13"),
            BackupWorkPeriod(timedRange.id, "TIMED", "2026-12-11T10:00", "2026-12-12T10:00"),
        ),
        periodReminders = listOf(
            BackupPeriodReminder(dateRange.id, "START", "2026-12-11T08:00"),
            BackupPeriodReminder(dateRange.id, "CHECK_IN", "2026-12-12T12:00"),
            BackupPeriodReminder(dateRange.id, "END", "2026-12-13T17:00"),
            BackupPeriodReminder(timedRange.id, "END", "2026-12-12T10:00"),
        ),
        sessions = listOf(
            BackupSession("session-ended", "deleted-occurrence", "ENDED", NOW - 5000,
                null, null, NOW - 3000, "STOPPED"),
            active,
        ),
        alarmRecovery = listOf(
            BackupAlarmRecovery("OCCURRENCE", occurrence.id, "ADVANCE_WEEK", "PUBLISHED", null),
            BackupAlarmRecovery("OCCURRENCE", snoozed.id, "SNOOZE", "CLAIMED", null),
            BackupAlarmRecovery("WORK_PERIOD", dateRange.id, "START", "SKIPPED", null),
            BackupAlarmRecovery("WORK_PERIOD", dateRange.id, "CHECK_IN", null, NOW + 5000),
        ),
    )

    val untimed = active.copy(estimatedDurationMs = null, checkDeadlineMs = null)
    val checkDue = active.copy(state = "CHECK_DUE")
}
