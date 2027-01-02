package com.brixavier.tskr.scheduler

import android.Manifest
import android.app.NotificationManager
import android.app.NotificationChannel
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.room.withTransaction
import com.brixavier.tskr.MainActivity
import com.brixavier.tskr.R
import com.brixavier.tskr.data.ReminderDatabase
import com.brixavier.tskr.model.ActivitySession
import com.brixavier.tskr.model.ActivitySessionState
import com.brixavier.tskr.model.ActivitySessionTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.abs

internal data class ActivityStatusIdentity(val sessionId: String, val occurrenceId: String) {
    fun matches(session: ActivitySession): Boolean =
        session.id == sessionId && session.occurrenceId == occurrenceId && session.activeSlot == ActivitySession.ACTIVE_SLOT
}

internal data class ActivityStatusCountdown(val anchorEpochMs: Long, val remainingMs: Long)

internal data class ActivityStatusPresentation(
    val identity: ActivityStatusIdentity,
    val revision: Long,
    val title: String,
    val countdown: ActivityStatusCountdown?
)

internal fun activityStatusPresentation(
    session: ActivitySession?,
    title: String?,
    time: ActivitySessionTime,
    dismissedSessionId: String?
): ActivityStatusPresentation? {
    if (session == null || title == null || session.state != ActivitySessionState.WORKING ||
        session.activeSlot != ActivitySession.ACTIVE_SLOT || session.id == dismissedSessionId
    ) return null
    val remaining = session.remainingMs(time)
    val countdown = if (remaining == null) null else {
        if (remaining <= 0 || remaining > Long.MAX_VALUE - time.epochMs) return null
        ActivityStatusCountdown(time.epochMs + remaining, remaining)
    }
    return ActivityStatusPresentation(ActivityStatusIdentity(session.id, session.occurrenceId),
        session.revision, title, countdown)
}

internal fun activityStatusAllowed(appEnabled: Boolean, channelImportance: Int?): Boolean =
    appEnabled && channelImportance != NotificationManager.IMPORTANCE_NONE

internal fun shouldRequestActivityPromotion(
    sdk: Int,
    timed: Boolean,
    hasPermission: () -> Boolean,
    canPostPromoted: () -> Boolean
): Boolean = sdk >= Build.VERSION_CODES.BAKLAVA && timed && hasPermission() && canPostPromoted()

internal data class PostedActivityStatus(
    val identity: ActivityStatusIdentity,
    val revision: Long,
    val title: String,
    val anchorEpochMs: Long?,
    val promotionRequested: Boolean = false
) {
    fun matches(presentation: ActivityStatusPresentation, requestPromotion: Boolean = false): Boolean {
        if (identity != presentation.identity || revision != presentation.revision ||
            title != presentation.title || promotionRequested != requestPromotion
        ) return false
        val nextAnchor = presentation.countdown?.anchorEpochMs
        // Wall and elapsed clocks are sampled separately, so tolerate small sampling differences.
        return if (anchorEpochMs != null && nextAnchor != null) abs(anchorEpochMs - nextAnchor) < 1_000
        else anchorEpochMs == nextAnchor
    }
}

internal data class RecentActivityStatus(
    val identity: ActivityStatusIdentity,
    val revision: Long,
    val expiresElapsedMs: Long?
) {
    fun mayHaveBeenDismissed(next: ActivityStatusPresentation, nowElapsedMs: Long): Boolean =
        next.identity == identity && next.revision == revision && (expiresElapsedMs == null || nowElapsedMs < expiresElapsedMs)
}

/** Best-effort presentation, fed by existing reconciliation. Room remains the only session authority. */
internal object ActivityStatusNotification {
    private const val TAG = "activity-status"
    private const val CHANNEL = "activity_status"
    private const val ID = 0
    private const val PREFS = "activity_status_presentation"
    private const val DISMISSED = "dismissed_session"
    private const val SESSION = "status_session"
    private const val OCCURRENCE = "status_occurrence"
    private const val REVISION = "status_revision"
    private const val PROMOTION = "status_promotion_requested"
    private const val SCHEME = "tskr-activity-status"
    const val MANAGE_ACTION = "com.brixavier.tskr.MANAGE_ACTIVITY_STATUS"
    private const val DISMISS_ACTION = "com.brixavier.tskr.DISMISS_ACTIVITY_STATUS"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Mutex()
    private val refreshes = Channel<Context>(Channel.CONFLATED)
    private var recent: RecentActivityStatus? = null

