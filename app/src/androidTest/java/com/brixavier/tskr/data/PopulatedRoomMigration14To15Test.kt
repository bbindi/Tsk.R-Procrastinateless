package com.brixavier.tskr.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.brixavier.tskr.model.Plan
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PopulatedRoomMigration14To15Test {

    private lateinit var context: Context
    private val testDbName = "audit_populated_v14_to_v15_test.db"

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(testDbName)
    }

    @After
    fun tearDown() {
        context.deleteDatabase(testDbName)
    }

    @Test
    fun populatedV14Database_migratesThroughV15AndV16ToV17() = verifyPopulatedUpgrade(14)

    @Test
    fun populatedV15Database_migratesThroughV16ToV17() = verifyPopulatedUpgrade(15)

    @Test
    fun populatedV16Database_preservesSessionsAndRecurrenceEvidence() = verifyPopulatedUpgrade(16)

    @Test
    fun populatedV16Database_preservesAnUntimedActiveSession() = verifyPopulatedUpgrade(16, untimed = true)

    @Test
    fun populatedV17Database_initializesOnlyLiveAlarmOwners() = verifyPopulatedUpgrade(17)

    @Test
    fun populatedV18Database_initializesActivityCheckLedger() = verifyPopulatedUpgrade(18)

    @Test
    fun populatedV19Database_preservesTheAlarmLedgerAndStartsWithNoPeriods() = verifyPopulatedUpgrade(19)

    @Test
    fun populatedV20Database_preservesPeriodWithoutConfiguringReminders() = verifyPopulatedUpgrade(20)

    @Test
    fun populatedV21Database_preservesPeriodReminderAndLedger() = verifyPopulatedUpgrade(21)

    @Test
    fun representativeV6Database_traversesTheDeclaredMigrationChain() = runBlocking<Unit> {
        val file = context.getDatabasePath(testDbName)
        file.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { raw ->
            raw.execSQL("""
                CREATE TABLE reminders (
                    id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, date TEXT NOT NULL, time TEXT NOT NULL,
                    isActive INTEGER NOT NULL, priority TEXT NOT NULL, notes TEXT NOT NULL,
                    subTasksRaw TEXT NOT NULL, motivation TEXT NOT NULL
                )
            """.trimIndent())
            raw.execSQL("INSERT INTO reminders VALUES ('legacy', 'Scheduled', '2030-01-04', '09:15', 1, 'NORMAL', '', 'Check', '')")
            raw.version = 6
        }
        val room = Room.databaseBuilder(context, ReminderDatabase::class.java, testDbName)
            .addMigrations(*ReminderDatabase.MIGRATIONS).build()
        try {
            val task = checkNotNull(room.reminderDao().getReminderById("legacy"))
            assertEquals("2030-01-04", task.date)
            assertEquals("09:15", task.time)
            assertNull(task.createdAtMs)
            val occurrence = checkNotNull(room.reminderDao().getOccurrenceById("legacy"))
            assertEquals(task.date, occurrence.date)
            assertEquals("Check", occurrence.subTasksRaw)
            assertTrue(occurrence.notify7Days && occurrence.notify24Hours && occurrence.notifyDueNow)
            assertEquals(23, room.openHelper.writableDatabase.version)
        } finally {
            room.close()
        }
    }

    private fun seedPreAlarmSchema(version: Int, untimed: Boolean) {
        val configuration = androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(testDbName)
            .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(version) {
                override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) = error("Expected schema 15")

                override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                    assertEquals(15, oldVersion)
                    MIGRATION_15_16.migrate(db)
                    db.execSQL("""
                        INSERT INTO reminder_occurrences VALUES
                        ('occ-recoverable', 'rem-v14-1', 'Completed recurring', 'NORMAL', '2026-12-18',
                         '10:00', 'COMPLETED', 750, 'Checked', NULL, 0, 0, 1, NULL, 0)
                    """.trimIndent())
                    db.execSQL("""
                        INSERT INTO activity_sessions VALUES
                        ('active', 'occ-v14-1', 'CHECK_DUE', 1, 1000, 1000, 2000, 2000, 1, NULL, NULL, 3),
                        ('terminal', 'occ-recoverable', 'ENDED', NULL, 500, NULL, NULL, NULL, NULL, 750, 'COMPLETED', 1)
                    """.trimIndent())
                    if (version >= 17) MIGRATION_16_17.migrate(db)
                    if (version >= 18) MIGRATION_17_18.migrate(db)
                    if (version >= 19) {
                        MIGRATION_18_19.migrate(db)
                        db.execSQL("""
                            UPDATE alarm_state SET generation = 'existing-occurrence'
                            WHERE kind = 'occurrence' AND ownerId = 'occ-v14-1'
                        """.trimIndent())
                        db.execSQL("""
                            UPDATE alarm_state SET generation = 'existing-check', dirty = 0, published = 16
                            WHERE kind = 'activity' AND ownerId = 'active'
                        """.trimIndent())
                    }
                    if (version >= 20) {
                        MIGRATION_19_20.migrate(db)
                        db.execSQL("""
                            INSERT INTO work_periods VALUES ('occ-overdue', 'DATE_ONLY', '2020-01-01', '2020-01-03')
                        """.trimIndent())
                    }
                    if (version >= 21) {
                        MIGRATION_20_21.migrate(db)
                        db.execSQL("""
                            INSERT INTO work_period_reminders VALUES
                            ('occ-overdue', 'END', '2020-01-03T16:00', 1578067200000)
                        """.trimIndent())
                        db.execSQL("""
                            UPDATE alarm_state SET generation = 'period-end', dirty = 0, claimed = 128, published = 128
                            WHERE kind = 'WORK_PERIOD_END' AND ownerId = 'occ-overdue'
                        """.trimIndent())
                    }
                    if (untimed) {
                        db.execSQL("""
                            UPDATE activity_sessions
                            SET state = 'WORKING', estimatedDurationMs = NULL, checkDeadlineEpochMs = NULL,
                                checkDeadlineElapsedMs = NULL, checkDeadlineBootCount = NULL
                            WHERE id = 'active'
                        """.trimIndent())
                    }
                }
            }).build()
        androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory().create(configuration).use {
            assertEquals(version, it.writableDatabase.version)
        }
    }

    private fun verifyPopulatedUpgrade(fromVersion: Int, untimed: Boolean = false) = runBlocking {
        val dbFile = context.getDatabasePath(testDbName)
        dbFile.parentFile?.mkdirs()

        val createdMs = 1710000000000L

        // 1. Build a real Android SQLite v14 database matching exact Room v14 schema
        val rawDb = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        rawDb.execSQL("PRAGMA foreign_keys = ON;")
        rawDb.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `plans` (
                `id` TEXT NOT NULL,
                `name` TEXT NOT NULL,
                `description` TEXT NOT NULL,
                `icon` TEXT NOT NULL,
                `deadline` TEXT,
                `status` TEXT NOT NULL,
                `createdAtMs` INTEGER NOT NULL,
                `category` TEXT NOT NULL,
                `categorySource` TEXT NOT NULL,
                `color` TEXT NOT NULL,
                `colorSource` TEXT NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        rawDb.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `reminders` (
                `id` TEXT NOT NULL,
                `title` TEXT NOT NULL,
                `date` TEXT NOT NULL,
                `time` TEXT NOT NULL,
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
                PRIMARY KEY(`id`),
                FOREIGN KEY(`planId`) REFERENCES `plans`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
            )
            """.trimIndent()
        )
        rawDb.execSQL("CREATE INDEX IF NOT EXISTS `index_reminders_planId` ON `reminders` (`planId`)")
        rawDb.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `reminder_occurrences` (
                `id` TEXT NOT NULL,
                `templateId` TEXT,
                `title` TEXT NOT NULL,
                `priority` TEXT NOT NULL,
                `date` TEXT NOT NULL,
                `time` TEXT NOT NULL,
                `status` TEXT NOT NULL,
                `completedAtMs` INTEGER,
                `subTasksRaw` TEXT NOT NULL,
                `snoozedUntilMs` INTEGER,
                `notify7Days` INTEGER NOT NULL,
                `notify24Hours` INTEGER NOT NULL,
                `notifyDueNow` INTEGER NOT NULL,
                `planId` TEXT,
                `snoozeCount` INTEGER NOT NULL,
                PRIMARY KEY(`id`),
                FOREIGN KEY(`templateId`) REFERENCES `reminders`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL,
                FOREIGN KEY(`planId`) REFERENCES `plans`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
            )
            """.trimIndent()
        )
        rawDb.execSQL("CREATE INDEX IF NOT EXISTS `index_reminder_occurrences_templateId` ON `reminder_occurrences` (`templateId`)")
        rawDb.execSQL("CREATE INDEX IF NOT EXISTS `index_reminder_occurrences_status` ON `reminder_occurrences` (`status`)")
        rawDb.execSQL("CREATE INDEX IF NOT EXISTS `index_reminder_occurrences_date_time` ON `reminder_occurrences` (`date`, `time`)")
        rawDb.execSQL("CREATE INDEX IF NOT EXISTS `index_reminder_occurrences_planId` ON `reminder_occurrences` (`planId`)")
        rawDb.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `plan_note_sections` (
                `id` TEXT NOT NULL,
                `planId` TEXT NOT NULL,
                `title` TEXT NOT NULL,
                `content` TEXT NOT NULL,
                `sortOrder` INTEGER NOT NULL,
                `createdAtMs` INTEGER NOT NULL,
                `updatedAtMs` INTEGER NOT NULL,
                PRIMARY KEY(`id`),
                FOREIGN KEY(`planId`) REFERENCES `plans`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent()
        )
        rawDb.execSQL("CREATE INDEX IF NOT EXISTS `index_plan_note_sections_planId` ON `plan_note_sections` (`planId`)")
        rawDb.execSQL("CREATE INDEX IF NOT EXISTS `index_plan_note_sections_planId_sortOrder` ON `plan_note_sections` (`planId`, `sortOrder`)")
        rawDb.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `plan_steps` (
                `id` TEXT NOT NULL,
                `planId` TEXT NOT NULL,
                `text` TEXT NOT NULL,
                `isCompleted` INTEGER NOT NULL,
                `sortOrder` INTEGER NOT NULL,
                `createdAtMs` INTEGER NOT NULL,
                `updatedAtMs` INTEGER NOT NULL,
                PRIMARY KEY(`id`),
                FOREIGN KEY(`planId`) REFERENCES `plans`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent()
        )
        rawDb.execSQL("CREATE INDEX IF NOT EXISTS `index_plan_steps_planId` ON `plan_steps` (`planId`)")
        rawDb.execSQL("CREATE INDEX IF NOT EXISTS `index_plan_steps_planId_sortOrder` ON `plan_steps` (`planId`, `sortOrder`)")

        // Populate representative v14 records: 2 plans, 2 steps, 2 note sections, 1 reminder, 1 occurrence
        rawDb.execSQL(
            """
            INSERT INTO `plans` VALUES
                ('p-v14-active', 'Wedding Plan V14', 'Venue and music', '', '2026-12-31', 'ACTIVE', $createdMs, 'EVENTS', 'MANUAL', 'PINK', 'MANUAL'),
                ('p-v14-done', 'Legacy Completed V14', 'Already finished', '', NULL, 'COMPLETED', $createdMs, 'HOME', 'AUTOMATIC', 'BLUE', 'CATEGORY')
            """.trimIndent()
        )
        rawDb.execSQL(
            """
            INSERT INTO `plan_steps` VALUES
                ('st-1', 'p-v14-active', 'Book venue', 1, 0, $createdMs, $createdMs),
                ('st-2', 'p-v14-active', 'Send invitations', 0, 1, $createdMs, $createdMs)
            """.trimIndent()
        )
        rawDb.execSQL(
            """
            INSERT INTO `plan_note_sections` VALUES
                ('ns-1', 'p-v14-active', 'Notes', '{"v":1,"blocks":[{"type":"p","text":"Pre-migration rich note"}]}', 0, $createdMs, $createdMs),
                ('ns-2', 'p-v14-active', 'Budget', '{"v":1,"blocks":[{"type":"p","text":"Catering budget 5000"}]}', 1, $createdMs, $createdMs)
            """.trimIndent()
        )
        rawDb.execSQL(
            """
            INSERT INTO `reminders` VALUES
                ('rem-v14-1', 'Pay deposit', '2026-12-20', '10:00', 1, 'IMPORTANT', '', '', '', 'NONE', 1, 1, 1, 1, 'p-v14-active', '', 'DAY_OF_MONTH', 'SPECIFIC_DATE', '', '', 0)
            """.trimIndent()
        )
        rawDb.execSQL(
            """
            INSERT INTO `reminder_occurrences` VALUES
                ('occ-v14-1', 'rem-v14-1', 'Pay deposit', 'IMPORTANT', '2026-12-20', '10:00', 'PENDING', NULL, '', NULL, 1, 1, 1, 'p-v14-active', 0)
            """.trimIndent()
        )
        rawDb.execSQL("UPDATE reminders SET recurrenceType = 'DAILY', subTasksRaw = 'Checklist' WHERE id = 'rem-v14-1'")
        rawDb.execSQL("""
            UPDATE reminder_occurrences
            SET subTasksRaw = 'Checklist', snoozedUntilMs = 1800000000000, snoozeCount = 2
            WHERE id = 'occ-v14-1'
        """.trimIndent())
        rawDb.execSQL("""
            INSERT INTO reminder_occurrences VALUES
                ('occ-overdue', NULL, 'Overdue', 'NORMAL', '2020-01-01', '09:00', 'PENDING', NULL, '', NULL, 0, 0, 1, NULL, 0),
                ('occ-done', NULL, 'Completed', 'NORMAL', '2020-01-01', '09:00', 'COMPLETED', 1577872800000, 'Checked', NULL, 0, 0, 1, NULL, 0)
        """.trimIndent())
        if (fromVersion >= 15) {
            rawDb.execSQL("ALTER TABLE plans ADD COLUMN completedAtMs INTEGER DEFAULT NULL")
            rawDb.execSQL("UPDATE plans SET status = 'ACTIVE' WHERE id = 'p-v14-active'")
            rawDb.execSQL("UPDATE plans SET completedAtMs = $createdMs WHERE id = 'p-v14-done'")
        }
        rawDb.version = minOf(fromVersion, 15)
        assertEquals(minOf(fromVersion, 15), rawDb.version)
        rawDb.close()

        if (fromVersion >= 16) seedPreAlarmSchema(fromVersion, untimed)

        // 2. Open through the production migrations and validate the resulting schema with Room.
        val roomDb = Room.databaseBuilder(context, ReminderDatabase::class.java, testDbName)
            .addMigrations(*ReminderDatabase.MIGRATIONS)
            .allowMainThreadQueries()
            .build()

        try {
            val dao = roomDb.reminderDao()
            val allPlans = dao.getAllPlansFlow().first()
            assertEquals(2, allPlans.size)

            val activePlan = dao.getPlanById("p-v14-active")
            val legacyCompleted = dao.getPlanById("p-v14-done")
            assertNotNull(activePlan)
            assertNotNull(legacyCompleted)
            assertEquals(Plan.STATUS_ACTIVE, activePlan!!.status)
            assertNull(activePlan.completedAtMs)
            assertEquals(Plan.STATUS_COMPLETED, legacyCompleted!!.status)
            assertEquals(createdMs.takeIf { fromVersion >= 15 }, legacyCompleted.completedAtMs)
            assertEquals(createdMs, activePlan.createdAtMs)

            // Verify all child records survived intact
            val steps = dao.getStepsForPlan("p-v14-active")
            assertEquals(2, steps.size)
            assertTrue(steps.first { it.id == "st-1" }.isCompleted)

            val notes = dao.getNoteSectionsForPlan("p-v14-active")
            assertEquals(2, notes.size)
            assertTrue(notes.first { it.id == "ns-1" }.content.contains("Pre-migration rich note"))

            val reminder = dao.getReminderById("rem-v14-1")
            assertNotNull(reminder)
            assertEquals("p-v14-active", reminder!!.planId)

            val occ = dao.getOccurrenceById("occ-v14-1")
            assertNotNull(occ)
            assertTrue(occ!!.isPending())
            assertTrue(roomDb.alarmDao().state("occurrence", occ.id)!!.dirty)
            assertNull(roomDb.alarmDao().state("occurrence", "occ-done"))
            roomDb.openHelper.writableDatabase.query("SELECT COUNT(*) FROM work_periods").use {
                assertTrue(it.moveToFirst())
                assertEquals(if (fromVersion >= 20) 1 else 0, it.getInt(0))
            }
            if (fromVersion >= 20) {
                assertNotNull(roomDb.workPeriodDao().get("occ-overdue"))
                val reminders = roomDb.workPeriodDao().reminders("occ-overdue")
                if (fromVersion == 21) {
                    assertEquals("2020-01-03T16:00", reminders.single().localTime)
                    assertEquals(1578067200000L, reminders.single().resolvedMs)
                    assertEquals(AlarmState("WORK_PERIOD_END", "occ-overdue", "period-end", false, 128, 128, null),
                        roomDb.alarmDao().state("WORK_PERIOD_END", "occ-overdue"))
                } else assertTrue(reminders.isEmpty())
            }
            if (fromVersion >= 19) {
                assertEquals(AlarmState("occurrence", occ.id, "existing-occurrence", true, 0, 0, null),
                    roomDb.alarmDao().state("occurrence", occ.id))
                assertEquals(AlarmState("activity", "active", "existing-check", false, 16, 16, null),
                    roomDb.alarmDao().state("activity", "active"))
            }
            assertEquals("rem-v14-1", occ.templateId)
            assertEquals("p-v14-active", occ.planId)
            assertEquals("2026-12-20", occ.date)
            assertEquals("10:00", occ.time)
            assertEquals("Checklist", occ.subTasksRaw)
            assertEquals(1800000000000L, occ.snoozedUntilMs)
            assertNull(occ.nominalRecurrenceDate)
            assertEquals("2026-12-20", occ.legacyRecurrenceCutoff)
            if (fromVersion >= 16) {
                assertEquals("2026-12-18", dao.getOccurrenceById("occ-recoverable")!!.nominalRecurrenceDate)
                val active = dao.getActiveSession()!!
                assertEquals("occ-v14-1", active.occurrenceId)
                assertEquals(2_000L.takeUnless { untimed }, active.checkDeadlineElapsedMs)
                assertEquals(3, active.revision)
                if (untimed) assertNull(roomDb.alarmDao().state("activity", active.id))
                else assertEquals(16, roomDb.alarmDao().state("activity", active.id)!!.claimed)
                assertNull(dao.getActivitySession("terminal")!!.estimatedDurationMs)
                val moved = dao.rescheduleOccurrence(occ.id, java.time.LocalDate.parse("2026-12-27"), java.time.LocalTime.NOON)!!
                assertNull(moved.nominalRecurrenceDate)
                assertEquals("2026-12-20", moved.legacyRecurrenceCutoff)
                assertEquals(active, dao.getActiveSession())
                assertEquals("2026-12-21", (dao.completeOccurrenceTransaction(occ.id, 3000) as OccurrenceCompletion.Applied).successor!!.date)
            }
            assertEquals(2, occ.snoozeCount)
            assertTrue(reminder.isRecurring())
            assertTrue(dao.getOccurrenceById("occ-overdue")!!.isPending())
            assertEquals(1577872800000L, dao.getOccurrenceById("occ-done")!!.completedAtMs)
            assertNull(dao.getActiveSession())
            roomDb.openHelper.writableDatabase.query("SELECT COUNT(*) FROM activity_sessions").use {
                assertTrue(it.moveToFirst())
                assertEquals(if (fromVersion >= 16) 2 else 0, it.getInt(0))
            }
            roomDb.openHelper.writableDatabase.query("PRAGMA foreign_key_check").use {
                assertTrue(!it.moveToFirst())
            }

            // Verify completion & reactivation work after migration
            val completedAfterMig = dao.completePlanTransaction("p-v14-active", completedAtMs = 1765111111000L)
            assertNotNull(completedAfterMig)
            assertEquals(Plan.STATUS_COMPLETED, completedAfterMig!!.status)
            assertEquals(1765111111000L, completedAfterMig.completedAtMs)

            val reopenedAfterMig = dao.reopenPlanTransaction("p-v14-active")
            assertNotNull(reopenedAfterMig)
            assertEquals(Plan.STATUS_ACTIVE, reopenedAfterMig!!.status)
            assertNull(reopenedAfterMig.completedAtMs)
        } finally {
            roomDb.close()
        }

        // Verify PRAGMA user_version is now 23
        val checkDb = SQLiteDatabase.openDatabase(dbFile.path, null, SQLiteDatabase.OPEN_READONLY)
        assertEquals(23, checkDb.version)
        checkDb.close()
    }
}
