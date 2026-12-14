package com.brixavier.tskr.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.brixavier.tskr.R
import com.brixavier.tskr.model.InsightsPeriod
import com.brixavier.tskr.model.PersonalInsights
import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.time.format.FormatStyle
import kotlinx.coroutines.CancellationException
import com.brixavier.tskr.personality.InsightsPersonalitySurface
import com.brixavier.tskr.personality.PersonalityEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest

private val primaryPeriods = listOf(InsightsPeriod.THIS_WEEK, InsightsPeriod.PREVIOUS_WEEK, InsightsPeriod.THIS_MONTH)
internal val insightsCardShape = RoundedCornerShape(24.dp)

private enum class InsightsDestination(@StringRes val title: Int, val tag: String) {
    BASIC(R.string.insights_title, "personal-insights"),
    ADVANCED(R.string.insights_advanced_title, "advanced-insights"),
    WEEKLY_REVIEW(R.string.review_title, "weekly-review")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PersonalInsightsScreen(
    changes: Flow<Unit>,
    loadReport: suspend (InsightsPeriod) -> PersonalInsights,
    onBack: () -> Unit
) {
    var period by rememberSaveable { mutableStateOf(InsightsPeriod.THIS_WEEK) }
    var retry by remember { mutableIntStateOf(0) }
    var destination by rememberSaveable { mutableStateOf(InsightsDestination.BASIC) }
    val goBack = {
        if (destination == InsightsDestination.BASIC) onBack() else destination = InsightsDestination.BASIC
    }
    val reportPeriod = if (destination == InsightsDestination.WEEKLY_REVIEW) InsightsPeriod.PREVIOUS_WEEK else period
    var info by rememberSaveable { mutableStateOf(false) }
    var report by remember(reportPeriod, retry) { mutableStateOf<Result<PersonalInsights>?>(null) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val reader by rememberUpdatedState(loadReport)

    LaunchedEffect(reportPeriod, retry, changes, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            changes.collectLatest {
                report = try {
                    Result.success(reader(reportPeriod))
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    Result.failure(failure)
                }
            }
        }
    }
    BackHandler(onBack = goBack)
    if (info) InsightsInformation(report?.getOrNull()) { info = false }

    Scaffold(topBar = {
        TopAppBar(
            title = {
                InsightsText(stringResource(destination.title),
                    Modifier.semantics { heading() },
                    fontWeight = FontWeight.SemiBold)
            },
            navigationIcon = {
                IconButton(onClick = goBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(if (destination == InsightsDestination.BASIC) R.string.insights_back else R.string.insights_back_to_basic))
                }
            },
            actions = {
                IconButton(onClick = { info = true }) {
                    Icon(Icons.Outlined.Info, stringResource(R.string.insights_info))
                }
            }
        )
    }) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            key(destination) {
                LazyColumn(
                    Modifier.widthIn(max = 620.dp).fillMaxSize().testTag(destination.tag),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    if (destination == InsightsDestination.BASIC) item {
                        InsightsText(stringResource(R.string.insights_intro), style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (destination != InsightsDestination.WEEKLY_REVIEW) item { InsightsPeriodPicker(period) { period = it } }
                    val result = report
                    val data = result?.getOrNull()
                    when {
                        result == null -> item {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(Modifier.size(24.dp))
                                InsightsText(stringResource(R.string.insights_loading))
                            }
                        }
                        data == null -> item {
                            Column {
                                InsightsText(stringResource(R.string.insights_load_failed))
                                TextButton(onClick = { retry++ }) { InsightsText(stringResource(R.string.insights_retry)) }
                            }
                        }
                        else -> {
                            when (destination) {
                                InsightsDestination.ADVANCED -> {
                                    val reflection = PersonalityEngine.getInsightsMessages(data, InsightsPersonalitySurface.ADVANCED)?.reflection
                                    item { RecordedActivityChart(data, reflection) }
                                    item { EquivalentPeriodSummary(data) }
                                    item { CommitmentDistributionCard(data) }
                                }
                                InsightsDestination.WEEKLY_REVIEW -> weeklyReviewSections(data)
                                InsightsDestination.BASIC -> {
                                    val reflection = checkNotNull(
                                        PersonalityEngine.getInsightsMessages(data, InsightsPersonalitySurface.BASIC)
                                    ).reflection
                                    item { InsightsCompletions(data, reflection) }
                                    item { InsightsBacklog(data) }
                                    item { WeeklyReviewEntry { destination = InsightsDestination.WEEKLY_REVIEW } }
                                    item {
                                        TextButton(onClick = { destination = InsightsDestination.ADVANCED }) {
                                            InsightsText(stringResource(R.string.insights_open_advanced))
                                        }
                                    }
                                }
                            }
                            item {
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Icon(Icons.Outlined.Info, null, tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp))
                                    InsightsText(stringResource(R.string.insights_coverage), style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InsightsPeriodPicker(selected: InsightsPeriod, onSelect: (InsightsPeriod) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val density = LocalDensity.current
        val measurer = rememberTextMeasurer()
        val textStyle = MaterialTheme.typography.labelLarge
        val segmentWidth = (maxWidth - 48.dp) / primaryPeriods.size
        val fits = primaryPeriods.all {
            val text = stringResource(it.label())
            measurer.measure(text, style = textStyle, maxLines = 1).size.width <=
                with(density) { (segmentWidth - 24.dp).toPx() }
        }
        val segmented = selected in primaryPeriods && density.fontScale <= 1.2f && fits
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (segmented) {
                SingleChoiceSegmentedButtonRow(Modifier.weight(1f)) {
                    primaryPeriods.forEachIndexed { index, period ->
                        SegmentedButton(
                            selected = selected == period,
                            onClick = { onSelect(period) },
                            shape = SegmentedButtonDefaults.itemShape(index, primaryPeriods.size),
                            icon = {},
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = MaterialTheme.colorScheme.primary,
                                activeContentColor = MaterialTheme.colorScheme.onPrimary,
                                inactiveContainerColor = lerp(MaterialTheme.colorScheme.surface,
                                    MaterialTheme.colorScheme.secondaryContainer, 0.30f),
                                inactiveContentColor = MaterialTheme.colorScheme.onSurface
                            ),
                            label = { InsightsText(stringResource(period.label()), style = textStyle) }
                        )
                    }
                }
            }
            Box {
                if (segmented) {
                    IconButton(onClick = { expanded = true }) {
                        Icon(Icons.Outlined.MoreHoriz, stringResource(R.string.insights_more_periods))
                    }
                } else {
                    OutlinedButton(onClick = { expanded = true }) {
                        InsightsText(stringResource(selected.label()))
                        Icon(Icons.Outlined.ArrowDropDown, null)
                    }
                }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    InsightsPeriod.entries.filter { !segmented || it !in primaryPeriods }.forEach { period ->
                        DropdownMenuItem(text = { InsightsText(stringResource(period.label())) }, onClick = {
                            expanded = false
                            onSelect(period)
                        })
                    }
                }
            }
        }
    }
}

@Composable
private fun InsightsCompletions(report: PersonalInsights, @StringRes encouragement: Int) {
    val locale = LocalConfiguration.current.locales[0]
    val number = remember(locale) { NumberFormat.getIntegerInstance(locale) }
    val date = remember(locale) {
        DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
            .withDecimalStyle(DecimalStyle.of(locale))
    }
    val window = report.window
    val start = window.startInclusive
    val end = window.endExclusive
    val label = when {
        start == null || end == null -> stringResource(R.string.insights_all_retained)
        window.period == InsightsPeriod.TODAY -> date.format(start.atZone(window.zone))
        else -> stringResource(R.string.insights_date_span, date.format(start.atZone(window.zone)),
            date.format(end.minusNanos(1).atZone(window.zone)))
    }
    val completed = report.recordedCompletions.count
    val undated = report.recordedCompletions.retainedWithoutCompletionTime

    Card(
        Modifier.fillMaxWidth(),
        shape = insightsCardShape,
        colors = CardDefaults.cardColors(containerColor = lerp(MaterialTheme.colorScheme.surface,
            MaterialTheme.colorScheme.primaryContainer, 0.33f), contentColor = MaterialTheme.colorScheme.onSurface)
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                InsightsText(stringResource(R.string.insights_recorded_completions),
                    Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Icon(Icons.Outlined.CheckCircle, null, Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary)
            }
            InsightsText(number.format(completed), style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.Bold)
            InsightsText(label, style = MaterialTheme.typography.titleSmall)
            InsightsText(stringResource(if (completed == 0) R.string.insights_no_completions
                else R.string.insights_completion_fact),
                style = MaterialTheme.typography.bodyMedium)
            if (undated > 0) {
                InsightsText(pluralStringResource(R.plurals.insights_undated, undated, undated),
                    style = MaterialTheme.typography.bodySmall)
            }
            HorizontalDivider(Modifier.padding(top = 4.dp),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.20f))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(24.dp))
                InsightsText(stringResource(encouragement), style = MaterialTheme.typography.bodyMedium,
                    fontStyle = FontStyle.Italic)
            }
        }
    }
}