    init {
        scope.launch {
            for (context in refreshes) {
                bestEffort { refreshCurrent(context) }
            }
        }
    }

    // Ordinary changes can coalesce. Skip and recovery await the same serialized refresh.
    fun requestRefresh(context: Context) {
        refreshes.trySend(context.applicationContext)
    }

    // Read the current session under the same lock as publication and dismissal. An older
    // cleanup must never blindly cancel the shared tag after another session has started.
    suspend fun refreshCurrent(context: Context) = lock.withLock { refresh(context.applicationContext) }

    fun manageIdentity(intent: Intent): ActivityStatusIdentity? =
        readIdentity(intent, MANAGE_ACTION, "manage")

    private fun readIdentity(intent: Intent, action: String, route: String): ActivityStatusIdentity? {
        val uri = intent.data ?: return null
        val path = uri.pathSegments
        if (intent.action != action || uri.scheme != SCHEME || uri.authority != route ||
            path.size != 2 || path.any { it.isBlank() || it.length > 128 }
        ) return null
        return ActivityStatusIdentity(path[0], path[1])
    }

    suspend fun isCurrent(context: Context, identity: ActivityStatusIdentity): Boolean {
        val db = ReminderDatabase.getDatabase(context)
        return db.withTransaction {
            val dao = db.reminderDao()
            val session = dao.getActiveSession() ?: return@withTransaction false
            identity.matches(session) && dao.isSessionEligible(identity.occurrenceId)
        }
    }

    private suspend fun refresh(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val db = ReminderDatabase.getDatabase(context)
        val presentation = db.withTransaction {
            val dao = db.reminderDao()
            val session = dao.getActiveSession() ?: return@withTransaction null
            if (!dao.isSessionEligible(session.occurrenceId)) return@withTransaction null
            val occurrence = dao.getOccurrenceById(session.occurrenceId)
            activityStatusPresentation(session, occurrence?.title, ActivitySessionTime.now(context),
                prefs.getString(DISMISSED, null))
        }
        val posted = manager.activeNotifications.firstOrNull { it.tag == TAG && it.id == ID }?.notification
        if (presentation == null || !activityStatusAllowed(
                manager.areNotificationsEnabled(), manager.getNotificationChannel(CHANNEL)?.importance
            )
        ) {
            if (posted != null) manager.cancel(TAG, ID)
            recent = null
            return
        }
        val previous = posted?.let {
            val extra = it.extras
            val sessionId = extra.getString(SESSION) ?: return@let null
            val occurrenceId = extra.getString(OCCURRENCE) ?: return@let null
            PostedActivityStatus(ActivityStatusIdentity(sessionId, occurrenceId), extra.getLong(REVISION),
                extra.getCharSequence(android.app.Notification.EXTRA_TITLE)?.toString().orEmpty(),
                it.`when`.takeIf { _ -> extra.getBoolean(android.app.Notification.EXTRA_SHOW_CHRONOMETER) },
                extra.getBoolean(PROMOTION))
        }

        val elapsedNow = SystemClock.elapsedRealtime()
        // A resume racing a user swipe must not revive the card before its delete intent is delivered.
        if (posted == null && recent?.mayHaveBeenDismissed(presentation, elapsedNow) == true) return

        if (manager.getNotificationChannel(CHANNEL) == null) {
            manager.createNotificationChannel(NotificationChannel(CHANNEL, context.getString(R.string.activity_status_channel),
                NotificationManager.IMPORTANCE_LOW).apply {
                setSound(null, null)
                enableVibration(false)
            })
        }

        val destination = intent(context, MainActivity::class.java, MANAGE_ACTION, "manage", presentation.identity)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val manage = PendingIntent.getActivity(context, 0, destination, PendingIntent.FLAG_IMMUTABLE)
        val delete = PendingIntent.getBroadcast(context, 0,
            intent(context, ActivityStatusDismissReceiver::class.java, DISMISS_ACTION, "dismiss", presentation.identity),
            PendingIntent.FLAG_IMMUTABLE)
        val genericTitle = context.getString(R.string.activity_manage_heading)
        val publicVersion = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(genericTitle)
            .setContentText(context.getString(R.string.activity_status_generic))
            .setShowWhen(false)
            .build()
        val builder = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setSubText(genericTitle)
            .setContentTitle(presentation.title)
            .setContentText(context.getString(if (presentation.countdown == null) R.string.activity_no_timer_status
                else R.string.activity_until_check_in))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion)
            .setContentIntent(manage)
            .addAction(0, context.getString(R.string.activity_status_manage), manage)
            .setDeleteIntent(delete)
            .addExtras(Bundle().apply {
                putString(SESSION, presentation.identity.sessionId)
                putString(OCCURRENCE, presentation.identity.occurrenceId)
                putLong(REVISION, presentation.revision)
            })
        val countdown = presentation.countdown
        if (countdown != null) {
            builder.setWhen(countdown.anchorEpochMs).setShowWhen(true)
                .setUsesChronometer(true).setChronometerCountDown(true)
                .setTimeoutAfter(countdown.remainingMs)
        } else {
            builder.setShowWhen(false)
        }

