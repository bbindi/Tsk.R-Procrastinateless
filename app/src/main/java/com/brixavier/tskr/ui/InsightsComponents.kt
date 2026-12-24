package com.brixavier.tskr.ui

import android.icu.text.DateIntervalFormat
import android.icu.text.DateTimePatternGenerator
import android.icu.util.DateInterval
import android.icu.util.TimeZone
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.brixavier.tskr.model.InsightsWindow
import com.brixavier.tskr.model.PersonalInsights
import java.text.FieldPosition
import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle

internal val insightsCardShape = RoundedCornerShape(20.dp)

@Composable
internal fun insightsNumbers(): NumberFormat {
    val locale = LocalConfiguration.current.locales[0]
    return remember(locale) { NumberFormat.getIntegerInstance(locale) }
}

@Composable
internal fun insightsDateFormatter(skeleton: String): DateTimeFormatter {
    val locale = LocalConfiguration.current.locales[0]
    return remember(locale, skeleton) {
        val pattern = DateTimePatternGenerator.getInstance(locale).getBestPattern(skeleton)
        DateTimeFormatter.ofPattern(pattern, locale).withDecimalStyle(DecimalStyle.of(locale))
    }
}

@Composable
internal fun insightsDateRange(window: InsightsWindow): String {
    val start = window.startInclusive ?: return stringResource(R.string.insights_all_retained)
    val end = window.endExclusive ?: return stringResource(R.string.insights_all_retained)
    val locale = LocalConfiguration.current.locales[0]
    return remember(start, end, window.zone, locale) {
        val formatter = DateIntervalFormat.getInstance("yMMMd", locale).apply {
            timeZone = TimeZone.getTimeZone(window.zone.id)
        }
        val interval = DateInterval(start.toEpochMilli(), end.minusMillis(1).toEpochMilli())
        formatter.format(interval, StringBuffer(), FieldPosition(0)).toString()
    }
}

@Composable
internal fun InsightsCard(
    @StringRes title: Int,
    icon: ImageVector,
    emphasis: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val background = if (emphasis) lerp(colors.surfaceContainerLow, colors.primaryContainer, 0.32f)
        else colors.surfaceContainerLow
    Card(Modifier.fillMaxWidth(), shape = insightsCardShape, colors = CardDefaults.cardColors(
        containerColor = background, contentColor = colors.onSurface
    )) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(icon, null, Modifier.size(20.dp), tint = colors.primary)
                InsightsText(stringResource(title), Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                trailing?.invoke()
            }
            content()
        }
    }
}

@Composable
internal fun InsightsPair(
    first: @Composable (Modifier) -> Unit,
    second: @Composable (Modifier) -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth >= 250.dp * LocalDensity.current.fontScale) {
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                first(Modifier.weight(1f).fillMaxHeight())
                second(Modifier.weight(1f).fillMaxHeight())
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                first(Modifier.fillMaxWidth())
                second(Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
internal fun InsightsCount(
    count: String,
    @StringRes label: Int,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        InsightsText(count, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold, color = color)
        InsightsText(stringResource(label), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
internal fun InsightsCommitments(
    report: PersonalInsights,
    @StringRes title: Int = R.string.insights_current_commitments,
    showDistribution: Boolean = false,
    fromReview: Boolean = false
) {
    val backlog = report.outstanding
    val numbers = insightsNumbers()
    val colors = MaterialTheme.colorScheme
    val total = numbers.format(backlog.total)
    val scheduled = numbers.format(backlog.scheduled)
    val loose = numbers.format(backlog.looseEnds)
    val overdue = numbers.format(backlog.overdue)
    InsightsCard(title, Icons.Outlined.Layers, trailing = {
        InsightsText(stringResource(R.string.insights_right_now),
            style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
    }) {
        if (fromReview) {
            InsightsText(stringResource(R.string.review_current_scope), style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant)
        }
        val totalLabel = stringResource(R.string.insights_outstanding_full, total)
        InsightsCount(total, R.string.insights_outstanding,
            Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = totalLabel })
        if (showDistribution && backlog.total > 0) {
            val distribution = report.advanced.distribution
            if (distribution != null) {
                val scheduledShare = distribution.scheduled.toFloat() / backlog.total
                Box(Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)).background(colors.tertiary)) {
                    Box(Modifier.fillMaxWidth(scheduledShare).fillMaxHeight().background(colors.primary))
                }
            } else {
                InsightsText(stringResource(R.string.insights_distribution_incomplete),
                    style = MaterialTheme.typography.bodySmall)
            }
        }
        InsightsPair(
            first = { modifier ->
                val scheduledLabel = stringResource(R.string.insights_scheduled_full, scheduled)
                val overdueLabel = stringResource(R.string.insights_overdue_subset, overdue)
                CommitmentTile(modifier) {
                    InsightsCount(scheduled, R.string.insights_scheduled,
                        Modifier.clearAndSetSemantics { contentDescription = scheduledLabel })
                    val overdueColor = if (backlog.overdue > 0) colors.error else colors.onSurfaceVariant
                    Row(Modifier.clearAndSetSemantics { contentDescription = overdueLabel },
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Outlined.Schedule, null, Modifier.size(16.dp), tint = overdueColor)
                        InsightsText(stringResource(R.string.insights_overdue_count, overdue),
                            style = MaterialTheme.typography.labelMedium, color = overdueColor)
                    }
                }
            },
            second = { modifier ->
                val looseLabel = stringResource(R.string.insights_loose_full, loose)
                CommitmentTile(modifier) {
                    InsightsCount(loose, R.string.insights_loose_ends,
                        Modifier.clearAndSetSemantics { contentDescription = looseLabel },
                        color = if (showDistribution) colors.tertiary else colors.primary)
                }
            }
        )
        if (backlog.total == 0 && backlog.activeWithoutPendingOccurrence == 0) {
            InsightsText(stringResource(if (fromReview) R.string.review_no_current else R.string.insights_no_outstanding),
                style = MaterialTheme.typography.bodySmall)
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
private fun CommitmentTile(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(12.dp)).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp), content = content)
}
