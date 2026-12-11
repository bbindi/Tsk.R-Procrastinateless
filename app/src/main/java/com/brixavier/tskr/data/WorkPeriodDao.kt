package com.brixavier.tskr.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.brixavier.tskr.model.ReminderOccurrence
import com.brixavier.tskr.model.WorkPeriod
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
)

@Dao
abstract class WorkPeriodDao {
    @Query("SELECT * FROM work_periods WHERE occurrenceId = :occurrenceId")
    protected abstract suspend fun findRecord(occurrenceId: String): WorkPeriodRecord?

    @Upsert
    protected abstract suspend fun upsertRecord(record: WorkPeriodRecord)

    suspend fun get(occurrenceId: String): WorkPeriod? {
        val record = findRecord(occurrenceId) ?: return null
        return when (record.kind) {
            WorkPeriodKind.DATE_ONLY -> WorkPeriod.DateOnly(
                LocalDate.parse(record.startLocal), LocalDate.parse(record.endLocal)
            )
            WorkPeriodKind.TIMED -> WorkPeriod.Timed(
                LocalDateTime.parse(record.startLocal), LocalDateTime.parse(record.endLocal)
            )
        }
    }

    suspend fun set(occurrenceId: String, period: WorkPeriod) {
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
    abstract suspend fun remove(occurrenceId: String)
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
