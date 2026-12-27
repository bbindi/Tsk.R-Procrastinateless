package com.brixavier.tskr.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.brixavier.tskr.R
import com.brixavier.tskr.model.PersonalInsights
import com.brixavier.tskr.model.habitSnapshotQuip
import com.brixavier.tskr.model.pickInsightQuip
import com.brixavier.tskr.model.weeklyBestDayShoutout
import com.brixavier.tskr.personality.MessagePools

internal fun LazyListScope.weeklyReviewSections(report: PersonalInsights) {
    item { ReviewWeekHeader(report) }
    item { ReviewCompletions(report) }
    item { InsightsCommitments(report, fromReview = true) }
    item { ReviewReflection(report) }
}

@Composable
private fun ReviewWeekHeader(report: PersonalInsights) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(Icons.Outlined.CalendarToday, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            InsightsText(insightsDateRange(report.window), Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold)
            InsightsText(stringResource(R.string.review_completed_week), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ReviewCompletions(report: PersonalInsights) {
    val completions = report.recordedCompletions
    val count = insightsNumbers().format(completions.count)
    val announcement = stringResource(R.string.review_recorded_count, count)
    val total: @Composable () -> Unit = {
        InsightsText(count, Modifier.clearAndSetSemantics { contentDescription = announcement },
            style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary)
    }
    InsightsCard(R.string.review_recorded, Icons.Outlined.CheckCircle, emphasis = true) {
        if (completions.count > 0) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                if (maxWidth >= 290.dp * LocalDensity.current.fontScale && completions.count < 1_000) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        total()
                        ReviewActivity(report, Modifier.weight(1f))
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        total()
                        ReviewActivity(report, Modifier.fillMaxWidth())
                    }
                }
            }
        } else {
            total()
            InsightsText(stringResource(R.string.review_no_completions), style = MaterialTheme.typography.bodySmall)
        }
        val undated = completions.retainedWithoutCompletionTime
        if (undated > 0) {
            InsightsText(pluralStringResource(R.plurals.insights_undated, undated, undated),
                style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun ReviewActivity(report: PersonalInsights, modifier: Modifier) {
    val numbers = insightsNumbers()
    val fullDate = insightsDateFormatter("yMMMMEEEEd")
    val weekday = insightsDateFormatter("EEE")
    val buckets = report.advanced.activity
    val counts = buckets.map { numbers.format(it.count) }
    val days = buckets.map { weekday.format(it.firstDate) }
    val maximum = (buckets.maxOfOrNull { it.count } ?: 0).coerceAtLeast(1)
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelMedium
    val density = LocalDensity.current
    val cellWidth = with(density) {
        (counts + days).maxOfOrNull { measurer.measure(it, style, maxLines = 1).size.width }?.toDp() ?: 0.dp
    }
    val spacing = 3.dp
    BoxWithConstraints(modifier) {
        if (days.distinct().size == days.size && maxWidth >= (cellWidth + spacing) * buckets.size) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing)) {
                buckets.forEachIndexed { index, day ->
                    val value = counts[index]
                    val description = stringResource(R.string.review_bucket, fullDate.format(day.firstDate), value)
                    Column(Modifier.weight(1f).clearAndSetSemantics { contentDescription = description },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        InsightsText(value, style = style)
                        Box(Modifier.fillMaxWidth().height(32.dp), contentAlignment = Alignment.BottomCenter) {
                            Box(Modifier.fillMaxWidth(0.76f).height(32.dp * (day.count.toFloat() / maximum))
                                .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(4.dp)))
                        }
                        InsightsText(days[index], style = style)
                    }
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                buckets.forEachIndexed { index, day ->
                    val value = counts[index]
                    val label = fullDate.format(day.firstDate)
                    val description = stringResource(R.string.review_bucket, label, value)
                    Column(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = description },
                        verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            InsightsText(label, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                            InsightsText(value, style = style)
                        }
                        ActivityBar(day.count.toFloat() / maximum, Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviewReflection(report: PersonalInsights) {
    val seedKey = "${report.window.period}|${report.window.startInclusive ?: "all"}"
    val weekdayFormat = insightsDateFormatter("EEEE")
    val bestDay = report.advanced.activity.maxByOrNull { it.count }?.takeIf { it.count > 0 }
    val headlineQuip = if (report.recordedCompletions.count == 0) {
        pickInsightQuip(MessagePools.INSIGHT_WEEKLY_EMPTY, seedKey)
    } else {
        habitSnapshotQuip(report.habits, seedKey)
    }
    InsightsCard(R.string.review_reflection_title, Icons.Outlined.AutoAwesome) {
        InsightsText(headlineQuip, style = MaterialTheme.typography.bodyMedium)
        if (bestDay != null) {
            val dayName = weekdayFormat.format(bestDay.firstDate)
            InsightsText(
                weeklyBestDayShoutout(dayName, bestDay.count, seedKey),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            val secondTip = report.habits.coachingTips.firstOrNull()
            if (!secondTip.isNullOrBlank()) {
                InsightsText(
                    secondTip,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
