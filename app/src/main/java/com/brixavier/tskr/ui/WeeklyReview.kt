package com.brixavier.tskr.ui

import android.icu.text.DateIntervalFormat
import android.icu.util.DateInterval
import android.icu.util.TimeZone
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.brixavier.tskr.R
import com.brixavier.tskr.personality.InsightsPersonalitySurface
import com.brixavier.tskr.personality.PersonalityEngine
import com.brixavier.tskr.model.OutstandingCommitments
import com.brixavier.tskr.model.PersonalInsights
import java.text.FieldPosition
import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.time.format.FormatStyle

@Composable
internal fun WeeklyReviewEntry(onOpen: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Card(onClick = onOpen, modifier = Modifier.fillMaxWidth(), shape = insightsCardShape,
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerHigh)) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.CalendarToday, null, tint = colors.primary)
            Column(Modifier.weight(1f)) {
                InsightsText(stringResource(R.string.review_title), style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold)
                InsightsText(stringResource(R.string.review_entry_subtitle), style = MaterialTheme.typography.bodyMedium)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
        }
    }
}

internal fun LazyListScope.weeklyReviewSections(report: PersonalInsights) {
    item { ReviewWeekHeader(report) }
    item { ReviewCompletions(report) }
    item { ReviewActivity(report) }
    item { ReviewCommitments(report.outstanding) }
    item { ReviewReflection(report) }
}