@Composable
private fun InsightsBacklog(report: PersonalInsights) {
    val locale = LocalConfiguration.current.locales[0]
    val number = remember(locale) { NumberFormat.getIntegerInstance(locale) }
    val backlog = report.outstanding
    val colors = MaterialTheme.colorScheme
    val metrics = listOf(
        InsightTile(R.string.insights_outstanding, backlog.total, Icons.Outlined.Layers,
            lerp(colors.surface, colors.secondaryContainer, 0.28f), colors.onSurface, R.string.insights_outstanding_full),
        InsightTile(R.string.insights_loose_ends, backlog.looseEnds, Icons.Outlined.Inbox,
            lerp(colors.surface, colors.tertiaryContainer, 0.28f), colors.onSurface, R.string.insights_loose_full),
        InsightTile(R.string.insights_scheduled, backlog.scheduled, Icons.Outlined.CalendarToday,
            colors.surfaceContainerHigh, colors.onSurface, R.string.insights_scheduled_full),
        InsightTile(R.string.insights_overdue, backlog.overdue, Icons.Outlined.Schedule,
            if (backlog.overdue > 0) colors.errorContainer else colors.surfaceContainer,
            if (backlog.overdue > 0) colors.onErrorContainer else colors.onSurface, R.string.insights_overdue_full)
    )
    val fontScale = LocalDensity.current.fontScale

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (fontScale >= 1.5f) {
            InsightsBacklogHeading()
            InsightsSnapshotLabel()
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                InsightsBacklogHeading(Modifier.weight(1f))
                InsightsSnapshotLabel()
            }
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val columns = if (maxWidth >= 300.dp && fontScale < 1.5f) 2 else 1
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                metrics.chunked(columns).forEach { row ->
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { metric ->
                            InsightMetricCard(metric, number.format(metric.count), Modifier.weight(1f).fillMaxHeight())
                        }
                    }
                }
            }
        }
        if (backlog.total == 0 && backlog.activeWithoutPendingOccurrence == 0) {
            InsightsText(stringResource(R.string.insights_no_outstanding), style = MaterialTheme.typography.bodyMedium)
        }
        val coverage = listOf(
            R.plurals.insights_missing_occurrence to backlog.activeWithoutPendingOccurrence,
            R.plurals.insights_unclassified to backlog.pendingWithoutClassifiableSchedule,
            R.plurals.insights_unresolved to backlog.scheduledWithUnresolvedDeadline
        )
        for ((label, count) in coverage) {
            if (count > 0) InsightsText(pluralStringResource(label, count, count),
                color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun InsightsBacklogHeading(modifier: Modifier = Modifier) {
    InsightsText(stringResource(R.string.insights_current_commitments), modifier.semantics { heading() },
        style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
}

@Composable
private fun InsightsSnapshotLabel() {
    InsightsText(stringResource(R.string.insights_right_now), style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
}

private data class InsightTile(
    @StringRes val label: Int,
    val count: Int,
    val icon: ImageVector,
    val background: Color,
    val foreground: Color,
    @StringRes val accessibleLabel: Int
)

@Composable
private fun InsightMetricCard(metric: InsightTile, count: String, modifier: Modifier) {
    val announcement = stringResource(metric.accessibleLabel, count)
    Card(modifier.clearAndSetSemantics { contentDescription = announcement }, shape = insightsCardShape,
        colors = CardDefaults.cardColors(containerColor = metric.background, contentColor = metric.foreground)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(metric.icon, null, Modifier.size(28.dp))
            InsightsText(count, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            InsightsText(stringResource(metric.label), style = MaterialTheme.typography.titleSmall)
        }
    }
}

@Composable
private fun InsightsInformation(report: PersonalInsights?, onDismiss: () -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val formatter = remember(locale) {
        DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).withLocale(locale)
            .withDecimalStyle(DecimalStyle.of(locale))
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { InsightsText(stringResource(R.string.insights_info)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                InsightsText(stringResource(R.string.insights_info_completions))
                InsightsText(stringResource(R.string.insights_coverage))
                if (report != null) {
                    InsightsText(stringResource(R.string.insights_reporting_zone, report.window.zone.id))
                    InsightsText(stringResource(R.string.insights_as_of,
                        formatter.format(report.window.asOf.atZone(report.window.zone))))
                }
                InsightsText(stringResource(R.string.insights_info_backlog))
                InsightsText(stringResource(R.string.insights_info_metrics))
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { InsightsText(stringResource(android.R.string.ok)) } }
    )
}

@StringRes
private fun InsightsPeriod.label(): Int = when (this) {
    InsightsPeriod.TODAY -> R.string.insights_today
    InsightsPeriod.THIS_WEEK -> R.string.insights_this_week
    InsightsPeriod.PREVIOUS_WEEK -> R.string.insights_previous_week
    InsightsPeriod.THIS_MONTH -> R.string.insights_this_month
    InsightsPeriod.PREVIOUS_MONTH -> R.string.insights_previous_month
    InsightsPeriod.LAST_SEVEN_DAYS -> R.string.insights_last_seven
    InsightsPeriod.LAST_THIRTY_DAYS -> R.string.insights_last_thirty
    InsightsPeriod.ALL_TIME -> R.string.insights_all_time
}

@Composable
internal fun InsightsText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    fontStyle: FontStyle? = null
) {
    Text(text, modifier, color = color, fontWeight = fontWeight, fontStyle = fontStyle,
        style = style.copy(textDirection = TextDirection.Content))
}
