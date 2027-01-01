package com.brixavier.tskr.data.backup

import com.brixavier.tskr.model.ActivitySessionOutcome
import com.brixavier.tskr.model.ActivitySessionState
import com.brixavier.tskr.model.CategorySource
import com.brixavier.tskr.model.ColorSource
import com.brixavier.tskr.model.MonthlyMode
import com.brixavier.tskr.model.PlanCategory
import com.brixavier.tskr.model.PlanColor
import com.brixavier.tskr.model.RecurrenceDayOfWeek
import com.brixavier.tskr.model.RecurrenceOrdinal
import com.brixavier.tskr.model.RecurrenceRule
import com.brixavier.tskr.model.RecurrenceType
import com.brixavier.tskr.model.WorkPeriodReminderPurpose
import com.brixavier.tskr.model.YearlyMode
import java.time.DateTimeException
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

private const val MAX_TIMESTAMP = 253402300799999L
private const val PENDING = "PENDING"
private const val COMPLETED = "COMPLETED"
private const val NONE = "NONE"
private val priorities = setOf("NORMAL", "IMPORTANT", "CRITICAL", "HIGH", "CASUAL")
private val weekdays = RecurrenceDayOfWeek.entries.map { it.name.take(3) }.toSet()

internal fun validateBackupSnapshot(snapshot: BackupSnapshot) {
    val sizes = listOf(snapshot.tasks.size, snapshot.occurrences.size, snapshot.plans.size,
        snapshot.planNotes.size, snapshot.planSteps.size, snapshot.workPeriods.size,
        snapshot.periodReminders.size, snapshot.sessions.size, snapshot.alarmRecovery.size)
    backupCheck(sizes.all { it <= BackupLimits.RECORDS_PER_COLLECTION } &&
        sizes.sumOf { it.toLong() } <= BackupLimits.TOTAL_RECORDS, BackupError.LIMIT_EXCEEDED)
    malformed(snapshot.sourceAppVersion.isNotBlank() && snapshot.sourceAppVersion.length <= 128)
    malformed(snapshot.sourceRoomSchema > 0)
    timestamp(snapshot.createdAtMs)

    val plans = snapshot.plans.indexedBy(BackupPlan::id)
    val tasks = snapshot.tasks.indexedBy(BackupTask::id)
    val occurrences = snapshot.occurrences.indexedBy(BackupOccurrence::id)
    val periods = snapshot.workPeriods.indexedBy(BackupWorkPeriod::occurrenceId)
    snapshot.planNotes.indexedBy(BackupPlanNote::id)
    snapshot.planSteps.indexedBy(BackupPlanStep::id)
    snapshot.sessions.indexedBy(BackupSession::id)

    for (plan in snapshot.plans) {
        domain(plan.status in setOf("ACTIVE", COMPLETED, "ARCHIVED"))
        enumValue<PlanCategory>(plan.category)
        enumValue<PlanColor>(plan.color)
        enumValue<CategorySource>(plan.categorySource)
        enumValue<ColorSource>(plan.colorSource)
        plan.deadline?.let(::date)
        timestamp(plan.createdAtMs)
        timestamp(plan.completedAtMs)
    }
    for (note in snapshot.planNotes) {
        relationship(note.planId in plans)
        timestamp(note.createdAtMs)
        timestamp(note.updatedAtMs)
    }
    for (step in snapshot.planSteps) {
        relationship(step.planId in plans)
        timestamp(step.createdAtMs)
        timestamp(step.updatedAtMs)
    }
    for (task in snapshot.tasks) {
        relationship(task.planId == null || task.planId in plans)
        validateTask(task)
    }
    for (occurrence in snapshot.occurrences) {
        relationship(occurrence.planId == null || occurrence.planId in plans)
        relationship(occurrence.templateId == null || occurrence.templateId in tasks)
        validateOccurrence(occurrence, tasks[occurrence.templateId ?: occurrence.id])
    }
    val periodReminders = snapshot.periodReminders.groupBy { it.occurrenceId }
    relationship(periodReminders.keys.all { it in periods })
    for (period in snapshot.workPeriods) {
        val occurrence = occurrences[period.occurrenceId] ?: missingRelationship()
        val owner = tasks[occurrence.templateId ?: occurrence.id]
        domain((owner == null || owner.recurrenceType == NONE) &&
            occurrence.nominalRecurrenceDate == null && occurrence.legacyRecurrenceCutoff == null)
        validatePeriod(period, periodReminders[period.occurrenceId].orEmpty())
    }
    validateSessions(snapshot.sessions, occurrences, tasks)
    validateAlarmRecovery(snapshot, occurrences, tasks, periods, periodReminders)
}

