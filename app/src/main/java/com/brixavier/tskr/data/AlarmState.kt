package com.brixavier.tskr.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Entity(tableName = "alarm_state", primaryKeys = ["kind", "ownerId"], indices = [Index("dirty")])
data class AlarmState(
    val kind: String,
    val ownerId: String,
    val generation: String,
    val dirty: Boolean,
    val claimed: Int,
    val published: Int,
    val legacySnoozeMs: Long?
)

val MIGRATION_17_18 = object : Migration(17, 18) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE alarm_state (
                kind TEXT NOT NULL, ownerId TEXT NOT NULL, generation TEXT NOT NULL,
                dirty INTEGER NOT NULL, claimed INTEGER NOT NULL, published INTEGER NOT NULL,
                legacySnoozeMs INTEGER, PRIMARY KEY(kind, ownerId)
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX index_alarm_state_dirty ON alarm_state(dirty)")
        installAlarmTriggers(db)
        db.execSQL("""
            INSERT INTO alarm_state
            SELECT 'occurrence', id, lower(hex(randomblob(16))), 1, 0, 0, NULL
            FROM reminder_occurrences WHERE status = 'PENDING'
        """.trimIndent())
        db.execSQL("""
            INSERT INTO alarm_state
            SELECT 'template', r.id, lower(hex(randomblob(16))), 1, 0, 0, NULL
            FROM reminders r WHERE r.isActive = 1 AND NOT EXISTS (
                SELECT 1 FROM reminder_occurrences o
                WHERE (o.templateId = r.id OR (o.templateId IS NULL AND o.id = r.id)) AND o.status = 'PENDING'
            )
        """.trimIndent())
    }
}

val MIGRATION_18_19 = object : Migration(18, 19) {
    override fun migrate(db: SupportSQLiteDatabase) {
        installActivityAlarmTriggers(db)
        db.execSQL("""
            INSERT INTO alarm_state
            SELECT 'activity', id, lower(hex(randomblob(16))), 1,
                CASE WHEN state = 'CHECK_DUE' THEN 16 ELSE 0 END, 0, NULL
            FROM activity_sessions
            WHERE activeSlot = 1 AND (state = 'CHECK_DUE' OR checkDeadlineEpochMs IS NOT NULL)
        """.trimIndent())
    }
}

fun installActivityAlarmTriggers(db: SupportSQLiteDatabase) {
    // CHECK_DUE is itself the durable claim, committed with the session transition.
    val replace = """
        DELETE FROM alarm_state WHERE kind = 'activity' AND ownerId = NEW.id;
        INSERT INTO alarm_state VALUES ('activity', NEW.id, lower(hex(randomblob(16))), 1,
            CASE WHEN NEW.state = 'CHECK_DUE' THEN 16 ELSE 0 END, 0, NULL);
    """.trimIndent()
    db.execSQL("""
        CREATE TRIGGER IF NOT EXISTS alarm_activity_insert AFTER INSERT ON activity_sessions
        WHEN NEW.activeSlot = 1 AND (NEW.state = 'CHECK_DUE' OR NEW.checkDeadlineEpochMs IS NOT NULL)
        BEGIN $replace END
    """.trimIndent())
    db.execSQL("""
        CREATE TRIGGER IF NOT EXISTS alarm_activity_update AFTER UPDATE ON activity_sessions
        WHEN (OLD.activeSlot = 1 AND (OLD.state = 'CHECK_DUE' OR OLD.checkDeadlineEpochMs IS NOT NULL))
          OR (NEW.activeSlot = 1 AND (NEW.state = 'CHECK_DUE' OR NEW.checkDeadlineEpochMs IS NOT NULL))
        BEGIN $replace END
    """.trimIndent())
    db.execSQL("""
        CREATE TRIGGER IF NOT EXISTS alarm_activity_delete AFTER DELETE ON activity_sessions
        WHEN OLD.activeSlot = 1 AND (OLD.state = 'CHECK_DUE' OR OLD.checkDeadlineEpochMs IS NOT NULL)
        BEGIN
            DELETE FROM alarm_state WHERE kind = 'activity' AND ownerId = OLD.id;
            INSERT INTO alarm_state VALUES ('activity', OLD.id, lower(hex(randomblob(16))), 1, 0, 0, NULL);
        END
    """.trimIndent())
}

