package com.brixavier.tskr.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.brixavier.tskr.R
import com.brixavier.tskr.bloc.workPeriodClockChanges
import com.brixavier.tskr.data.PendingUnscheduledTask
import com.brixavier.tskr.model.calendarDaysSince
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

private const val PREVIEW_LIMIT = 2

private fun reliableCreationTime(task: PendingUnscheduledTask, nowMillis: Long): Long? =
    task.createdAtMs?.takeIf { it > 0 && it <= nowMillis }

internal fun homeCommitmentPreview(
    tasks: List<PendingUnscheduledTask>,
    now: ZonedDateTime,
    limit: Int = PREVIEW_LIMIT
): List<PendingUnscheduledTask> {
    val nowMillis = now.toInstant().toEpochMilli()
    return tasks.sortedWith(
        compareBy<PendingUnscheduledTask> { reliableCreationTime(it, nowMillis) ?: Long.MAX_VALUE }
            .thenBy { it.taskId }
    ).take(limit)
}

internal fun commitmentAgeDays(task: PendingUnscheduledTask, now: ZonedDateTime): Int? {
    val timestamp = task.createdAtMs ?: return null
    return calendarDaysSince(timestamp, now.toInstant(), now.zone)?.toInt()
}

@Composable
internal fun HomeCommitments(
    tasks: List<PendingUnscheduledTask>,
    count: Int,
    message: String,
    onOpenOccurrence: (String) -> Unit,
    onReview: () -> Unit
) {
    val context = LocalContext.current
    val clockChanges = remember(context) { workPeriodClockChanges(context).map { ZonedDateTime.now() } }
    val clockChange by clockChanges.collectAsStateWithLifecycle(ZonedDateTime.now())
    val now = remember(tasks, clockChange) { ZonedDateTime.now() }
    val preview = remember(tasks, now) { homeCommitmentPreview(tasks, now) }
    val remaining = count - preview.size

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.home_commitments),
                        modifier = Modifier.semantics { heading() },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        pluralStringResource(R.plurals.home_commitments_count, count, count),
                        style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Content),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TskRTextButton(text = stringResource(R.string.home_review_commitments), onClick = onReview)
            }
            Text(
                message,
                style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Content),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            preview.forEach { task ->
                key(task.occurrenceId) {
                    Surface(
                        onClick = { onOpenOccurrence(task.occurrenceId) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Row(
                            modifier = Modifier.heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    task.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val days = commitmentAgeDays(task, now)
                                if (days != null) {
                                    Text(
                                        text = when (days) {
                                            0 -> stringResource(R.string.home_captured_today)
                                            1 -> stringResource(R.string.home_captured_yesterday)
                                            else -> pluralStringResource(R.plurals.home_captured_days_ago, days, days)
                                        },
                                        style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Content),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(20.dp))
                        }
                    }
                }
            }
            if (remaining > 0) {
                Text(
                    pluralStringResource(R.plurals.home_commitments_remaining, remaining, remaining),
                    style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Content),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