        val eligibleToRequest = shouldRequestActivityPromotion(
            sdk = Build.VERSION.SDK_INT,
            timed = countdown != null,
            hasPermission = {
                context.checkSelfPermission(Manifest.permission.POST_PROMOTED_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            },
            canPostPromoted = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
                    runCatching { manager.canPostPromotedNotifications() }.getOrDefault(false)
                } else {
                    false
                }
            }
        )
        val candidate = builder.setRequestPromotedOngoing(eligibleToRequest).build()
        val requestPromotion = eligibleToRequest &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA &&
            runCatching { candidate.hasPromotableCharacteristics() }.getOrDefault(false)
        if (previous?.matches(presentation, requestPromotion) == true) return

        val notification = if (eligibleToRequest && !requestPromotion) {
            builder.setRequestPromotedOngoing(false).build()
        } else candidate
        notification.extras.putBoolean(PROMOTION, requestPromotion)
        // The OS may still decline promotion. The single standard card remains usable.
        manager.notify(TAG, ID, notification)
        recent = RecentActivityStatus(presentation.identity, presentation.revision,
            countdown?.let { elapsedNow + it.remainingMs.coerceAtMost(Long.MAX_VALUE - elapsedNow) })
    }

    private fun intent(context: Context, target: Class<*>, action: String, route: String,
                       identity: ActivityStatusIdentity): Intent = Intent(context, target).apply {
        this.action = action
        data = Uri.Builder().scheme(SCHEME).authority(route).appendPath(identity.sessionId)
            .appendPath(identity.occurrenceId).build()
    }

    fun dismiss(context: Context, intent: Intent, finished: () -> Unit) {
        val identity = readIdentity(intent, DISMISS_ACTION, "dismiss")
        if (identity == null) {
            finished()
            return
        }
        val app = context.applicationContext
        scope.launch {
            try {
                bestEffort {
                    lock.withLock {
                        if (isCurrent(app, identity)) {
                            app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                                .putString(DISMISSED, identity.sessionId).commit()
                            refresh(app)
                        }
                    }
                }
            } finally {
                finished()
            }
        }
    }

    private suspend fun bestEffort(action: suspend () -> Unit) {
        try {
            action()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            Log.w("ActivityStatus", "Unable to reconcile Activity Mode status", failure)
        }
    }
}

class ActivityStatusDismissReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        ActivityStatusNotification.dismiss(context, intent, pending::finish)
    }
}
