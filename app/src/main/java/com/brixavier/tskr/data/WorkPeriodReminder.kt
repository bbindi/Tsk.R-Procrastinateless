package com.brixavier.tskr.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.brixavier.tskr.model.WorkPeriodReminderPurpose

@Entity(
    tableName = "work_period_reminders",
    primaryKeys = ["occurrenceId", "purpose"],
    foreignKeys = [ForeignKey(
        entity = WorkPeriodRecord::class,
        parentColumns = ["occurrenceId"],
        childColumns = ["occurrenceId"],
        onDelete = ForeignKey.CASCADE
    )]
)
data class WorkPeriodReminder(
    val occurrenceId: String,
    val purpose: WorkPeriodReminderPurpose,
    val localTime: String,
    val resolvedMs: Long? = null
)

val MIGRATION_20_21 = object : Migration(20, 21) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE work_period_reminders (
                occurrenceId TEXT NOT NULL, purpose TEXT NOT NULL, localTime TEXT NOT NULL, resolvedMs INTEGER,
                PRIMARY KEY(occurrenceId, purpose),
                FOREIGN KEY(occurrenceId) REFERENCES work_periods(occurrenceId) ON DELETE CASCADE
            )
        """.trimIndent())
        installWorkPeriodAlarmTriggers(db)
        // Already attached schema-20 periods have no reminder configuration. Retire their ordinary tokens.
        db.execSQL("""
            UPDATE alarm_state SET dirty = 1
            WHERE kind = 'occurrence' AND ownerId IN (SELECT occurrenceId FROM work_periods)
        """.trimIndent())
    }
}

fun installWorkPeriodAlarmTriggers(db: SupportSQLiteDatabase) {
    for ((event, row) in listOf("INSERT" to "NEW", "DELETE" to "OLD", "UPDATE OF localTime" to "NEW")) {
        val suffix = event.substringBefore(' ').lowercase()
        val kind = "'WORK_PERIOD_' || $row.purpose"
        db.execSQL("""
            CREATE TRIGGER IF NOT EXISTS alarm_period_config_$suffix AFTER $event ON work_period_reminders
            BEGIN
                INSERT OR REPLACE INTO alarm_state VALUES ($kind, $row.occurrenceId,
                    lower(hex(randomblob(16))), 1, 0, 0, NULL);
            END
        """.trimIndent())
    }
    for ((event, row) in listOf("INSERT" to "NEW", "DELETE" to "OLD")) {
        db.execSQL("""
            CREATE TRIGGER IF NOT EXISTS alarm_period_mode_${event.lowercase()} AFTER $event ON work_periods
            WHEN EXISTS (SELECT 1 FROM reminder_occurrences WHERE id = $row.occurrenceId
                AND date IS NOT NULL AND time IS NOT NULL)
                OR EXISTS (SELECT 1 FROM alarm_state WHERE kind = 'occurrence' AND ownerId = $row.occurrenceId)
            BEGIN
                INSERT OR REPLACE INTO alarm_state VALUES ('occurrence', $row.occurrenceId,
                    lower(hex(randomblob(16))), 1, 0, 0, NULL);
            END
        """.trimIndent())
    }
    db.execSQL("""
        CREATE TRIGGER IF NOT EXISTS alarm_period_range AFTER UPDATE ON work_periods
        WHEN OLD.kind != NEW.kind OR OLD.startLocal != NEW.startLocal OR OLD.endLocal != NEW.endLocal
        BEGIN
            UPDATE alarm_state SET generation = lower(hex(randomblob(16))), dirty = 1,
                claimed = claimed & ~published
            WHERE ownerId = NEW.occurrenceId AND kind LIKE 'WORK_PERIOD_%';
        END
    """.trimIndent())
    db.execSQL("""
        CREATE TRIGGER IF NOT EXISTS alarm_period_status AFTER UPDATE OF status ON reminder_occurrences
        WHEN OLD.status != NEW.status
        BEGIN
            UPDATE alarm_state SET generation = lower(hex(randomblob(16))), dirty = 1,
                claimed = claimed & published, legacySnoozeMs = NULL
            WHERE ownerId = NEW.id AND kind LIKE 'WORK_PERIOD_%';
        END
    """.trimIndent())
    db.execSQL("""
        CREATE TRIGGER IF NOT EXISTS alarm_period_active AFTER UPDATE OF isActive ON reminders
        WHEN OLD.isActive != NEW.isActive
        BEGIN
            UPDATE alarm_state SET generation = lower(hex(randomblob(16))), dirty = 1,
                claimed = claimed & published, legacySnoozeMs = NULL
            WHERE kind LIKE 'WORK_PERIOD_%' AND ownerId IN (
                SELECT id FROM reminder_occurrences WHERE COALESCE(templateId, id) = NEW.id
            );
        END
    """.trimIndent())
}