private fun validateTask(task: BackupTask) {
    domain(task.priority in priorities)
    timestamp(task.createdAtMs)
    schedule(task.date, task.time)
    if (task.date == null) {
        domain(task.recurrenceType == NONE && !task.notify7Days && !task.notify24Hours && !task.notifyDueNow)
    }
    val type = if (task.recurrenceType == "CUSTOM_DAYS") RecurrenceType.DAILY
        else enumValue<RecurrenceType>(task.recurrenceType)
    val monthly = enumValue<MonthlyMode>(task.recurrenceMonthlyMode)
    val yearly = enumValue<YearlyMode>(task.recurrenceYearlyMode)
    val ordinal = task.recurrenceOrdinal.takeUnless(String::isEmpty)?.let { enumValue<RecurrenceOrdinal>(it) }
    val weekday = task.recurrenceWeekday.takeUnless(String::isEmpty)?.let { enumValue<RecurrenceDayOfWeek>(it) }
    val days = task.recurrenceDaysOfWeek
    domain(days.isEmpty() || days.split('|').all { it in weekdays })
    // Upgraded weekly/yearly rules can inherit their weekday or month from the baseline.
    val anchor = task.date?.let(::date)
    val selectedDays = RecurrenceRule.parseDaysOfWeek(days).ifEmpty {
        anchor?.let { setOf(RecurrenceDayOfWeek.valueOf(it.dayOfWeek.name)) }.orEmpty()
    }
    domain(task.recurrenceYearlyMonth in 0..12 && task.recurrenceInterval >= 1)
    val rule = RecurrenceRule(type, task.recurrenceInterval, selectedDays, monthly, yearly, ordinal, weekday,
        task.recurrenceYearlyMonth.takeUnless { it == 0 } ?: (anchor?.monthValue ?: 0))
    domain(rule.validate() == RecurrenceRule.Result.Success)
}

private fun validateOccurrence(occurrence: BackupOccurrence, owner: BackupTask?) {
    domain(occurrence.priority in priorities && occurrence.status in setOf(PENDING, COMPLETED, "SKIPPED"))
    domain(occurrence.snoozeCount >= 0)
    timestamp(occurrence.completedAtMs)
    timestamp(occurrence.skippedAtMs)
    domain(occurrence.status == "SKIPPED" || occurrence.skippedAtMs == null)
    timestamp(occurrence.snoozedUntilMs)
    domain(occurrence.status == COMPLETED || occurrence.completedAtMs == null)
    schedule(occurrence.date, occurrence.time)
    if (occurrence.date == null) {
        domain(!occurrence.notify7Days && !occurrence.notify24Hours && !occurrence.notifyDueNow &&
            occurrence.nominalRecurrenceDate == null && occurrence.legacyRecurrenceCutoff == null &&
            occurrence.snoozedUntilMs == null)
    }
    occurrence.nominalRecurrenceDate?.let(::date)
    occurrence.legacyRecurrenceCutoff?.let(::date)
    domain(occurrence.nominalRecurrenceDate == null || occurrence.legacyRecurrenceCutoff == null)
    if (occurrence.status == PENDING &&
        (occurrence.nominalRecurrenceDate != null || occurrence.legacyRecurrenceCutoff != null)) {
        relationship(owner != null)
        domain(owner?.recurrenceType != NONE)
    }
}

