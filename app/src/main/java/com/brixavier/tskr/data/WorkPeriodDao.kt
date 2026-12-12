package com.brixavier.tskr.data

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Transaction
import androidx.room.ForeignKey
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.brixavier.tskr.model.ReminderOccurrence
import com.brixavier.tskr.model.WorkPeriod
import com.brixavier.tskr.model.WorkPeriodEligibility
import com.brixavier.tskr.model.WorkPeriodResult
import com.brixavier.tskr.model.workPeriodState
import kotlinx.coroutines.flow.Flow
import com.brixavier.tskr.model.WorkPeriodIssue
import com.brixavier.tskr.model.WorkPeriodReminderConfig
import com.brixavier.tskr.model.WorkPeriodReminderPurpose
import com.brixavier.tskr.model.WorkPeriodSchedule
import com.brixavier.tskr.model.futureOccurrenceEpoch
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime

enum class WorkPeriodKind { DATE_ONLY, TIMED }

@Entity(
    tableName = "work_periods",
    foreignKeys = [
        ForeignKey(
            entity = ReminderOccurrence::class,
            parentColumns = ["id"],
            childColumns = ["occurrenceId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class WorkPeriodRecord(
    @PrimaryKey val occurrenceId: String,
    val kind: WorkPeriodKind,
    val startLocal: String,
    val endLocal: String
) {
    fun range(): WorkPeriod = when (kind) {
        WorkPeriodKind.DATE_ONLY -> WorkPeriod.DateOnly(LocalDate.parse(startLocal), LocalDate.parse(endLocal))
        WorkPeriodKind.TIMED -> WorkPeriod.Timed(LocalDateTime.parse(startLocal), LocalDateTime.parse(endLocal))
    }
}

private const val OWNER_QUERY = """
    SELECT o.id, o.status, p.*,
        (r.recurrenceType IS NOT NULL AND r.recurrenceType != 'NONE'
            OR o.nominalRecurrenceDate IS NOT NULL OR o.legacyRecurrenceCutoff IS NOT NULL) AS recurring,
        COALESCE(r.isActive, o.templateId IS NULL) AS active
    FROM reminder_occurrences o
    LEFT JOIN reminders r ON r.id = COALESCE(o.templateId, o.id)
    LEFT JOIN work_periods p ON p.occurrenceId = o.id
"""

data class WorkPeriodOwner(
    val id: String,
    val status: String,
    val recurring: Boolean,
    val active: Boolean,
    @Embedded val record: WorkPeriodRecord?
) {
    fun eligibility() = when {
        status == ReminderOccurrence.STATUS_COMPLETED -> WorkPeriodEligibility.COMPLETED
        recurring -> WorkPeriodEligibility.RECURRING
        status != ReminderOccurrence.STATUS_PENDING || !active -> WorkPeriodEligibility.INELIGIBLE
        else -> WorkPeriodEligibility.ELIGIBLE
    }

    fun state(clock: Clock) = workPeriodState(id, eligibility(), record?.range(), clock)
}

data class CalendarWorkPeriodRecord(
    val title: String,
    val status: String,
    val planId: String?,
    @Embedded val period: WorkPeriodRecord
)

@Dao
abstract class WorkPeriodDao {
    @Query("""
        SELECT p.*, COALESCE(r.title, o.title) AS title, o.status, o.planId
        FROM work_periods p
        JOIN reminder_occurrences o ON p.occurrenceId = o.id
        LEFT JOIN reminders r ON r.id = COALESCE(o.templateId, o.id)
        WHERE o.status IN ('PENDING', 'COMPLETED')
            AND substr(p.startLocal, 1, 10) <= :lastDate
            AND substr(p.endLocal, 1, 10) >= :firstDate
            AND (p.kind = 'DATE_ONLY' OR substr(p.endLocal, 1, 10) > :firstDate
                OR trim(substr(p.endLocal, 12), '0:.') != '')
    """)
    abstract fun observeCalendarPeriods(firstDate: String, lastDate: String): Flow<List<CalendarWorkPeriodRecord>>
    @Query(OWNER_QUERY)
    abstract fun observeOwners(): Flow<List<WorkPeriodOwner>>

    @Query(OWNER_QUERY + " WHERE o.id = :occurrenceId")
    abstract suspend fun owner(occurrenceId: String): WorkPeriodOwner?

    @Query("SELECT * FROM work_period_reminders WHERE occurrenceId = :id ORDER BY purpose")
    abstract suspend fun reminders(id: String): List<WorkPeriodReminder>

    @Query("SELECT * FROM work_period_reminders WHERE occurrenceId = :id AND purpose = :purpose")
    abstract suspend fun reminder(id: String, purpose: WorkPeriodReminderPurpose): WorkPeriodReminder?

    @Query("UPDATE work_period_reminders SET resolvedMs = :epoch WHERE occurrenceId = :id AND purpose = :purpose")
    abstract suspend fun rememberResolution(id: String, purpose: WorkPeriodReminderPurpose, epoch: Long?)

    @Upsert
    protected abstract suspend fun writeReminder(row: WorkPeriodReminder)

    @Query("DELETE FROM work_period_reminders WHERE occurrenceId = :id AND purpose = :purpose")
    protected abstract suspend fun deleteReminder(id: String, purpose: WorkPeriodReminderPurpose)

    @Query("SELECT * FROM reminder_occurrences WHERE id = :id")
    protected abstract suspend fun occurrence(id: String): ReminderOccurrence?

    @Transaction
    open suspend fun schedule(id: String): WorkPeriodSchedule? {
        val row = occurrence(id) ?: return null
        return WorkPeriodSchedule(row.date, row.time, row.snoozedUntilMs,
            listOf(row.notify7Days, row.notify24Hours, row.notifyDueNow), get(id),
            reminders(id).associate { it.purpose to LocalDateTime.parse(it.localTime) })
    }

    @Query("""
        UPDATE reminder_occurrences SET date = :date, time = :time, snoozedUntilMs = NULL
        WHERE id = :id
    """)
    protected abstract suspend fun restorePointSchedule(id: String, date: String, time: String)

    @Transaction
    open suspend fun configure(
        id: String,
        expected: WorkPeriodSchedule,
        period: WorkPeriod,
        config: WorkPeriodReminderConfig,
        clock: Clock,
        authorizeConversion: Boolean = false
    ): WorkPeriodResult {
        val current = owner(id) ?: return WorkPeriodResult.MissingOccurrence
        val eligibility = current.eligibility()
        if (eligibility != WorkPeriodEligibility.ELIGIBLE) return WorkPeriodResult.Ineligible(eligibility)
        if (schedule(id) != expected || (expected.period == null && !authorizeConversion)) {
            return WorkPeriodResult.Conflict
        }
        val issue = workPeriodState(id, eligibility, period, clock).issue
        if (issue != null) return WorkPeriodResult.Invalid(issue)
        val times = config.localTimes(period, clock.zone)
            ?: return WorkPeriodResult.Invalid(WorkPeriodIssue.INVALID_REMINDER_CONFIGURATION)
        set(id, period)
        for (purpose in WorkPeriodReminderPurpose.entries) {
            val local = times[purpose]
            if (local == expected.reminders[purpose]) continue
            if (local == null) deleteReminder(id, purpose)
            else writeReminder(WorkPeriodReminder(id, purpose, local.toString()))
        }
        return WorkPeriodResult.Success
    }

    @Query("""
        UPDATE reminders SET date = :date, time = :time
        WHERE id = (SELECT COALESCE(templateId, id) FROM reminder_occurrences WHERE id = :id)
    """)
    protected abstract suspend fun restorePointTemplate(id: String, date: String, time: String)

    @Transaction
    open suspend fun convertToPoint(
        id: String,
        expected: WorkPeriodSchedule,
        local: LocalDateTime,
        clock: Clock,
        authorizeConversion: Boolean
    ): WorkPeriodResult {
        val current = owner(id) ?: return WorkPeriodResult.MissingOccurrence
        val eligibility = current.eligibility()
        if (eligibility != WorkPeriodEligibility.ELIGIBLE) return WorkPeriodResult.Ineligible(eligibility)
        if (!authorizeConversion || expected.period == null || schedule(id) != expected) {
            return WorkPeriodResult.Conflict
        }
        if (local.second != 0 || local.nano != 0 || futureOccurrenceEpoch(
                local.toLocalDate(), local.toLocalTime(), clock.millis(), clock.zone
            ) == null
        ) return WorkPeriodResult.Invalid(WorkPeriodIssue.INVALID_POINT_SCHEDULE)
        remove(id)
        val date = local.toLocalDate().toString()
        val time = local.toLocalTime().toString()
        restorePointSchedule(id, date, time)
        restorePointTemplate(id, date, time)
        return WorkPeriodResult.Success
    }

    @Transaction
    open suspend fun change(
        occurrenceId: String,
        expected: WorkPeriod?,
        replacement: WorkPeriod?,
        clock: Clock
    ): WorkPeriodResult {
        val current = owner(occurrenceId) ?: return WorkPeriodResult.MissingOccurrence
        val eligibility = current.eligibility()
        if (eligibility != WorkPeriodEligibility.ELIGIBLE) return WorkPeriodResult.Ineligible(eligibility)
        if (current.record?.range() != expected || replacement == null || expected == null ||
            reminders(occurrenceId).isNotEmpty()
        ) {
            return WorkPeriodResult.Conflict
        }
        val issue = workPeriodState(occurrenceId, eligibility, replacement, clock).issue
        if (issue != null) return WorkPeriodResult.Invalid(issue)
        set(occurrenceId, replacement)
        return WorkPeriodResult.Success
    }
    @Query("SELECT * FROM work_periods WHERE occurrenceId = :occurrenceId")
    protected abstract suspend fun findRecord(occurrenceId: String): WorkPeriodRecord?

    @Upsert
    protected abstract suspend fun upsertRecord(record: WorkPeriodRecord)

    suspend fun get(occurrenceId: String): WorkPeriod? = findRecord(occurrenceId)?.range()

    private suspend fun set(occurrenceId: String, period: WorkPeriod) {
        val record = when (period) {
            is WorkPeriod.DateOnly -> WorkPeriodRecord(
                occurrenceId, WorkPeriodKind.DATE_ONLY, period.start.toString(), period.endInclusive.toString()
            )
            is WorkPeriod.Timed -> WorkPeriodRecord(
                occurrenceId, WorkPeriodKind.TIMED, period.start.toString(), period.endExclusive.toString()
            )
        }
        upsertRecord(record)
    }

    @Query("DELETE FROM work_periods WHERE occurrenceId = :occurrenceId")
    protected abstract suspend fun remove(occurrenceId: String)
}

val MIGRATION_19_20 = object : Migration(19, 20) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE `work_periods` (
                `occurrenceId` TEXT NOT NULL PRIMARY KEY,
                `kind` TEXT NOT NULL,
                `startLocal` TEXT NOT NULL,
                `endLocal` TEXT NOT NULL,
                FOREIGN KEY(`occurrenceId`) REFERENCES `reminder_occurrences`(`id`)
                    ON UPDATE NO ACTION ON DELETE CASCADE
            )
        """.trimIndent())
    }
}
