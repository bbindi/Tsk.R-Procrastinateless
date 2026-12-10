package com.brixavier.tskr.model

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "activity_sessions",
    indices = [Index(value = ["activeSlot"], unique = true), Index(value = ["occurrenceId"])]
)
data class ActivitySession(
    @PrimaryKey val id: String,
    // Retain only the opaque occurrence ID when the associated record is deleted.
    val occurrenceId: String,
    val state: ActivitySessionState,
    val activeSlot: Int?,
    val startedAtEpochMs: Long,
    val estimatedDurationMs: Long?,
    val checkDeadlineEpochMs: Long?,
    val checkDeadlineElapsedMs: Long?,
    val checkDeadlineBootCount: Int?,
    val endedAtEpochMs: Long? = null,
    val outcome: ActivitySessionOutcome? = null,
    val revision: Long = 0
) {
    init {
        if (state == ActivitySessionState.ENDED) {
            require(activeSlot == null && endedAtEpochMs != null && outcome != null)
        } else {
            require(activeSlot == ACTIVE_SLOT && endedAtEpochMs == null && outcome == null)
        }
        require((checkDeadlineElapsedMs == null) == (checkDeadlineBootCount == null))
    }

    fun remainingMs(time: ActivitySessionTime): Long? {
        if (state == ActivitySessionState.ENDED) return null
        if (state == ActivitySessionState.CHECK_DUE) return 0
        val deadline = checkDeadlineEpochMs ?: return null
        if (checkDeadlineBootCount != null && checkDeadlineBootCount == time.bootCount) {
            return (checkNotNull(checkDeadlineElapsedMs) - time.elapsedRealtimeMs).coerceAtLeast(0)
        }
        return (deadline - time.epochMs).coerceAtLeast(0)
    }

    companion object {
        const val ACTIVE_SLOT = 1
    }
}

enum class ActivitySessionState { WORKING, CHECK_DUE, ENDED }

enum class ActivitySessionOutcome { COMPLETED, STOPPED, DEFERRED, INVALIDATED }

data class ActivitySessionTime(
    val epochMs: Long,
    val elapsedRealtimeMs: Long,
    val bootCount: Int?
) {
    init {
        require(epochMs >= 0 && elapsedRealtimeMs >= 0)
        require(bootCount == null || bootCount >= 0)
    }

    companion object {
        fun now(context: Context): ActivitySessionTime {
            val boot = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
            return ActivitySessionTime(System.currentTimeMillis(), SystemClock.elapsedRealtime(), boot.takeIf { it >= 0 })
        }
    }

    internal fun accepts(durationMs: Long?): Boolean =
        durationMs == null || durationMs > 0 &&
            durationMs <= Long.MAX_VALUE - epochMs &&
            (bootCount == null || durationMs <= Long.MAX_VALUE - elapsedRealtimeMs)
}

data class ActivitySessionToken(val id: String, val revision: Long)

sealed interface StartActivitySessionResult {
    data class Started(val session: ActivitySession) : StartActivitySessionResult
    data class AlreadyActive(val session: ActivitySession) : StartActivitySessionResult
    data class Conflict(val session: ActivitySession) : StartActivitySessionResult
    data object IneligibleOccurrence : StartActivitySessionResult
    data object InvalidDuration : StartActivitySessionResult
    data object StaleReplacement : StartActivitySessionResult
}

sealed interface ChangeActivitySessionResult {
    data class Changed(val session: ActivitySession) : ChangeActivitySessionResult
    data class AlreadyEnded(val session: ActivitySession) : ChangeActivitySessionResult
    data object Stale : ChangeActivitySessionResult
    data object InvalidTransition : ChangeActivitySessionResult
}
