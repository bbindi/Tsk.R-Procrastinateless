package com.brixavier.tskr.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.brixavier.tskr.R
import com.brixavier.tskr.model.CompletionComparison
import com.brixavier.tskr.model.InsightsPeriod
import com.brixavier.tskr.model.PersonalInsights
import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.time.format.FormatStyle

@Composable
internal fun RecordedActivityChart(report: PersonalInsights, @androidx.annotation.StringRes reflection: Int?) {
    val locale = LocalConfiguration.current.locales[0]
    val numbers = remember(locale) { NumberFormat.getIntegerInstance(locale) }
    val date = remember(locale) {
        DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale).withDecimalStyle(DecimalStyle.of(locale))
    }
    val year = remember(locale) { DateTimeFormatter.ofPattern("uuuu", locale).withDecimalStyle(DecimalStyle.of(locale)) }
    val history = report.recordedCompletions
    val buckets = report.advanced.activity
    val maximum = buckets.maxOfOrNull { it.count }?.coerceAtLeast(1) ?: 1
    val primary = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceVariant
    AdvancedCard(R.string.insights_activity_chart) {
        InsightsText(stringResource(R.string.insights_advanced_total, numbers.format(history.count)),
            style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        if (report.window.endExclusive?.isAfter(report.window.asOf) == true) {
            InsightsText(stringResource(R.string.insights_partial_activity), style = MaterialTheme.typography.bodySmall)
        }
        if (history.count == 0) {
            InsightsText(stringResource(R.string.insights_no_completions), style = MaterialTheme.typography.bodyMedium)
        } else {
            for (bucket in buckets) {
                val label = when {
                    report.window.period == InsightsPeriod.ALL_TIME -> year.format(bucket.firstDate)
                    bucket.firstDate == bucket.lastDate -> date.format(bucket.firstDate)
                    else -> stringResource(R.string.insights_date_span,
                        date.format(bucket.firstDate), date.format(bucket.lastDate))
                }
                Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        InsightsText(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        InsightsText(numbers.format(bucket.count), fontWeight = FontWeight.SemiBold)
                    }
                    Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(track)) {
                        Box(Modifier.fillMaxWidth(bucket.count.toFloat() / maximum).height(8.dp).background(primary))
                    }
                }
            }
        }
        if (history.retainedWithoutCompletionTime > 0) {
            val undated = history.retainedWithoutCompletionTime
            InsightsText(pluralStringResource(R.plurals.insights_undated, undated, undated),
                style = MaterialTheme.typography.bodySmall)
        }
        if (reflection != null) {
            InsightsText(stringResource(reflection), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun EquivalentPeriodSummary(report: PersonalInsights) {
    when (val comparison = report.advanced.comparison) {
        is CompletionComparison.Available -> {
            val locale = LocalConfiguration.current.locales[0]
            val numbers = remember(locale) { NumberFormat.getIntegerInstance(locale) }
            val date = remember(locale) {
                DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).withLocale(locale)
                    .withDecimalStyle(DecimalStyle.of(locale))
            }
            AdvancedCard(R.string.insights_comparison) {
                InsightsText(stringResource(R.string.insights_matched_cutoffs), style = MaterialTheme.typography.bodySmall)
                for ((label, counts) in listOf(
                    R.string.insights_current_period to comparison.current,
                    R.string.insights_prior_period to comparison.previous
                )) {
                    InsightsText(stringResource(label, numbers.format(counts.count)),
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    InsightsText(stringResource(R.string.insights_exclusive_span,
                        date.format(counts.startInclusive.atZone(report.window.zone)),
                        date.format(counts.endExclusive.atZone(report.window.zone))),
                        style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        CompletionComparison.InsufficientHistory ->
            InsightsText(stringResource(R.string.insights_comparison_limited), style = MaterialTheme.typography.bodySmall)
        CompletionComparison.NoEquivalentWindow -> {
            if (report.window.period == InsightsPeriod.THIS_WEEK || report.window.period == InsightsPeriod.THIS_MONTH) {
                InsightsText(stringResource(R.string.insights_comparison_unmatched),
                    style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
internal fun CommitmentDistributionCard(report: PersonalInsights) {
    val locale = LocalConfiguration.current.locales[0]
    val numbers = remember(locale) { NumberFormat.getIntegerInstance(locale) }
    val backlog = report.outstanding
    val distribution = report.advanced.distribution
    val colors = MaterialTheme.colorScheme
    AdvancedCard(R.string.insights_distribution) {
        if (backlog.total == 0) {
            InsightsText(stringResource(R.string.insights_no_outstanding))
        } else {
            InsightsText(stringResource(R.string.insights_distribution_total, numbers.format(backlog.total)),
                style = MaterialTheme.typography.titleMedium)
            if (distribution != null) {
                val sweep = 360f * distribution.scheduled.toDouble().div(backlog.total).toFloat()
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.size(104.dp)) {
                        val stroke = 14.dp.toPx()
                        val inset = stroke / 2
                        val arc = Size(size.width - stroke, size.height - stroke)
                        drawArc(colors.tertiary, -90f, 360f, false, Offset(inset, inset), arc, style = Stroke(stroke))
                        if (sweep > 0f) {
                            drawArc(colors.primary, -90f, sweep, false, Offset(inset, inset), arc,
                                style = Stroke(stroke))
                        }
                    }
                }
            } else {
                InsightsText(stringResource(R.string.insights_distribution_incomplete),
                    style = MaterialTheme.typography.bodySmall)
            }
        }
        InsightsText(stringResource(R.string.insights_scheduled_full, numbers.format(backlog.scheduled)),
            color = colors.primary)
        InsightsText(stringResource(R.string.insights_loose_full, numbers.format(backlog.looseEnds)),
            color = colors.tertiary)
        if (backlog.pendingWithoutClassifiableSchedule > 0) {
            val count = backlog.pendingWithoutClassifiableSchedule
            InsightsText(pluralStringResource(R.plurals.insights_unclassified, count, count),
                style = MaterialTheme.typography.bodySmall)
        }
        if (backlog.activeWithoutPendingOccurrence > 0) {
            val count = backlog.activeWithoutPendingOccurrence
            InsightsText(pluralStringResource(R.plurals.insights_missing_occurrence, count, count),
                style = MaterialTheme.typography.bodySmall)
        }
        if (backlog.scheduledWithUnresolvedDeadline > 0) {
            val count = backlog.scheduledWithUnresolvedDeadline
            InsightsText(pluralStringResource(R.plurals.insights_unresolved, count, count),
                style = MaterialTheme.typography.bodySmall)
        }
        InsightsText(stringResource(R.string.insights_overdue_subset, numbers.format(backlog.overdue)),
            style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun AdvancedCard(title: Int, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            InsightsText(stringResource(title), Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            content()
        }
    }
}
