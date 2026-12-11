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

@Dao
abstract class WorkPeriodDao {
    @Query(OWNER_QUERY)
    abstract fun observeOwners(): Flow<List<WorkPeriodOwner>>

    @Query(OWNER_QUERY + " WHERE o.id = :occurrenceId")
    abstract suspend fun owner(occurrenceId: String): WorkPeriodOwner?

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
        if (current.record?.range() != expected || (replacement == null && expected == null)) {
            return WorkPeriodResult.Conflict
        }
        if (replacement == null) {
            remove(occurrenceId)
        } else {
            val issue = workPeriodState(occurrenceId, eligibility, replacement, clock).issue
            if (issue != null) return WorkPeriodResult.Invalid(issue)
            set(occurrenceId, replacement)
        }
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