@Composable
private fun ReviewWeekHeader(report: PersonalInsights) {
    val locale = LocalConfiguration.current.locales[0]
    val window = report.window
    val range = remember(window.startInclusive, window.endExclusive, window.zone, locale) {
        val formatter = DateIntervalFormat.getInstance("yMMMd", locale).apply {
            timeZone = TimeZone.getTimeZone(window.zone.id)
        }
        val interval = DateInterval(checkNotNull(window.startInclusive).toEpochMilli(),
            checkNotNull(window.endExclusive).minusMillis(1).toEpochMilli())
        formatter.format(interval, StringBuffer(), FieldPosition(0)).toString()
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        InsightsText(stringResource(R.string.review_week_heading), Modifier.semantics { heading() },
            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        InsightsText(range, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ReviewCompletions(report: PersonalInsights) {
    val colors = MaterialTheme.colorScheme
    val completions = report.recordedCompletions
    val numbers = reviewNumbers()
    Card(Modifier.fillMaxWidth(), shape = insightsCardShape, colors = CardDefaults.cardColors(
        containerColor = lerp(colors.surface, colors.primaryContainer, 0.34f), contentColor = colors.onSurface
    )) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.AutoAwesome, null, tint = colors.primary)
                InsightsText(stringResource(R.string.review_recorded), Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleMedium)
            }
            val countLabel = stringResource(R.string.review_recorded_count, numbers.format(completions.count))
            InsightsText(numbers.format(completions.count), Modifier.clearAndSetSemantics { contentDescription = countLabel },
                style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold)
            if (completions.count == 0) {
                InsightsText(stringResource(R.string.review_no_completions), style = MaterialTheme.typography.bodyMedium)
            }
            val undated = completions.retainedWithoutCompletionTime
            if (undated > 0) {
                InsightsText(pluralStringResource(R.plurals.insights_undated, undated, undated),
                    style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun ReviewActivity(report: PersonalInsights) {
    val locale = LocalConfiguration.current.locales[0]
    val numbers = reviewNumbers()
    val fullDate = remember(locale) {
        DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(locale).withDecimalStyle(DecimalStyle.of(locale))
    }
    val weekday = remember(locale) { DateTimeFormatter.ofPattern("EEEEE", locale) }
    val colors = MaterialTheme.colorScheme
    val buckets = report.advanced.activity
    val maximum = (buckets.maxOfOrNull { it.count } ?: 0).coerceAtLeast(1)
    ReviewCard {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.CalendarToday, null, tint = colors.primary)
            ReviewHeading(R.string.review_activity)
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (maxWidth >= 270.dp && LocalDensity.current.fontScale <= 1.3f) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    buckets.forEach { day ->
                        val value = numbers.format(day.count)
                        val description = stringResource(R.string.review_bucket, fullDate.format(day.firstDate), value)
                        Column(Modifier.weight(1f).clearAndSetSemantics { contentDescription = description },
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            InsightsText(value, style = MaterialTheme.typography.labelMedium)
                            Box(Modifier.fillMaxWidth().height(36.dp), contentAlignment = Alignment.BottomCenter) {
                                Box(Modifier.fillMaxWidth(0.82f).height(36.dp * (day.count.toFloat() / maximum))
                                    .background(colors.primary, RoundedCornerShape(5.dp)))
                            }
                            InsightsText(weekday.format(day.firstDate), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    buckets.forEach { day ->
                        val value = numbers.format(day.count)
                        val label = fullDate.format(day.firstDate)
                        val description = stringResource(R.string.review_bucket, label, value)
                        Row(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = description },
                            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            InsightsText(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                            InsightsText(value, style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }
            }
        }
        InsightsText(stringResource(R.string.review_activity_scope), style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant)
    }
}

@Composable
private fun ReviewCommitments(backlog: OutstandingCommitments) {
    val numbers = reviewNumbers()
    val colors = MaterialTheme.colorScheme
    ReviewCard {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ReviewHeading(R.string.review_current_heading)
            InsightsText(stringResource(R.string.insights_right_now), style = MaterialTheme.typography.labelLarge)
        }
        InsightsText(stringResource(R.string.review_current_scope), style = MaterialTheme.typography.bodyMedium)
        if (backlog.total == 0 && backlog.activeWithoutPendingOccurrence == 0) {
            InsightsText(stringResource(R.string.review_no_current), style = MaterialTheme.typography.bodyMedium)
        } else {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val scheduled: @Composable (Modifier) -> Unit = { modifier ->
                    ReviewMetric(modifier, Icons.Outlined.CalendarToday, R.string.insights_scheduled,
                        R.string.review_scheduled_help, numbers.format(backlog.scheduled))
                }
                val loose: @Composable (Modifier) -> Unit = { modifier ->
                    ReviewMetric(modifier, Icons.Outlined.Inbox, R.string.insights_loose_ends,
                        R.string.review_loose_help, numbers.format(backlog.looseEnds))
                }
                if (maxWidth >= 260.dp && LocalDensity.current.fontScale < 1.5f) {
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        scheduled(Modifier.weight(1f).fillMaxHeight())
                        loose(Modifier.weight(1f).fillMaxHeight())
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        scheduled(Modifier.fillMaxWidth())
                        loose(Modifier.fillMaxWidth())
                    }
                }
            }
            ReviewMetric(Modifier.fillMaxWidth(), Icons.Outlined.Schedule, R.string.insights_overdue,
                R.string.review_overdue_help, numbers.format(backlog.overdue), highlight = backlog.overdue > 0)
            InsightsText(stringResource(R.string.insights_distribution_total, numbers.format(backlog.total)),
                style = MaterialTheme.typography.titleSmall)
        }
        for ((label, count) in listOf(
            R.plurals.insights_missing_occurrence to backlog.activeWithoutPendingOccurrence,
            R.plurals.insights_unclassified to backlog.pendingWithoutClassifiableSchedule,
            R.plurals.insights_unresolved to backlog.scheduledWithUnresolvedDeadline
        )) {
            if (count > 0) InsightsText(pluralStringResource(label, count, count),
                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun ReviewMetric(
    modifier: Modifier,
    icon: ImageVector,
    @StringRes title: Int,
    @StringRes description: Int,
    count: String,
    highlight: Boolean = false
) {
    val colors = MaterialTheme.colorScheme
    Card(modifier.semantics(mergeDescendants = true) {}, shape = insightsCardShape,
        colors = CardDefaults.cardColors(containerColor = if (highlight) lerp(colors.surface, colors.errorContainer, 0.3f)
            else colors.surface, contentColor = colors.onSurface)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(icon, null, Modifier.size(23.dp), tint = if (highlight) colors.error else colors.primary)
            InsightsText(count, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            InsightsText(stringResource(title), style = MaterialTheme.typography.titleSmall)
            InsightsText(stringResource(description), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun ReviewReflection(report: PersonalInsights) {
    val messages = checkNotNull(
        PersonalityEngine.getInsightsMessages(report, InsightsPersonalitySurface.WEEKLY_REVIEW)
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HorizontalDivider()
        ReviewHeading(R.string.review_reflection_title)
        InsightsText(stringResource(messages.reflection), style = MaterialTheme.typography.bodyMedium)
        InsightsText(stringResource(messages.guidance), style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ReviewCard(content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth(), shape = insightsCardShape, colors = CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    )) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { content() }
    }
}

@Composable
private fun ReviewHeading(@StringRes title: Int) {
    InsightsText(stringResource(title), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.SemiBold)
}

@Composable
private fun reviewNumbers(): NumberFormat {
    val locale = LocalConfiguration.current.locales[0]
    return remember(locale) { NumberFormat.getIntegerInstance(locale) }
}
