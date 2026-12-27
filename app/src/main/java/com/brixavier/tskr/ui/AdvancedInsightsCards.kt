package com.brixavier.tskr.ui

import androidx.annotation.StringRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.automirrored.outlined.CompareArrows
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.brixavier.tskr.R
import com.brixavier.tskr.model.ComparedCompletions
import com.brixavier.tskr.model.CompletionComparison
import com.brixavier.tskr.model.InsightsPeriod
import com.brixavier.tskr.model.PersonalInsights
import com.brixavier.tskr.model.compareQuip

@Composable
internal fun RecordedActivityChart(report: PersonalInsights, @StringRes reflection: Int?) {
    val numbers = insightsNumbers()
    val fullDate = insightsDateFormatter("yMMMMd")
    val scopedDay = insightsDateFormatter("Ed")
    val monthDay = insightsDateFormatter("MMMd")
    val monthWeekday = insightsDateFormatter("EMMMd")
    val year = insightsDateFormatter("y")
    val history = report.recordedCompletions
    val buckets = report.advanced.activity
    val maximum = (buckets.maxOfOrNull { it.count } ?: 0).coerceAtLeast(1)
    val sameMonth = buckets.firstOrNull()?.firstDate?.month == buckets.lastOrNull()?.lastDate?.month
    InsightsCard(R.string.insights_activity_chart, Icons.Outlined.BarChart, emphasis = true) {
        InsightsText(stringResource(R.string.insights_advanced_total, numbers.format(history.count)),
            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary)
        if (history.count == 0) {
            InsightsText(stringResource(R.string.insights_no_completions), style = MaterialTheme.typography.bodyMedium)
        } else {
            val labels = buckets.map { bucket ->
                when {
                    report.window.period == InsightsPeriod.ALL_TIME -> year.format(bucket.firstDate)
                    bucket.firstDate != bucket.lastDate -> stringResource(R.string.insights_date_span,
                        monthDay.format(bucket.firstDate), monthDay.format(bucket.lastDate))
                    sameMonth -> scopedDay.format(bucket.firstDate)
                    else -> monthWeekday.format(bucket.firstDate)
                }
            }
            val counts = buckets.map { numbers.format(it.count) }
            val style = MaterialTheme.typography.bodySmall
            val countStyle = style.copy(fontWeight = FontWeight.SemiBold)
            val measurer = rememberTextMeasurer()
            val density = LocalDensity.current
            val labelWidth = with(density) {
                labels.maxOfOrNull { measurer.measure(it, style, maxLines = 1).size.width }?.toDp() ?: 0.dp
            }
            val countWidth = with(density) {
                counts.maxOfOrNull { measurer.measure(it, countStyle, maxLines = 1).size.width }?.toDp() ?: 0.dp
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val singleLine = maxWidth >= labelWidth + countWidth + 72.dp
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    buckets.forEachIndexed { index, bucket ->
                        val firstDate = fullDate.format(bucket.firstDate)
                        val range = if (bucket.firstDate == bucket.lastDate) firstDate
                            else stringResource(R.string.insights_date_span, firstDate, fullDate.format(bucket.lastDate))
                        val description = stringResource(R.string.review_bucket, range, counts[index])
                        val semantics = Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = description }
                        val fraction = bucket.count.toFloat() / maximum
                        val isZero = bucket.count == 0
                        val rowTextColor = if (isZero) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                            else MaterialTheme.colorScheme.onSurface
                        if (singleLine) {
                            Row(semantics, verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                InsightsText(labels[index], Modifier.width(labelWidth), style = style, color = rowTextColor)
                                ActivityBar(fraction, Modifier.weight(1f))
                                Box(Modifier.width(countWidth), contentAlignment = Alignment.CenterEnd) {
                                    InsightsText(counts[index], style = countStyle, color = rowTextColor)
                                }
                            }
                        } else {
                            Column(semantics, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    InsightsText(labels[index], Modifier.weight(1f), style = style, color = rowTextColor)
                                    InsightsText(counts[index], style = countStyle, color = rowTextColor)
                                }
                                ActivityBar(fraction, Modifier.fillMaxWidth())
                            }
                        }
                    }
                }
            }
        }
        if (report.window.endExclusive?.isAfter(report.window.asOf) == true) {
            InsightsText(stringResource(R.string.insights_partial_activity), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val undated = history.retainedWithoutCompletionTime
        if (undated > 0) {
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
internal fun ActivityBar(fraction: Float, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val width by animateFloatAsState(fraction, label = "Recorded completion bar")
    val trackColor = if (fraction <= 0f) colors.surfaceVariant.copy(alpha = 0.42f) else colors.surfaceVariant
    Box(modifier.height(7.dp).clip(RoundedCornerShape(4.dp)).background(trackColor)) {
        Box(Modifier.fillMaxWidth(width).fillMaxHeight().background(colors.primary))
    }
}

@Composable
internal fun EquivalentPeriodSummary(report: PersonalInsights) {
    val comparison = report.advanced.comparison
    if (comparison == CompletionComparison.NoEquivalentWindow &&
        report.window.period != InsightsPeriod.THIS_WEEK && report.window.period != InsightsPeriod.THIS_MONTH
    ) return

    InsightsCard(R.string.insights_comparison, Icons.AutoMirrored.Outlined.CompareArrows) {
        when (comparison) {
            is CompletionComparison.Available -> {
                var details by rememberSaveable { mutableStateOf(false) }
                val numbers = insightsNumbers()
                val current = numbers.format(comparison.current.count)
                val previous = numbers.format(comparison.previous.count)
                InsightsPair(
                    first = { ComparisonCount(it, current, R.string.insights_current_period_label, R.string.insights_current_period) },
                    second = { ComparisonCount(it, previous, R.string.insights_prior_period_label, R.string.insights_prior_period) }
                )
                val compareSeed = "${report.window.period}|${report.window.startInclusive ?: "all"}"
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f))
                InsightsText(
                    compareQuip(comparison.current.count, comparison.previous.count, compareSeed),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(onClick = { details = true }, modifier = Modifier.align(Alignment.End)) {
                    InsightsText(stringResource(R.string.insights_comparison_details))
                }
                if (details) {
                    AlertDialog(
                        onDismissRequest = { details = false },
                        title = { InsightsText(stringResource(R.string.insights_comparison_details)) },
                        text = {
                            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                InsightsText(stringResource(R.string.insights_matched_cutoffs))
                                ComparisonCutoff(report, comparison.current, R.string.insights_current_period, current)
                                ComparisonCutoff(report, comparison.previous, R.string.insights_prior_period, previous)
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = { details = false }) { InsightsText(stringResource(android.R.string.ok)) }
                        }
                    )
                }
            }
            CompletionComparison.InsufficientHistory ->
                InsightsText(stringResource(R.string.insights_comparison_limited), style = MaterialTheme.typography.bodySmall)
            CompletionComparison.NoEquivalentWindow ->
                InsightsText(stringResource(R.string.insights_comparison_unmatched), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun ComparisonCount(modifier: Modifier, count: String, @StringRes label: Int, @StringRes announcement: Int) {
    val description = stringResource(announcement, count)
    Column(modifier.clearAndSetSemantics { contentDescription = description },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        InsightsText(count, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary)
        InsightsText(stringResource(label), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun ComparisonCutoff(report: PersonalInsights, count: ComparedCompletions, @StringRes label: Int, formatted: String) {
    val date = insightsDateFormatter("yMMMdjm")
    InsightsText(stringResource(label, formatted), fontWeight = FontWeight.SemiBold)
    InsightsText(stringResource(R.string.insights_exclusive_span,
        date.format(count.startInclusive.atZone(report.window.zone)),
        date.format(count.endExclusive.atZone(report.window.zone))))
}