private fun validatePeriod(period: BackupWorkPeriod, reminders: List<BackupPeriodReminder>) {
    val times = mutableMapOf<WorkPeriodReminderPurpose, LocalDateTime>()
    for (reminder in reminders) {
        val purpose = enumValue<WorkPeriodReminderPurpose>(reminder.purpose)
        val local = localDateTime(reminder.localTime)
        backupCheck(times.put(purpose, local) == null, BackupError.DUPLICATE_RECORD)
    }
    val start = times[WorkPeriodReminderPurpose.START]
    val end = times[WorkPeriodReminderPurpose.END]
    val checkIn = times[WorkPeriodReminderPurpose.CHECK_IN]
    domain(times.values.toSet().size == times.size)
    domain(start == null || end == null || start <= end)
    when (period.kind) {
        "DATE_ONLY" -> {
            val first = date(period.startLocal)
            val last = date(period.endLocal)
            domain(first <= last && (start == null || start.toLocalDate() == first) &&
                (end == null || end.toLocalDate() == last) &&
                (checkIn == null || checkIn.toLocalDate() in first..last))
        }
        "TIMED" -> {
            val first = localDateTime(period.startLocal)
            val last = localDateTime(period.endLocal)
            domain(first < last && (start == null || start == first) && (end == null || end == last) &&
                (checkIn == null || (checkIn > first && checkIn < last)))
        }
        else -> throw BackupRejected(BackupError.UNSUPPORTED_DOMAIN_STATE)
    }
}

private fun validateSessions(
    sessions: List<BackupSession>,
    occurrences: Map<String, BackupOccurrence>,
    tasks: Map<String, BackupTask>,
) {
    var active = false
    for (session in sessions) {
        identifier(session.occurrenceId)
        timestamp(session.startedAtMs)
        timestamp(session.endedAtMs)
        timestamp(session.checkDeadlineMs)
        val state = enumValue<ActivitySessionState>(session.state)
        domain((session.estimatedDurationMs == null) == (session.checkDeadlineMs == null))
        domain(session.estimatedDurationMs == null || session.estimatedDurationMs > 0)
        if (state == ActivitySessionState.ENDED) {
            domain(session.endedAtMs != null && session.outcome != null)
            session.outcome?.let { enumValue<ActivitySessionOutcome>(it) }
            // Room deliberately retains opaque occurrence IDs after associated task deletion.
        } else {
            domain(!active && session.endedAtMs == null && session.outcome == null)
            active = true
            domain(state != ActivitySessionState.CHECK_DUE || session.checkDeadlineMs != null)
            val owner = occurrences[session.occurrenceId] ?: missingRelationship()
            domain(owner.status == PENDING && tasks[owner.templateId ?: owner.id]?.isActive != false)
        }
    }
}

