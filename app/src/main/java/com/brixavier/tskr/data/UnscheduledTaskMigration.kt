package com.brixavier.tskr.data

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_21_22 = object : Migration(21, 22) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // Stage the child rows before dropping any parent. The ledger and sessions
        // stay in place, and no mutation triggers run during the row copies.
        val tables = listOf("reminders", "reminder_occurrences", "work_periods", "work_period_reminders")
        for (table in tables) db.execSQL("CREATE TEMP TABLE backup22_$table AS SELECT * FROM $table")
        val triggers = db.query("""
            SELECT name FROM sqlite_master WHERE type = 'trigger' AND tbl_name IN
                ('reminders', 'reminder_occurrences', 'work_periods', 'work_period_reminders')
        """.trimIndent()).use { cursor ->
            buildList { while (cursor.moveToNext()) add(cursor.getString(0)) }
        }
        for (trigger in triggers) db.execSQL("DROP TRIGGER " + quoteSqlIdentifier(trigger))
        for (table in tables.asReversed()) db.execSQL("DROP TABLE $table")

        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `reminders` (`id` TEXT NOT NULL,
                `title` TEXT NOT NULL,
                `date` TEXT,
                `time` TEXT,
                `isActive` INTEGER NOT NULL,
                `priority` TEXT NOT NULL,
                `notes` TEXT NOT NULL,
                `subTasksRaw` TEXT NOT NULL,
                `motivation` TEXT NOT NULL,
                `recurrenceType` TEXT NOT NULL,
                `recurrenceInterval` INTEGER NOT NULL,
                `notify7Days` INTEGER NOT NULL,
                `notify24Hours` INTEGER NOT NULL,
                `notifyDueNow` INTEGER NOT NULL,
                `planId` TEXT,
                `recurrenceDaysOfWeek` TEXT NOT NULL,
                `recurrenceMonthlyMode` TEXT NOT NULL,
                `recurrenceYearlyMode` TEXT NOT NULL,
                `recurrenceOrdinal` TEXT NOT NULL,
                `recurrenceWeekday` TEXT NOT NULL,
                `recurrenceYearlyMonth` INTEGER NOT NULL,
                `createdAtMs` INTEGER,
                PRIMARY KEY(`id`),
                FOREIGN KEY(`planId`) REFERENCES `plans`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )
        """.trimIndent())
        db.execSQL("""
            INSERT INTO reminders (`id`, `title`, `date`, `time`, `isActive`, `priority`, `notes`, `subTasksRaw`, `motivation`, `recurrenceType`, `recurrenceInterval`, `notify7Days`, `notify24Hours`, `notifyDueNow`, `planId`, `recurrenceDaysOfWeek`, `recurrenceMonthlyMode`, `recurrenceYearlyMode`, `recurrenceOrdinal`, `recurrenceWeekday`, `recurrenceYearlyMonth`)
            SELECT `id`, `title`, `date`, `time`, `isActive`, `priority`, `notes`, `subTasksRaw`, `motivation`, `recurrenceType`, `recurrenceInterval`, `notify7Days`, `notify24Hours`, `notifyDueNow`, `planId`, `recurrenceDaysOfWeek`, `recurrenceMonthlyMode`, `recurrenceYearlyMode`, `recurrenceOrdinal`, `recurrenceWeekday`, `recurrenceYearlyMonth` FROM backup22_reminders
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_reminders_planId` ON `reminders` (`planId`)")

        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `reminder_occurrences` (`id` TEXT NOT NULL,
                `templateId` TEXT,
                `title` TEXT NOT NULL,
                `priority` TEXT NOT NULL,
                `date` TEXT,
                `time` TEXT,
                `status` TEXT NOT NULL,
                `completedAtMs` INTEGER,
                `subTasksRaw` TEXT NOT NULL,
                `snoozedUntilMs` INTEGER,
                `notify7Days` INTEGER NOT NULL,
                `notify24Hours` INTEGER NOT NULL,
                `notifyDueNow` INTEGER NOT NULL,
                `planId` TEXT,
                `snoozeCount` INTEGER NOT NULL,
                `nominalRecurrenceDate` TEXT,
                `legacyRecurrenceCutoff` TEXT,
                PRIMARY KEY(`id`),
                FOREIGN KEY(`templateId`) REFERENCES `reminders`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL ,
                FOREIGN KEY(`planId`) REFERENCES `plans`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )
        """.trimIndent())
        db.execSQL("""
            INSERT INTO reminder_occurrences (`id`, `templateId`, `title`, `priority`, `date`, `time`, `status`, `completedAtMs`, `subTasksRaw`, `snoozedUntilMs`, `notify7Days`, `notify24Hours`, `notifyDueNow`, `planId`, `snoozeCount`, `nominalRecurrenceDate`, `legacyRecurrenceCutoff`)
            SELECT `id`, `templateId`, `title`, `priority`, `date`, `time`, `status`, `completedAtMs`, `subTasksRaw`, `snoozedUntilMs`, `notify7Days`, `notify24Hours`, `notifyDueNow`, `planId`, `snoozeCount`, `nominalRecurrenceDate`, `legacyRecurrenceCutoff` FROM backup22_reminder_occurrences
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_reminder_occurrences_templateId` ON `reminder_occurrences` (`templateId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_reminder_occurrences_status` ON `reminder_occurrences` (`status`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_reminder_occurrences_date_time` ON `reminder_occurrences` (`date`, `time`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_reminder_occurrences_planId` ON `reminder_occurrences` (`planId`)")

        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `work_periods` (`occurrenceId` TEXT NOT NULL,
                `kind` TEXT NOT NULL,
                `startLocal` TEXT NOT NULL,
                `endLocal` TEXT NOT NULL,
                PRIMARY KEY(`occurrenceId`),
                FOREIGN KEY(`occurrenceId`) REFERENCES `reminder_occurrences`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )
        """.trimIndent())
        db.execSQL("""
            INSERT INTO work_periods (`occurrenceId`, `kind`, `startLocal`, `endLocal`)
            SELECT `occurrenceId`, `kind`, `startLocal`, `endLocal` FROM backup22_work_periods
        """.trimIndent())

        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `work_period_reminders` (`occurrenceId` TEXT NOT NULL,
                `purpose` TEXT NOT NULL,
                `localTime` TEXT NOT NULL,
                `resolvedMs` INTEGER,
                PRIMARY KEY(`occurrenceId`,
                `purpose`),
                FOREIGN KEY(`occurrenceId`) REFERENCES `work_periods`(`occurrenceId`) ON UPDATE NO ACTION ON DELETE CASCADE )
        """.trimIndent())
        db.execSQL("""
            INSERT INTO work_period_reminders (`occurrenceId`, `purpose`, `localTime`, `resolvedMs`)
            SELECT `occurrenceId`, `purpose`, `localTime`, `resolvedMs` FROM backup22_work_period_reminders
        """.trimIndent())

        for (table in tables.asReversed()) db.execSQL("DROP TABLE backup22_$table")
        installScheduleGuards(db)
        installAlarmTriggers(db)
        installWorkPeriodAlarmTriggers(db)
        db.query("PRAGMA foreign_key_check").use { check(!it.moveToFirst()) { "Invalid foreign keys after Room 22 migration" } }
    }
}

