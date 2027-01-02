package com.brixavier.tskr.bloc

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.brixavier.tskr.data.*
import com.brixavier.tskr.ui.showSkipFeedback
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

// Identity matters. A delayed click from a previous dialog cannot confirm its replacement.
internal class SkipReview(val target: SkipTarget, val command: SkipCommand, val renewed: Boolean)
internal data class SkipState(val review: SkipReview? = null, val submitting: Boolean = false)

internal class SkipController(
    private val database: ReminderDatabase,
    private val scope: CoroutineScope,
    private val submit: suspend (SkipCommand) -> SkipOutcome,
    private val feedback: (SkipOutcome?) -> Unit,
    private val prepare: suspend (SkipTarget) -> SkipCommand? = { database.prepareSkip(it) }
) {
    private val current = MutableStateFlow(SkipState())
    private var opening = false
    private var detached: SkipReview? = null
    val state = current.asStateFlow()

    fun eligible(target: SkipTarget) = database.invalidationTracker.createFlow(
        "reminder_occurrences", "reminders", "work_periods", "alarm_state"
    ).map { prepare(target) != null }.distinctUntilChanged().catch { emit(false) }

    suspend fun open(target: SkipTarget) {
        if (opening || current.value.review != null) return
        opening = true
        try {
            val command = read(target) ?: return
            current.compareAndSet(SkipState(), SkipState(SkipReview(target, command, false)))
        } finally {
            opening = false
        }
    }

    private suspend fun read(target: SkipTarget): SkipCommand? = try {
        prepare(target).also { if (it == null) feedback(SkipOutcome(OccurrenceSkip.Ineligible)) }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        feedback(null)
        null
    }

    fun cancel(review: SkipReview) {
        current.compareAndSet(SkipState(review), SkipState())
    }

    fun leave(target: SkipTarget) {
        val state = current.value
        val review = state.review?.takeIf { it.target == target } ?: return
        // The ViewModel finishes a submitted operation, but a departed destination must
        // not leave an invisible replacement dialog blocking the next task.
        if (state.submitting) detached = review else cancel(review)
    }

    fun confirm(review: SkipReview) {
        if (!current.compareAndSet(SkipState(review), SkipState(review, submitting = true))) return
        scope.launch {
            var next = SkipState()
            try {
                val result = try {
                    submit(review.command.copy(confirmed = true))
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    feedback(null)
                    return@launch
                }
                when (result.transaction) {
                    OccurrenceSkip.Reconfirm, OccurrenceSkip.Stale -> {
                        val fresh = read(review.target) ?: return@launch
                        next = SkipState(SkipReview(review.target, fresh, true))
                    }
                    else -> feedback(result)
                }
            } finally {
                current.value = if (detached === review) SkipState() else next
                detached = null
            }
        }
    }

    companion object {
        fun create(context: Context, database: ReminderDatabase, scope: CoroutineScope): SkipController {
            val app = context.applicationContext
            return SkipController(database, scope, SkipLifecycle(app, database)::skip, { showSkipFeedback(app, it) })
        }
    }
}

internal class MissionSkipModel(app: Application) : AndroidViewModel(app) {
    val controller = SkipController.create(app, ReminderDatabase.getDatabase(app), viewModelScope)
}