private fun validateAlarmRecovery(
    snapshot: BackupSnapshot,
    occurrences: Map<String, BackupOccurrence>,
    tasks: Map<String, BackupTask>,
    periods: Map<String, BackupWorkPeriod>,
    periodReminders: Map<String, List<BackupPeriodReminder>>,
) {
    val keys = mutableSetOf<Triple<String, String, String>>()
    val pendingOwners = snapshot.occurrences.asSequence().filter { it.status == PENDING }
        .map { it.templateId ?: it.id }.toSet()
    // An active scheduled template without a pending owner would generate a fallback
    // alarm on restore. Never let that replay a skipped series from its base date.
    for (occurrence in snapshot.occurrences) {
        if (occurrence.status != "SKIPPED") continue
        val owner = tasks[occurrence.templateId ?: occurrence.id] ?: continue
        domain(!owner.isActive || owner.date == null || owner.id in pendingOwners)
    }
    for (row in snapshot.alarmRecovery) {
        backupCheck(keys.add(Triple(row.ownerKind, row.ownerId, row.stage)), BackupError.DUPLICATE_RECORD)
        domain(row.disposition in setOf(null, "CLAIMED", "PUBLISHED", "SKIPPED") &&
            (row.disposition != null || row.snoozedUntilMs != null))
        timestamp(row.snoozedUntilMs)
        when (row.ownerKind) {
            "WORK_PERIOD" -> {
                relationship(row.ownerId in periods)
                val owner = occurrences.getValue(row.ownerId)
                domain(owner.status == PENDING && tasks[owner.templateId ?: owner.id]?.isActive != false)
                relationship(periodReminders[row.ownerId].orEmpty().any { it.purpose == row.stage })
            }
            "TEMPLATE" -> {
                val owner = tasks[row.ownerId] ?: missingRelationship()
                domain(owner.isActive && owner.date != null && row.ownerId !in pendingOwners)
                domain(row.snoozedUntilMs == null || row.stage == "SNOOZE")
                validateOrdinaryStage(row, owner.notify7Days, owner.notify24Hours, owner.notifyDueNow,
                    row.snoozedUntilMs)
            }
            "OCCURRENCE" -> {
                val owner = occurrences[row.ownerId] ?: missingRelationship()
                domain(owner.status == PENDING && owner.date != null && row.ownerId !in periods &&
                    tasks[owner.templateId ?: owner.id]?.isActive != false && row.snoozedUntilMs == null)
                validateOrdinaryStage(row, owner.notify7Days, owner.notify24Hours, owner.notifyDueNow,
                    owner.snoozedUntilMs)
            }
            else -> throw BackupRejected(BackupError.UNSUPPORTED_DOMAIN_STATE)
        }
    }
}

private fun validateOrdinaryStage(row: BackupAlarmRecovery, week: Boolean, day: Boolean, due: Boolean, snooze: Long?) {
    domain(row.disposition != "SKIPPED")
    domain(when (row.stage) {
        "ADVANCE_WEEK" -> week
        "ADVANCE_DAY" -> day
        "DUE" -> due
        "SNOOZE" -> snooze != null
        else -> false
    })
}

private inline fun <T> List<T>.indexedBy(id: (T) -> String): Map<String, T> {
    val records = mutableMapOf<String, T>()
    for (record in this) {
        val key = id(record)
        identifier(key)
        backupCheck(records.put(key, record) == null, BackupError.DUPLICATE_RECORD)
    }
    return records
}

private inline fun <reified T : Enum<T>> enumValue(value: String): T =
    enumValues<T>().firstOrNull { it.name == value } ?: throw BackupRejected(BackupError.UNSUPPORTED_DOMAIN_STATE)

private fun identifier(value: String) = malformed(value.isNotBlank() && value.length <= 256)
private fun timestamp(value: Long?) = malformed(value == null || value in 0..MAX_TIMESTAMP)
private fun date(value: String): LocalDate = parseTemporal {
    LocalDate.parse(value).also { malformed(it.year in 1..9999) }
}
private fun localDateTime(value: String): LocalDateTime = parseTemporal {
    LocalDateTime.parse(value).also { malformed(it.year in 1..9999) }
}
private fun schedule(day: String?, time: String?) {
    domain((day == null) == (time == null))
    day?.let(::date)
    if (time != null) parseTemporal {
        val parsed = LocalTime.parse(time)
        malformed(time.length == 5 && parsed.second == 0 && parsed.nano == 0)
    }
}

private inline fun <T> parseTemporal(parse: () -> T): T = try {
    parse()
} catch (_: DateTimeException) {
    throw BackupRejected(BackupError.MALFORMED_RECORDS)
}

private fun domain(condition: Boolean) = backupCheck(condition, BackupError.UNSUPPORTED_DOMAIN_STATE)
private fun malformed(condition: Boolean) = backupCheck(condition, BackupError.MALFORMED_RECORDS)
private fun relationship(condition: Boolean) = backupCheck(condition, BackupError.INVALID_RELATIONSHIP)
private fun missingRelationship(): Nothing = throw BackupRejected(BackupError.INVALID_RELATIONSHIP)
