package com.brixavier.tskr.data

import androidx.room.Dao
import androidx.room.Query

@Dao
interface AlarmDao {
    @Query("SELECT * FROM alarm_state WHERE kind = :kind AND ownerId = :ownerId")
    suspend fun state(kind: String, ownerId: String): AlarmState?

    @Query("""
        SELECT * FROM alarm_state WHERE dirty = 1 AND
            (kind > :afterKind OR (kind = :afterKind AND ownerId > :afterId))
        ORDER BY kind, ownerId LIMIT :limit
    """)
    suspend fun dirty(limit: Int, afterKind: String = "", afterId: String = ""): List<AlarmState>

    @Query("UPDATE alarm_state SET dirty = 1 WHERE kind = :kind AND ownerId = :id")
    suspend fun markDirty(kind: String, id: String)

    @Query("UPDATE alarm_state SET dirty = 1")
    suspend fun reapply()

    @Query("""
        UPDATE alarm_state SET dirty = 0
        WHERE kind = :kind AND ownerId = :id AND generation = :generation AND claimed = :claimed
    """)
    suspend fun applied(kind: String, id: String, generation: String, claimed: Int): Int

    @Query("DELETE FROM alarm_state WHERE kind = :kind AND ownerId = :id AND generation = :generation")
    suspend fun remove(kind: String, id: String, generation: String)

    @Query("""
        UPDATE alarm_state SET claimed = claimed | :purpose, dirty = 1
        WHERE kind = :kind AND ownerId = :id AND generation = :generation AND (claimed & :purpose) = 0
    """)
    suspend fun claim(kind: String, id: String, generation: String, purpose: Int): Int

    @Query("""
        UPDATE alarm_state SET published = published | :purpose
        WHERE kind = :kind AND ownerId = :id AND generation = :generation
    """)
    suspend fun published(kind: String, id: String, generation: String, purpose: Int): Int

    @Query("""
        UPDATE alarm_state SET legacySnoozeMs = :deadline, dirty = 1, generation = lower(hex(randomblob(16))),
            claimed = 0, published = 0 WHERE kind = 'template' AND ownerId = :id
    """)
    suspend fun snoozeTemplate(id: String, deadline: Long): Int

    @Query("""
        UPDATE alarm_state SET generation = lower(hex(randomblob(16))), dirty = 1,
            claimed = CASE WHEN legacySnoozeMs IS NOT NULL THEN claimed ELSE claimed & published END
        WHERE kind = :kind AND ownerId = :id AND generation = :generation
    """)
    suspend fun rotatePeriodResolution(kind: String, id: String, generation: String)

    @Query("""
        UPDATE alarm_state SET generation = lower(hex(randomblob(16))), dirty = 1,
            legacySnoozeMs = :deadline, claimed = 0, published = 0
        WHERE kind = :kind AND ownerId = :id
    """)
    suspend fun snoozePeriod(kind: String, id: String, deadline: Long)

    @Query("""
        SELECT EXISTS (SELECT 1 FROM reminder_occurrences
            WHERE status = 'PENDING' AND (templateId = :id OR (id = :id AND templateId IS NULL)))
    """)
    suspend fun hasPendingOccurrence(id: String): Boolean
}
