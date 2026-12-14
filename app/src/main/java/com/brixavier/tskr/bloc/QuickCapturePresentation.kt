package com.brixavier.tskr.bloc

import com.brixavier.tskr.model.QuickSchedule
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

internal enum class CaptureError { INVALID_TITLE, INVALID_SCHEDULE, SAVE_FAILED }

internal data class CaptureDraft(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val saving: Boolean = false,
    val error: CaptureError? = null
)

/** Retained by ReminderBloc across activity recreation. Only Room owns saved tasks. */
internal class QuickCapturePresentation {
    private val draft = MutableStateFlow<CaptureDraft?>(null)
    val state = draft.asStateFlow()
    private val conflict = MutableStateFlow<String?>(null)
    val sharedConflict = conflict.asStateFlow()

    fun offerShared(title: String) {
        while (true) {
            val current = draft.value
            if (current?.title == title) return
            if (current != null && (current.saving || current.title.isNotEmpty())) {
                conflict.compareAndSet(null, title)
                return
            }
            val next = (current ?: CaptureDraft()).copy(title = title, error = null)
            if (draft.compareAndSet(current, next)) return
        }
    }

    fun resolveShared(replace: Boolean) {
        val title = conflict.value ?: return
        if (draft.value?.saving == true || !conflict.compareAndSet(title, null)) return
        if (replace) draft.value = CaptureDraft(title = title)
    }

    fun restore(saved: CaptureDraft?, shared: String?) {
        if (saved != null) draft.compareAndSet(null, saved)
        if (shared != null) conflict.compareAndSet(null, shared)
    }

    fun open() {
        draft.compareAndSet(null, CaptureDraft())
    }

    fun edit(title: String) {
        draft.update { it?.let { current -> if (current.saving) current else current.copy(title = title, error = null) } }
    }

    fun dismiss() {
        draft.update { it?.takeIf(CaptureDraft::saving) }
    }

    fun begin(schedule: QuickSchedule? = null): QuickCaptureRequest? {
        while (true) {
            val current = draft.value ?: return null
            if (current.saving) return null
            if (!validTaskTitle(current.title)) {
                if (draft.compareAndSet(current, current.copy(error = CaptureError.INVALID_TITLE))) return null
            } else if (draft.compareAndSet(current, current.copy(saving = true, error = null))) {
                return QuickCaptureRequest(current.title, current.id, schedule)
            }
        }
    }

    fun finish(request: QuickCaptureRequest, result: QuickCaptureResult): Boolean {
        val current = draft.value?.takeIf { it.id == request.taskId && it.saving } ?: return false
        val next = when (result) {
            is QuickCaptureResult.Created -> null
            QuickCaptureResult.InvalidTitle -> current.copy(saving = false, error = CaptureError.INVALID_TITLE)
            QuickCaptureResult.InvalidSchedule -> current.copy(saving = false, error = CaptureError.INVALID_SCHEDULE)
            else -> current.copy(saving = false, error = CaptureError.SAVE_FAILED)
        }
        return draft.compareAndSet(current, next) && result is QuickCaptureResult.Created
    }
}