private fun quoteSqlIdentifier(name: String): String {
    val quote = "\""
    return quote + name.replace(quote, quote + quote) + quote
}

internal fun installScheduleGuards(db: SupportSQLiteDatabase) {
    for (table in listOf("reminders", "reminder_occurrences")) {
        val extra = if (table == "reminders") "NEW.recurrenceType != 'NONE'" else
            "NEW.snoozedUntilMs IS NOT NULL OR NEW.nominalRecurrenceDate IS NOT NULL OR NEW.legacyRecurrenceCutoff IS NOT NULL"
        for (event in listOf("INSERT", "UPDATE")) {
            val newPoint = if (event == "UPDATE") "(OLD.date IS NOT NEW.date OR OLD.time IS NOT NEW.time) AND " else ""
            db.execSQL("""
                CREATE TRIGGER IF NOT EXISTS schedule_guard_${table}_${event.lowercase()} BEFORE $event ON $table
                WHEN (NEW.date IS NULL) != (NEW.time IS NULL)
                    OR (NEW.date IS NOT NULL AND ${newPoint}(trim(NEW.date) = '' OR trim(NEW.time) = ''))
                    OR (NEW.date IS NULL AND (NEW.notify7Days != 0 OR NEW.notify24Hours != 0
                        OR NEW.notifyDueNow != 0 OR $extra))
                BEGIN SELECT RAISE(ABORT, 'Invalid task schedule'); END
            """.trimIndent())
        }
    }
}