fun installAlarmTriggers(db: SupportSQLiteDatabase) {
    fun invalidate(kind: String, id: String) =
        """
            DELETE FROM alarm_state WHERE kind = '$kind' AND ownerId = $id;
            INSERT INTO alarm_state VALUES ('$kind', $id, lower(hex(randomblob(16))), 1, 0, 0, NULL);
        """.trimIndent()

    // Only invalidate a real template fallback when a pending occurrence takes or releases ownership.
    fun updateFallback(owner: String) = """
        UPDATE alarm_state SET generation = lower(hex(randomblob(16))), dirty = 1,
            claimed = 0, published = 0, legacySnoozeMs = NULL
            WHERE kind = 'template' AND ownerId = $owner;
        INSERT INTO alarm_state
            SELECT 'template', r.id, lower(hex(randomblob(16))), 1, 0, 0, NULL
            FROM reminders r WHERE r.id = $owner AND r.isActive = 1 AND r.date IS NOT NULL AND r.time IS NOT NULL AND
                NOT EXISTS (SELECT 1 FROM alarm_state a WHERE a.kind = 'template' AND a.ownerId = r.id) AND
                NOT EXISTS (SELECT 1 FROM reminder_occurrences o
                    WHERE (o.templateId = r.id OR (o.templateId IS NULL AND o.id = r.id)) AND o.status = 'PENDING');
    """.trimIndent()

    db.execSQL("""
        CREATE TRIGGER IF NOT EXISTS alarm_occurrence_insert AFTER INSERT ON reminder_occurrences
        WHEN NEW.status = 'PENDING' AND NEW.date IS NOT NULL AND NEW.time IS NOT NULL BEGIN
            ${invalidate("occurrence", "NEW.id")}
            ${updateFallback("COALESCE(NEW.templateId, NEW.id)")}
        END
    """.trimIndent())
    db.execSQL("""
        CREATE TRIGGER IF NOT EXISTS alarm_occurrence_delete AFTER DELETE ON reminder_occurrences
        WHEN OLD.status = 'PENDING' AND OLD.date IS NOT NULL AND OLD.time IS NOT NULL BEGIN
            ${invalidate("occurrence", "OLD.id")}
            ${updateFallback("COALESCE(OLD.templateId, OLD.id)")}
        END
    """.trimIndent())
    db.execSQL("""
        CREATE TRIGGER IF NOT EXISTS alarm_occurrence_update AFTER UPDATE ON reminder_occurrences
        WHEN ((OLD.status = 'PENDING' AND OLD.date IS NOT NULL AND OLD.time IS NOT NULL) OR
              (NEW.status = 'PENDING' AND NEW.date IS NOT NULL AND NEW.time IS NOT NULL)) AND (
            OLD.status IS NOT NEW.status OR OLD.templateId IS NOT NEW.templateId OR
            OLD.date IS NOT NEW.date OR OLD.time IS NOT NEW.time OR
            OLD.snoozedUntilMs IS NOT NEW.snoozedUntilMs OR
            OLD.snoozeCount IS NOT NEW.snoozeCount OR OLD.notify7Days IS NOT NEW.notify7Days OR
            OLD.notify24Hours IS NOT NEW.notify24Hours OR OLD.notifyDueNow IS NOT NEW.notifyDueNow
        ) BEGIN
            UPDATE alarm_state SET generation = lower(hex(randomblob(16))), dirty = 1,
                claimed = CASE WHEN NEW.status = 'PENDING' AND OLD.status = NEW.status
                    AND OLD.snoozedUntilMs = NEW.snoozedUntilMs AND OLD.snoozeCount = NEW.snoozeCount
                    THEN claimed & 8 ELSE 0 END,
                published = CASE WHEN NEW.status = 'PENDING' AND OLD.status = NEW.status
                    AND OLD.snoozedUntilMs = NEW.snoozedUntilMs AND OLD.snoozeCount = NEW.snoozeCount
                    THEN published & 8 ELSE 0 END
                WHERE kind = 'occurrence' AND ownerId = NEW.id;
            INSERT INTO alarm_state
                SELECT 'occurrence', NEW.id, lower(hex(randomblob(16))), 1, 0, 0, NULL
                WHERE NOT EXISTS (SELECT 1 FROM alarm_state WHERE kind = 'occurrence' AND ownerId = NEW.id);
        END
    """.trimIndent())

    db.execSQL("""
        CREATE TRIGGER IF NOT EXISTS alarm_template_insert AFTER INSERT ON reminders
        WHEN NEW.isActive = 1 AND NEW.date IS NOT NULL AND NEW.time IS NOT NULL BEGIN ${updateFallback("NEW.id")} END
    """.trimIndent())
    db.execSQL("""
        CREATE TRIGGER IF NOT EXISTS alarm_template_delete AFTER DELETE ON reminders
        WHEN OLD.date IS NOT NULL AND OLD.time IS NOT NULL
        BEGIN ${invalidate("template", "OLD.id")} END
    """.trimIndent())
    db.execSQL("""
        CREATE TRIGGER IF NOT EXISTS alarm_template_update AFTER UPDATE ON reminders
        WHEN OLD.isActive IS NOT NEW.isActive OR OLD.date IS NOT NEW.date OR
            OLD.time IS NOT NEW.time OR
            OLD.notify7Days IS NOT NEW.notify7Days OR OLD.notify24Hours IS NOT NEW.notify24Hours OR
            OLD.notifyDueNow IS NOT NEW.notifyDueNow
        BEGIN
            ${updateFallback("NEW.id")}
            DELETE FROM alarm_state WHERE kind = 'occurrence' AND ownerId IN (
                SELECT id FROM reminder_occurrences WHERE OLD.isActive IS NOT NEW.isActive
                    AND (templateId = NEW.id OR (templateId IS NULL AND id = NEW.id)) AND status = 'PENDING' AND date IS NOT NULL AND time IS NOT NULL
            );
            INSERT INTO alarm_state
                SELECT 'occurrence', id, lower(hex(randomblob(16))), 1, 0, 0, NULL
                FROM reminder_occurrences WHERE OLD.isActive IS NOT NEW.isActive
                    AND (templateId = NEW.id OR (templateId IS NULL AND id = NEW.id)) AND status = 'PENDING' AND date IS NOT NULL AND time IS NOT NULL;
        END
    """.trimIndent())
}
