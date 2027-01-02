package com.brixavier.tskr.ui

import android.content.Context
import android.text.format.DateFormat
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.brixavier.tskr.R
import com.brixavier.tskr.bloc.SkipController
import com.brixavier.tskr.bloc.SkipOutcome
import com.brixavier.tskr.bloc.SkipReview
import com.brixavier.tskr.data.OccurrenceSkip
import com.brixavier.tskr.data.SkipTarget
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.launch

// Absolute dates stay accurate across midnight. Format local slots without converting zones.
private fun Context.slotLabel(date: LocalDate, time: LocalTime): String {
    val locale = resources.configuration.locales[0]
    val pattern = DateFormat.getBestDateTimePattern(locale, if (DateFormat.is24HourFormat(this)) "Hm" else "hm")
    return getString(R.string.skip_slot,
        date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)),
        time.format(DateTimeFormatter.ofPattern(pattern, locale)))
}

internal fun skipFeedbackResource(outcome: SkipOutcome?): Int = when (outcome?.transaction) {
    is OccurrenceSkip.Applied -> if (outcome.recoveryNeeded) R.string.skip_pending else R.string.skip_success
    OccurrenceSkip.Terminal, OccurrenceSkip.Missing, OccurrenceSkip.Stale -> R.string.skip_changed
    OccurrenceSkip.Conflict, OccurrenceSkip.Ineligible -> R.string.skip_unavailable
    OccurrenceSkip.Reconfirm -> R.string.skip_review
    null -> R.string.skip_failed
}

internal fun showSkipFeedback(context: Context, outcome: SkipOutcome?) {
    val message = skipFeedbackResource(outcome)
    val next = (outcome?.transaction as? OccurrenceSkip.Applied)?.successor
    val text = if (next == null) context.getString(message) else context.getString(message,
        context.slotLabel(LocalDate.parse(next.date), LocalTime.parse(next.time)))
    Toast.makeText(context, text, Toast.LENGTH_LONG).show()
}

@Composable
internal fun SkipAction(
    target: SkipTarget,
    controller: SkipController,
    onConfirm: (SkipReview) -> Unit = controller::confirm
) {
    key(target) {
        val eligible by remember { controller.eligible(target) }.collectAsStateWithLifecycle<Boolean?>(null)
        val state by controller.state.collectAsStateWithLifecycle()
        val scope = rememberCoroutineScope()
        val review = state.review?.takeIf { it.target == target }
        DisposableEffect(controller, target) {
            onDispose { controller.leave(target) }
        }
        LaunchedEffect(eligible, review) {
            if (eligible == false && review != null) controller.cancel(review)
        }
        if (eligible == true || review != null) {
            TextButton(
                onClick = { scope.launch { controller.open(target) } },
                enabled = state.review == null,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) { Text(stringResource(R.string.skip_this_occurrence)) }
        }
        if (review != null) key(review) {
            SkipConfirmation(review, state.submitting, { controller.cancel(review) }, { onConfirm(review) })
        }
    }
}

@Composable
internal fun SkipConfirmation(review: SkipReview, busy: Boolean, cancel: () -> Unit, confirm: () -> Unit) {
    val command = review.command
    val row = command.occurrence
    val next = requireNotNull(command.confirmedSuccessor)
    val stop = command.stopAndSkip != null
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = { if (!busy) cancel() },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        textContentColor = MaterialTheme.colorScheme.onSurface,
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(if (stop) R.string.skip_stop_title else R.string.skip_title),
                    modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                if (review.renewed) Text(stringResource(R.string.skip_review),
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                Text(stringResource(if (stop) R.string.skip_stop_body else R.string.skip_body,
                    row.title, context.slotLabel(LocalDate.parse(row.date), LocalTime.parse(row.time))))
                Text(stringResource(R.string.skip_next), style = MaterialTheme.typography.labelLarge)
                Text(context.slotLabel(next.date, next.time), style = MaterialTheme.typography.titleMedium)
            }
        },
        dismissButton = {
            TextButton(onClick = cancel, enabled = !busy, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(if (stop) R.string.skip_keep_working else android.R.string.cancel))
            }
        },
        confirmButton = {
            Button(onClick = confirm, enabled = !busy, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(when {
                    busy -> R.string.skip_busy
                    stop -> R.string.skip_stop
                    else -> R.string.skip_confirm
                }))
            }
        }
    )
}
