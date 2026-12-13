package com.brixavier.tskr.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.dp
import com.brixavier.tskr.R
import com.brixavier.tskr.bloc.CaptureDraft
import com.brixavier.tskr.bloc.CaptureError
import com.brixavier.tskr.bloc.validTaskTitle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun QuickCaptureSheet(
    draft: CaptureDraft,
    onEdit: (String) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit
) {
    val saving = rememberUpdatedState(draft.saving)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(
            skipPartiallyExpanded = true,
            confirmValueChange = { target -> target != SheetValue.Hidden || !saving.value }
        ),
        sheetGesturesEnabled = !draft.saving,
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = !draft.saving)
    ) {
        val focus = remember { FocusRequester() }
        val keyboard = LocalSoftwareKeyboardController.current
        LaunchedEffect(draft.id, draft.saving) {
            if (!draft.saving) {
                withFrameNanos { }
                focus.requestFocus()
                keyboard?.show()
            }
        }
        Column(Modifier.fillMaxWidth().imePadding().padding(start = 24.dp, end = 24.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.quick_capture),
                    Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall
                )
                IconButton(enabled = !draft.saving, onClick = onDismiss) {
                    Icon(Icons.Default.Close, stringResource(R.string.quick_capture_dismiss))
                }
            }
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(stringResource(R.string.quick_capture_prompt), style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = draft.title,
                    onValueChange = onEdit,
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    readOnly = draft.saving,
                    singleLine = true,
                    isError = draft.error == CaptureError.INVALID_TITLE,
                    label = { Text(stringResource(R.string.quick_capture_title)) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onSubmit() })
                )
                Text(stringResource(R.string.quick_capture_decide_later), style = MaterialTheme.typography.labelLarge)
                Text(stringResource(R.string.quick_capture_explanation), style = MaterialTheme.typography.bodySmall)
                draft.error?.let {
                    Text(
                        stringResource(if (it == CaptureError.INVALID_TITLE) R.string.quick_capture_invalid else R.string.quick_capture_failed),
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            Button(
                onClick = onSubmit,
                enabled = !draft.saving && validTaskTitle(draft.title),
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp).semantics { liveRegion = LiveRegionMode.Polite }
            ) {
                Text(stringResource(if (draft.saving) R.string.quick_capture_saving else R.string.quick_capture_submit))
            }
        }
    }
}
