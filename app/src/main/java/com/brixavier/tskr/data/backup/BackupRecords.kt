package com.brixavier.tskr.data.backup

internal data class BackupSnapshot(
    val sourceAppVersion: String,
    val sourceRoomSchema: Int,
    val createdAtMs: Long,
    val tasks: List<BackupTask> = emptyList(),
    val occurrences: List<BackupOccurrence> = emptyList(),
    val plans: List<BackupPlan> = emptyList(),
    val planNotes: List<BackupPlanNote> = emptyList(),
    val planSteps: List<BackupPlanStep> = emptyList(),
    val workPeriods: List<BackupWorkPeriod> = emptyList(),
    val periodReminders: List<BackupPeriodReminder> = emptyList(),
    val sessions: List<BackupSession> = emptyList(),
    val alarmRecovery: List<BackupAlarmRecovery> = emptyList(),
)

internal data class BackupTask(
    val id: String,
    val title: String,
    val date: String?,
    val time: String?,
    val isActive: Boolean,
    val priority: String,
    val notes: String,
    val checklist: String,
    val motivation: String,
    val recurrenceType: String,
    val recurrenceInterval: Int,
    val notify7Days: Boolean,
    val notify24Hours: Boolean,
    val notifyDueNow: Boolean,
    val planId: String?,
    val recurrenceDaysOfWeek: String,
    val recurrenceMonthlyMode: String,
    val recurrenceYearlyMode: String,
    val recurrenceOrdinal: String,
    val recurrenceWeekday: String,
    val recurrenceYearlyMonth: Int,
    val createdAtMs: Long?,
)

internal data class BackupOccurrence(
    val id: String,
    val templateId: String?,
    val title: String,
    val priority: String,
    val date: String?,
    val time: String?,
    val status: String,
    val completedAtMs: Long?,
    val checklist: String,
    val snoozedUntilMs: Long?,
    val notify7Days: Boolean,
    val notify24Hours: Boolean,
    val notifyDueNow: Boolean,
    val planId: String?,
    val snoozeCount: Int,
    val nominalRecurrenceDate: String?,
    val legacyRecurrenceCutoff: String?,
    val skippedAtMs: Long? = null,
)

internal data class BackupPlan(
    val id: String,
    val name: String,
    val description: String,
    val icon: String,
    val deadline: String?,
    val status: String,
    val createdAtMs: Long,
    val category: String,
    val categorySource: String,
    val color: String,
    val colorSource: String,
    val completedAtMs: Long?,
)

internal data class BackupPlanNote(
    val id: String,
    val planId: String,
    val title: String,
    val content: String,
    val sortOrder: Int,
    val createdAtMs: Long,
    val updatedAtMs: Long,
)

internal data class BackupPlanStep(
    val id: String,
    val planId: String,
    val text: String,
    val isCompleted: Boolean,
    val sortOrder: Int,
    val createdAtMs: Long,
    val updatedAtMs: Long,
)

internal data class BackupWorkPeriod(
    val occurrenceId: String,
    val kind: String,
    val startLocal: String,
    val endLocal: String,
)

internal data class BackupPeriodReminder(
    val occurrenceId: String,
    val purpose: String,
    val localTime: String,
)

internal data class BackupSession(
    val id: String,
    val occurrenceId: String,
    val state: String,
    val startedAtMs: Long,
    val estimatedDurationMs: Long?,
    val checkDeadlineMs: Long?,
    val endedAtMs: Long?,
    val outcome: String?,
)

internal data class BackupAlarmRecovery(
    val ownerKind: String,
    val ownerId: String,
    val stage: String,
    val disposition: String?,
    val snoozedUntilMs: Long?,
)

internal enum class BackupError {
    UNSUPPORTED_FORMAT,
    UNSUPPORTED_VERSION,
    UNSUPPORTED_ENCRYPTION,
    INVALID_PASSPHRASE,
    AUTHENTICATION_FAILED,
    CORRUPT_ARCHIVE,
    LIMIT_EXCEEDED,
    MALFORMED_RECORDS,
    DUPLICATE_RECORD,
    INVALID_RELATIONSHIP,
    UNSUPPORTED_DOMAIN_STATE,
    IO_FAILURE,
    CRYPTO_FAILURE,
}

internal sealed interface BackupResult<out T> {
    data class Success<T>(val value: T) : BackupResult<T>
    data class Rejected(val error: BackupError) : BackupResult<Nothing>
}

internal class BackupRejected(val error: BackupError) : RuntimeException()

internal fun backupCheck(condition: Boolean, error: BackupError) {
    if (!condition) throw BackupRejected(error)
}

internal object BackupLimits {
    const val PAYLOAD_BYTES = 8 * 1024 * 1024
    const val TEXT_BYTES = 256 * 1024
    const val RECORDS_PER_COLLECTION = 20_000
    const val TOTAL_RECORDS = 40_000
}
