package com.brixavier.tskr.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.compose.ui.unit.dp
import com.brixavier.tskr.R
import com.brixavier.tskr.bloc.CaptureDraft
import com.brixavier.tskr.bloc.CaptureError
import com.brixavier.tskr.bloc.validTaskTitle
import com.brixavier.tskr.model.QuickSchedule

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun QuickCaptureSheet(
    draft: CaptureDraft,
    onEdit: (String) -> Unit,
    onSubmit: (QuickSchedule?) -> Unit,
    onDismiss: () -> Unit,
    reviewOnly: Boolean = false
) {
    val saving = rememberUpdatedState(draft.saving)
    var scheduling by rememberSaveable(draft.id) { mutableStateOf(false) }
    val failure = when (draft.error) {
        CaptureError.INVALID_TITLE -> R.string.quick_capture_invalid
        CaptureError.INVALID_SCHEDULE -> R.string.first_schedule_invalid
        CaptureError.SAVE_FAILED -> R.string.quick_capture_failed
        null -> null
    }
    ModalBottomSheet(
        onDismissRequest = { if (!scheduling) onDismiss() },
        sheetState = rememberModalBottomSheetState(
            skipPartiallyExpanded = true,
            confirmValueChange = { target -> target != SheetValue.Hidden || !saving.value }
        ),
        sheetGesturesEnabled = !draft.saving,
        properties = ModalBottomSheetProperties(
            securePolicy = if (reviewOnly) SecureFlagPolicy.SecureOn else SecureFlagPolicy.Inherit,
            shouldDismissOnBackPress = !draft.saving
        )
    ) {
        val focus = remember { FocusRequester() }
        val keyboard = LocalSoftwareKeyboardController.current
        LaunchedEffect(draft.id, draft.saving, scheduling) {
            if (!draft.saving && !scheduling) {
                withFrameNanos { }
                focus.requestFocus()
                keyboard?.show()
            }
        }
        Column(Modifier.fillMaxWidth().imePadding().padding(start = TskRSpacing.ScreenMargin, end = TskRSpacing.ScreenMargin, bottom = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.quick_capture),
                    Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall
                )
                IconButton(enabled = !draft.saving && !scheduling, onClick = onDismiss) {
                    Icon(Icons.Default.Close, stringResource(R.string.quick_capture_dismiss))
                }
            }
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val prompt = if (reviewOnly) R.string.quick_capture_review_prompt else R.string.quick_capture_prompt
                Text(stringResource(prompt), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextField(
                    value = draft.title,
                    onValueChange = onEdit,
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    readOnly = draft.saving || scheduling,
                    singleLine = !draft.title.contains('\n'),
                    maxLines = if (draft.title.contains('\n')) 4 else 1,
                    isError = draft.error == CaptureError.INVALID_TITLE,
                    label = { Text(stringResource(R.string.quick_capture_title)) },
                    shape = RoundedCornerShape(14.dp),
                    colors = tskRFilledTextFieldColors(),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        if (reviewOnly) keyboard?.hide() else if (!scheduling) onSubmit(null)
                    })
                )
                Text(
                    stringResource(R.string.quick_capture_unscheduled_summary),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!reviewOnly) {
                    TskRTextButton(
                        text = stringResource(R.string.quick_schedule_open),
                        enabled = !draft.saving && !scheduling && validTaskTitle(draft.title),
                        onClick = {
                            keyboard?.hide()
                            scheduling = true
                        }
                    )
                }
                if (!scheduling && failure != null) {
                    Text(
                        stringResource(failure),
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            TskRPrimaryButton(
                text = stringResource(if (draft.saving) R.string.quick_capture_saving else R.string.quick_capture_submit),
                onClick = { onSubmit(null) },
                enabled = !draft.saving && !scheduling && validTaskTitle(draft.title),
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp).semantics { liveRegion = LiveRegionMode.Polite }
            )
        }
    }
    if (!reviewOnly && scheduling) {
        QuickScheduleDialog(
            newCapture = true,
            saving = draft.saving,
            canSubmit = validTaskTitle(draft.title),
            failure = failure,
            onConfirm = onSubmit,
            onDismiss = { scheduling = false }
        )
    }
}
