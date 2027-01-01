package com.brixavier.tskr.data.backup

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.nio.ByteBuffer
import java.nio.CharBuffer

/** Positional big-endian stream. V2 appends a nullable Skip instant to each occurrence. */
internal object BackupPayloadCodec {
    private const val VERSION = 2

    fun encode(snapshot: BackupSnapshot): ByteArray = PayloadWriter().apply {
        int(VERSION)
        text(snapshot.sourceAppVersion)
        int(snapshot.sourceRoomSchema)
        long(snapshot.createdAtMs)
        records(snapshot.tasks) { write(it) }
        records(snapshot.occurrences) { write(it) }
        records(snapshot.plans) { write(it) }
        records(snapshot.planNotes) { write(it) }
        records(snapshot.planSteps) { write(it) }
        records(snapshot.workPeriods) { write(it) }
        records(snapshot.periodReminders) { write(it) }
        records(snapshot.sessions) { write(it) }
        records(snapshot.alarmRecovery) { write(it) }
    }.bytes()

    fun decode(payload: ByteArray): BackupSnapshot = PayloadReader(payload).run {
        val version = int()
        backupCheck(version in 1..VERSION, BackupError.UNSUPPORTED_VERSION)
        val snapshot = BackupSnapshot(
            sourceAppVersion = text(),
            sourceRoomSchema = int(),
            createdAtMs = long(),
            tasks = records { readTask() },
            occurrences = records { readOccurrence(version) },
            plans = records { readPlan() },
            planNotes = records { readPlanNote() },
            planSteps = records { readPlanStep() },
            workPeriods = records { readWorkPeriod() },
            periodReminders = records { readPeriodReminder() },
            sessions = records { readSession() },
            alarmRecovery = records { readAlarmRecovery() },
        )
        backupCheck(atEnd(), BackupError.MALFORMED_RECORDS)
        snapshot
    }
}

private class PayloadWriter {
    private val buffer = ByteArrayOutputStream()
    private val output = DataOutputStream(buffer)
    private var recordCount = 0

    fun bytes(): ByteArray = buffer.toByteArray()
    fun int(value: Int) { reserve(Int.SIZE_BYTES); output.writeInt(value) }
    fun long(value: Long) { reserve(Long.SIZE_BYTES); output.writeLong(value) }
    fun flag(value: Boolean) { reserve(1); output.writeBoolean(value) }

    fun text(value: String) {
        backupCheck(value.length <= BackupLimits.TEXT_BYTES, BackupError.LIMIT_EXCEEDED)
        val encoded = Charsets.UTF_8.newEncoder().encode(CharBuffer.wrap(value))
        backupCheck(encoded.remaining() <= BackupLimits.TEXT_BYTES, BackupError.LIMIT_EXCEEDED)
        int(encoded.remaining())
        reserve(encoded.remaining())
        output.write(encoded.array(), encoded.arrayOffset() + encoded.position(), encoded.remaining())
    }

    fun optionalText(value: String?) {
        flag(value != null)
        value?.let(::text)
    }

    fun optionalLong(value: Long?) {
        flag(value != null)
        value?.let(::long)
    }

    fun <T> records(values: List<T>, write: (T) -> Unit) {
        recordCount = boundedRecordCount(values.size, recordCount)
        int(values.size)
        values.forEach(write)
    }

    private fun reserve(bytes: Int) {
        backupCheck(bytes <= BackupLimits.PAYLOAD_BYTES - buffer.size(), BackupError.LIMIT_EXCEEDED)
    }

    fun write(row: BackupTask) {
        text(row.id)
        text(row.title)
        optionalText(row.date)
        optionalText(row.time)
        flag(row.isActive)
        text(row.priority)
        text(row.notes)
        text(row.checklist)
        text(row.motivation)
        text(row.recurrenceType)
        int(row.recurrenceInterval)
        flag(row.notify7Days)
        flag(row.notify24Hours)
        flag(row.notifyDueNow)
        optionalText(row.planId)
        text(row.recurrenceDaysOfWeek)
        text(row.recurrenceMonthlyMode)
        text(row.recurrenceYearlyMode)
        text(row.recurrenceOrdinal)
        text(row.recurrenceWeekday)
        int(row.recurrenceYearlyMonth)
        optionalLong(row.createdAtMs)
    }

    fun write(row: BackupOccurrence) {
        text(row.id)
        optionalText(row.templateId)
        text(row.title)
        text(row.priority)
        optionalText(row.date)
        optionalText(row.time)
        text(row.status)
        optionalLong(row.completedAtMs)
        text(row.checklist)
        optionalLong(row.snoozedUntilMs)
        flag(row.notify7Days)
        flag(row.notify24Hours)
        flag(row.notifyDueNow)
        optionalText(row.planId)
        int(row.snoozeCount)
        optionalText(row.nominalRecurrenceDate)
        optionalText(row.legacyRecurrenceCutoff)
        optionalLong(row.skippedAtMs)
    }

    fun write(row: BackupPlan) {
        text(row.id)
        text(row.name)
        text(row.description)
        text(row.icon)
        optionalText(row.deadline)
        text(row.status)
        long(row.createdAtMs)
        text(row.category)
        text(row.categorySource)
        text(row.color)
        text(row.colorSource)
        optionalLong(row.completedAtMs)
    }

    fun write(row: BackupPlanNote) {
        text(row.id)
        text(row.planId)
        text(row.title)
        text(row.content)
        int(row.sortOrder)
        long(row.createdAtMs)
        long(row.updatedAtMs)
    }

