package com.brixavier.tskr.data

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PopulatedRoom15To22HostTest {
    @Test fun preservesPopulatedSchema15ThroughProductionMigrations() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "populated-room15-to22.db"
        assertFalse(context.getDatabasePath(name).exists())
        try {
            val legacy = seedLegacyDatabase(context, name)
            val room = Room.databaseBuilder(context, ReminderDatabase::class.java, name)
                .addMigrations(*ReminderDatabase.MIGRATIONS)
                .addCallback(ReminderDatabase.ALARM_SCHEMA_CALLBACK)
                .build()
            try {
                val sql = room.openHelper.writableDatabase
                assertEquals(23, sql.version)
                val query: (String) -> Cursor = { sql.query(it) }
                for ((table, snapshot) in legacy) {
                    val projection = snapshot.columns.joinToString { """ "$it" """.trim() }
                    assertEquals(table, snapshot, readTable(query, table, projection))
                }
                assertEquals(listOf(listOf("ok")), rows(query, "PRAGMA integrity_check"))
                assertTrue(rows(query, "PRAGMA foreign_key_check").isEmpty())

                for (table in listOf("activity_sessions", "work_periods", "work_period_reminders")) {
                    assertEquals(table, listOf(listOf("0")), rows(query, "SELECT COUNT(*) FROM $table"))
                }
                assertEquals(listOf(listOf("0")), rows(query, "SELECT COUNT(*) FROM reminders WHERE createdAtMs IS NOT NULL"))
                val indexNames = rows(query, "SELECT name FROM sqlite_master WHERE type = 'index'").flatten()
                assertTrue(indexNames.containsAll(listOf(
                    "index_reminders_planId", "index_reminder_occurrences_templateId",
                    "index_reminder_occurrences_date_time", "index_reminder_occurrences_status",
                    "index_reminder_occurrences_planId", "index_plan_steps_planId_sortOrder",
                    "index_plan_note_sections_planId_sortOrder", "index_alarm_state_dirty"
                )))
                val triggerNames = rows(query, "SELECT name FROM sqlite_master WHERE type = 'trigger'").flatten()
                assertTrue(triggerNames.containsAll(listOf(
                    "schedule_guard_reminder_occurrences_update", "alarm_occurrence_update",
                    "alarm_activity_insert", "alarm_period_config_insert"
                )))

                val dao = room.reminderDao()
                val pending = requireNotNull(dao.getOccurrenceById("pending"))
                val completed = requireNotNull(dao.getOccurrenceById("completed"))
                assertTrue(pending.isPending())
                assertNull(pending.skippedAtMs)
                assertNull(completed.skippedAtMs)
                assertFalse(completed.isPending())
                assertNull(pending.nominalRecurrenceDate)
                assertEquals("2026-12-20", pending.legacyRecurrenceCutoff)
                assertEquals("2026-12-19", completed.nominalRecurrenceDate)
                assertNull(dao.getActiveSession())
                val ledger = requireNotNull(room.alarmDao().state("occurrence", "pending"))
                assertTrue(ledger.dirty)
                assertEquals(0, ledger.claimed)
                assertNull(room.alarmDao().state("occurrence", "completed"))
                assertEquals(listOf(listOf("occurrence", "pending")),
                    rows(query, "SELECT kind, ownerId FROM alarm_state"))

                assertThrows(SQLiteConstraintException::class.java) {
                    sql.execSQL("UPDATE reminder_occurrences SET time = NULL WHERE id = 'pending'")
                }
                assertEquals(pending, dao.getOccurrenceById("pending"))
                sql.execSQL("UPDATE reminder_occurrences SET time = '10:05' WHERE id = 'pending'")
                val rescheduled = requireNotNull(room.alarmDao().state("occurrence", "pending"))
                assertNotEquals(ledger.generation, rescheduled.generation)
            } finally {
                room.close()
            }
        } finally {
            context.deleteDatabase(name)
        }
    }

    @Test fun populated22PreservesAllColumnsAndLedgerGenerations() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "populated-room22-to23.db"
        assertFalse(context.getDatabasePath(name).exists())
        try {
            seedLegacyDatabase(context, name)
            val config = SupportSQLiteOpenHelper.Configuration.builder(context).name(name)
                .callback(object : SupportSQLiteOpenHelper.Callback(22) {
                    override fun onCreate(db: SupportSQLiteDatabase) = error("Expected populated schema 15")
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                        assertEquals(15, oldVersion)
                        ReminderDatabase.MIGRATIONS.filter { it.startVersion in 15..21 }.forEach { it.migrate(db) }
                    }
                }).build()
            val tables = listOf("plans", "reminders", "reminder_occurrences", "plan_steps",
                "plan_note_sections", "work_periods", "work_period_reminders", "activity_sessions", "alarm_state")
            val before = FrameworkSQLiteOpenHelperFactory().create(config).use { helper ->
                val sql = helper.writableDatabase
                assertEquals(22, sql.version)
                sql.execSQL("""INSERT INTO reminder_occurrences VALUES
                    ('skipped','template','Pay deposit','IMPORTANT','2026-12-18','11:00','SKIPPED',
                    NULL,'Checklist',NULL,1,1,1,'legacy-plan',1,'2026-12-17',NULL),
                    ('period',NULL,'Period','NORMAL',NULL,NULL,'PENDING',
                    NULL,'',NULL,0,0,0,'legacy-plan',0,NULL,NULL)""")
                sql.execSQL("INSERT INTO work_periods VALUES('period','DATE_ONLY','2026-12-10','2026-12-12')")
                sql.execSQL("INSERT INTO work_period_reminders VALUES('period','END','2026-12-12T16:00',NULL)")
                sql.execSQL("""INSERT INTO activity_sessions VALUES('active','pending','WORKING',1,
                    1797000000000,100,1797000000100,1200,3,NULL,NULL,7)""")
                sql.execSQL("UPDATE alarm_state SET claimed=12, published=4 WHERE ownerId='pending'")
                tables.associateWith { table ->
                    sql.query("SELECT * FROM $table ORDER BY rowid").use {
                        TableSnapshot(it.columnNames.toList(), readRows(it)).also { snapshot ->
                            assertTrue(table, snapshot.values.isNotEmpty())
                        }
                    }
                }
            }
            val room = Room.databaseBuilder(context, ReminderDatabase::class.java, name)
                .addMigrations(*ReminderDatabase.MIGRATIONS)
                .addCallback(ReminderDatabase.ALARM_SCHEMA_CALLBACK).build()
            try {
                val sql = room.openHelper.writableDatabase
                assertEquals(23, sql.version)
                val query: (String) -> Cursor = { sql.query(it) }
                for ((table, snapshot) in before) {
                    val columns = snapshot.columns.joinToString { "\"$it\"" }
                    assertEquals(table, snapshot.values, rows(query, "SELECT $columns FROM $table ORDER BY rowid"))
                }
                assertTrue(rows(query, "PRAGMA foreign_key_check").isEmpty())
                assertEquals(listOf(listOf("ok")), rows(query, "PRAGMA integrity_check"))
                val old = room.reminderDao().getOccurrencesForTemplate("template")
                assertEquals(setOf("PENDING", "COMPLETED", "SKIPPED"), old.map { it.status }.toSet())
                assertTrue(old.all { it.skippedAtMs == null })
                assertTrue(rows(query, "SELECT id FROM reminder_occurrences WHERE skippedAtMs IS NOT NULL").isEmpty())
                assertNull(room.alarmDao().state("occurrence", "skipped"))
            } finally {
                room.close()
            }
        } finally {
            context.deleteDatabase(name)
        }
    }

    private fun seedLegacyDatabase(context: Context, name: String): Map<String, TableSnapshot> {
        val file = context.getDatabasePath(name)
        file.parentFile?.mkdirs()
        return SQLiteDatabase.openOrCreateDatabase(file, null).use { raw ->
            raw.setForeignKeyConstraintsEnabled(true)
            // DDL and Room identity from the retained V2.2.0 (13) bundle, with no V3 tables.
            val schema = checkNotNull(javaClass.getResourceAsStream("/room/schema-15-v2.2.0.sql"))
                .bufferedReader().use { it.readText() }
            schema.split(';').map(String::trim).filter(String::isNotEmpty).forEach { raw.execSQL(it) }
            // Adapt the retained populated Android migration fixture to a recurring task and its history.
            raw.execSQL("""
                INSERT INTO plans VALUES
                ('legacy-plan', 'Synthetic Plan', 'Plan description', '', '2026-12-31', 'ACTIVE',
                 1765111111000, 'EVENTS', 'MANUAL', 'PINK', 'MANUAL', NULL)
            """.trimIndent())
            raw.execSQL("""
                INSERT INTO reminders VALUES
                ('template', 'Pay deposit', '2026-12-20', '10:00', 1, 'IMPORTANT', 'Task notes', 'Checklist', '',
                 'DAILY', 1, 1, 1, 1, 'legacy-plan', '', 'DAY_OF_MONTH', 'SPECIFIC_DATE', '', '', 0)
            """.trimIndent())
            raw.execSQL("""
                INSERT INTO reminder_occurrences VALUES
                ('pending', 'template', 'Pay deposit', 'IMPORTANT', '2026-12-20', '10:00', 'PENDING',
                 NULL, 'Checklist', 1800000000000, 1, 1, 1, 'legacy-plan', 2),
                ('completed', 'template', 'Pay deposit', 'IMPORTANT', '2026-12-19', '10:00', 'COMPLETED',
                 1797674400000, 'Checked', NULL, 1, 1, 1, 'legacy-plan', 0)
            """.trimIndent())
            raw.execSQL("""
                INSERT INTO plan_note_sections VALUES
                ('note', 'legacy-plan', 'Notes', '{"v":1,"blocks":[{"type":"p","text":"Pre-migration rich note"}]}',
                 0, 1765111111000, 1765111111000)
            """.trimIndent())
            raw.execSQL("""
                INSERT INTO plan_steps VALUES
                ('step', 'legacy-plan', 'Book venue', 1, 0, 1765111111000, 1765111111000)
            """.trimIndent())
            val query: (String) -> Cursor = { raw.rawQuery(it, null) }
            assertEquals(15, raw.version)
            assertEquals(listOf(listOf("4663e394602dcb63997987021a68ace0")),
                rows(query, "SELECT identity_hash FROM room_master_table WHERE id = 42"))
            assertTrue(rows(query, "PRAGMA foreign_key_check").isEmpty())
            listOf("plans", "reminders", "reminder_occurrences", "plan_note_sections", "plan_steps")
                .associateWith { readTable(query, it, "*") }
        }
    }

    private data class TableSnapshot(val columns: List<String>, val values: List<List<String?>>)

    private fun readTable(query: (String) -> Cursor, table: String, projection: String) =
        query("SELECT $projection FROM $table ORDER BY id").use { cursor ->
            TableSnapshot(cursor.columnNames.toList(), readRows(cursor))
        }

    private fun rows(query: (String) -> Cursor, sql: String) = query(sql).use(::readRows)

    private fun readRows(cursor: Cursor): List<List<String?>> = buildList {
        while (cursor.moveToNext()) add(List(cursor.columnCount) { cursor.getString(it) })
    }
}