    fun write(row: BackupPlanStep) {
        text(row.id)
        text(row.planId)
        text(row.text)
        flag(row.isCompleted)
        int(row.sortOrder)
        long(row.createdAtMs)
        long(row.updatedAtMs)
    }

    fun write(row: BackupWorkPeriod) {
        text(row.occurrenceId)
        text(row.kind)
        text(row.startLocal)
        text(row.endLocal)
    }

    fun write(row: BackupPeriodReminder) {
        text(row.occurrenceId)
        text(row.purpose)
        text(row.localTime)
    }

    fun write(row: BackupSession) {
        text(row.id)
        text(row.occurrenceId)
        text(row.state)
        long(row.startedAtMs)
        optionalLong(row.estimatedDurationMs)
        optionalLong(row.checkDeadlineMs)
        optionalLong(row.endedAtMs)
        optionalText(row.outcome)
    }

    fun write(row: BackupAlarmRecovery) {
        text(row.ownerKind)
        text(row.ownerId)
        text(row.stage)
        optionalText(row.disposition)
        optionalLong(row.snoozedUntilMs)
    }
}

private class PayloadReader(payload: ByteArray) {
    private val input = ByteBuffer.wrap(payload)
    private var recordCount = 0

    fun atEnd() = !input.hasRemaining()
    fun int() = input.int
    fun long() = input.long
    fun flag(): Boolean = when (input.get().toInt()) {
        0 -> false
        1 -> true
        else -> throw BackupRejected(BackupError.MALFORMED_RECORDS)
    }

    fun text(): String {
        val length = int()
        backupCheck(length >= 0, BackupError.MALFORMED_RECORDS)
        backupCheck(length <= BackupLimits.TEXT_BYTES, BackupError.LIMIT_EXCEEDED)
        backupCheck(length <= input.remaining(), BackupError.MALFORMED_RECORDS)
        val field = input.slice().apply { limit(length) }
        val value = Charsets.UTF_8.newDecoder().decode(field).toString()
        input.position(input.position() + length)
        return value
    }

    fun optionalText() = if (flag()) text() else null
    fun optionalLong() = if (flag()) long() else null

    fun <T> records(read: () -> T): List<T> {
        val count = int()
        recordCount = boundedRecordCount(count, recordCount)
        return List(count) { read() }
    }

    fun readTask() = BackupTask(
        id = text(),
        title = text(),
        date = optionalText(),
        time = optionalText(),
        isActive = flag(),
        priority = text(),
        notes = text(),
        checklist = text(),
        motivation = text(),
        recurrenceType = text(),
        recurrenceInterval = int(),
        notify7Days = flag(),
        notify24Hours = flag(),
        notifyDueNow = flag(),
        planId = optionalText(),
        recurrenceDaysOfWeek = text(),
        recurrenceMonthlyMode = text(),
        recurrenceYearlyMode = text(),
        recurrenceOrdinal = text(),
        recurrenceWeekday = text(),
        recurrenceYearlyMonth = int(),
        createdAtMs = optionalLong(),
    )

    fun readOccurrence(version: Int) = BackupOccurrence(
        id = text(),
        templateId = optionalText(),
        title = text(),
        priority = text(),
        date = optionalText(),
        time = optionalText(),
        status = text(),
        completedAtMs = optionalLong(),
        checklist = text(),
        snoozedUntilMs = optionalLong(),
        notify7Days = flag(),
        notify24Hours = flag(),
        notifyDueNow = flag(),
        planId = optionalText(),
        snoozeCount = int(),
        nominalRecurrenceDate = optionalText(),
        legacyRecurrenceCutoff = optionalText(),
        skippedAtMs = if (version >= 2) optionalLong() else null,
    )

    fun readPlan() = BackupPlan(
        id = text(),
        name = text(),
        description = text(),
        icon = text(),
        deadline = optionalText(),
        status = text(),
        createdAtMs = long(),
        category = text(),
        categorySource = text(),
        color = text(),
        colorSource = text(),
        completedAtMs = optionalLong(),
    )

    fun readPlanNote() = BackupPlanNote(
        id = text(),
        planId = text(),
        title = text(),
        content = text(),
        sortOrder = int(),
        createdAtMs = long(),
        updatedAtMs = long(),
    )

    fun readPlanStep() = BackupPlanStep(
        id = text(),
        planId = text(),
        text = text(),
        isCompleted = flag(),
        sortOrder = int(),
        createdAtMs = long(),
        updatedAtMs = long(),
    )

    fun readWorkPeriod() = BackupWorkPeriod(
        occurrenceId = text(),
        kind = text(),
        startLocal = text(),
        endLocal = text(),
    )

    fun readPeriodReminder() = BackupPeriodReminder(
        occurrenceId = text(),
        purpose = text(),
        localTime = text(),
    )

    fun readSession() = BackupSession(
        id = text(),
        occurrenceId = text(),
        state = text(),
        startedAtMs = long(),
        estimatedDurationMs = optionalLong(),
        checkDeadlineMs = optionalLong(),
        endedAtMs = optionalLong(),
        outcome = optionalText(),
    )

    fun readAlarmRecovery() = BackupAlarmRecovery(
        ownerKind = text(),
        ownerId = text(),
        stage = text(),
        disposition = optionalText(),
        snoozedUntilMs = optionalLong(),
    )
}

private fun boundedRecordCount(count: Int, total: Int): Int {
    backupCheck(count >= 0, BackupError.MALFORMED_RECORDS)
    backupCheck(count <= BackupLimits.RECORDS_PER_COLLECTION &&
        count <= BackupLimits.TOTAL_RECORDS - total, BackupError.LIMIT_EXCEEDED)
    return total + count
}
