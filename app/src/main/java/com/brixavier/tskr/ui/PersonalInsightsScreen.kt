package com.brixavier.tskr.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.brixavier.tskr.R
import com.brixavier.tskr.model.InsightsPeriod
import com.brixavier.tskr.model.InsightsWindow
import com.brixavier.tskr.model.PersonalInsights
import com.brixavier.tskr.personality.InsightsPersonalitySurface
import com.brixavier.tskr.personality.PersonalityEngine
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.time.format.FormatStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest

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
    showBack: Boolean = true,
    onSubDestinationChanged: (Boolean) -> Unit = {},
    onBack: () -> Unit
) {
    var period by rememberSaveable { mutableStateOf(InsightsPeriod.THIS_WEEK) }
    var retry by remember { mutableIntStateOf(0) }
    var destination by rememberSaveable { mutableStateOf(InsightsDestination.BASIC) }
    LaunchedEffect(destination) {
        onSubDestinationChanged(destination != InsightsDestination.BASIC)
    }
    val basicScroll = rememberLazyListState()
    val hasBack = showBack || destination != InsightsDestination.BASIC
    val goBack = {
        if (destination == InsightsDestination.BASIC) onBack() else destination = InsightsDestination.BASIC
    }
    val weekly = destination == InsightsDestination.WEEKLY_REVIEW
    val reportPeriod = if (weekly) InsightsPeriod.PREVIOUS_WEEK else period
    var info by rememberSaveable { mutableStateOf(false) }
    var selectedReport by remember(period, retry) { mutableStateOf<Result<PersonalInsights>?>(null) }
    var weeklyReport by remember(retry) { mutableStateOf<Result<PersonalInsights>?>(null) }
    val report = if (weekly) weeklyReport else selectedReport
    val data = report?.getOrNull()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val reader by rememberUpdatedState(loadReport)

    LaunchedEffect(reportPeriod, weekly, retry, changes, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            changes.collectLatest {
                val result = try {
                    Result.success(reader(reportPeriod))
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    Result.failure(failure)
                }
                if (weekly) weeklyReport = result else selectedReport = result
            }
        }
    }
    BackHandler(enabled = hasBack, onBack = goBack)
    if (info) InsightsInformation(data) { info = false }

    Scaffold(topBar = {
        TopAppBar(
            title = {
                InsightsText(stringResource(destination.title), Modifier.semantics { heading() },
                    fontWeight = FontWeight.SemiBold)
            },
            navigationIcon = {
                if (hasBack) {
                    IconButton(onClick = goBack) {
                        val description = if (destination == InsightsDestination.BASIC) R.string.insights_back
                            else R.string.insights_back_to_basic
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(description))
                    }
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
                val screenScroll = rememberLazyListState()
                LazyColumn(
                    Modifier.widthIn(max = 620.dp).fillMaxSize().testTag(destination.tag),
                    state = if (destination == InsightsDestination.BASIC && data != null) basicScroll else screenScroll,
                    contentPadding = PaddingValues(start = TskRSpacing.ScreenMargin, end = TskRSpacing.ScreenMargin, top = 4.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (!weekly) item { InsightsPeriodPicker(period, data?.window) { period = it } }
                    when {
                        report == null -> item {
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
                            val seedKey = "${data.window.period}|${data.window.startInclusive ?: "all"}"
                            when (destination) {
                                InsightsDestination.ADVANCED -> {
                                    val reflection = PersonalityEngine.getInsightsMessages(data, InsightsPersonalitySurface.ADVANCED)?.reflection
                                    item { RecordedActivityChart(data, reflection) }
                                    item { ProductiveWindowCard(data.habits, seedKey) }
                                    item { SnoozeAndAgingCards(data.habits, seedKey) }
                                    item { EquivalentPeriodSummary(data) }
                                    item { InsightsCommitments(data, R.string.insights_distribution, showDistribution = true) }
                                }
                                InsightsDestination.WEEKLY_REVIEW -> weeklyReviewSections(data)
                                InsightsDestination.BASIC -> {
                                    val reflection = checkNotNull(
                                        PersonalityEngine.getInsightsMessages(data, InsightsPersonalitySurface.BASIC)
                                    ).reflection
                                    item { InsightsCompletions(data, reflection) }
                                    item { PersonalHabitHighlights(data.habits, seedKey) }
                                    item {
                                        InsightsShortcut(R.string.insights_advanced_title, Icons.Outlined.BarChart) {
                                            destination = InsightsDestination.ADVANCED
                                        }
                                    }
                                    item {
                                        InsightsShortcut(R.string.review_title, Icons.Outlined.CalendarToday) {
                                            destination = InsightsDestination.WEEKLY_REVIEW
                                        }
                                    }
                                    item { InsightsCommitments(data) }
                                }
                            }
                            item {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Outlined.Info, null, tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp))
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

@Composable
private fun InsightsPeriodPicker(selected: InsightsPeriod, window: InsightsWindow?, onSelect: (InsightsPeriod) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val range = window?.let { insightsDateRange(it) }
    val cutoff = insightsDateFormatter("MMMd")
    val picker: @Composable (Modifier) -> Unit = { modifier ->
        Box(modifier) {
            OutlinedButton(onClick = { expanded = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                InsightsText(stringResource(selected.label()), Modifier.weight(1f, fill = false))
                Icon(Icons.Outlined.ArrowDropDown, stringResource(R.string.insights_more_periods))
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                InsightsPeriod.entries.forEach { period ->
                    DropdownMenuItem(text = { InsightsText(stringResource(period.label())) }, onClick = {
                        expanded = false
                        onSelect(period)
                    })
                }
            }
        }
    }
    val dates: @Composable (Modifier) -> Unit = { modifier ->
        if (range != null) {
            Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                InsightsText(range, style = MaterialTheme.typography.titleSmall)
                if (window.endExclusive?.isAfter(window.asOf) == true) {
                    InsightsText(stringResource(R.string.insights_through_date, cutoff.format(window.asOf.atZone(window.zone))),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (range != null && maxWidth >= 306.dp * LocalDensity.current.fontScale) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                picker(Modifier.weight(0.46f))
                dates(Modifier.weight(0.54f))
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                picker(Modifier.fillMaxWidth())
                dates(Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun InsightsCompletions(report: PersonalInsights, @StringRes encouragement: Int) {
    val completed = report.recordedCompletions.count
    val undated = report.recordedCompletions.retainedWithoutCompletionTime
    val count = insightsNumbers().format(completed)
    val number: @Composable () -> Unit = {
        InsightsText(count, style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold)
    }
    InsightsCard(R.string.insights_recorded_completions, Icons.Outlined.CheckCircle, emphasis = true) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (maxWidth >= 255.dp * LocalDensity.current.fontScale && completed < 100_000) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    number()
                    InsightsText(stringResource(encouragement), Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium)
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    number()
                    InsightsText(stringResource(encouragement), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        InsightsText(stringResource(if (completed == 0) R.string.insights_no_completions else R.string.insights_completion_fact),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (undated > 0) {
            InsightsText(pluralStringResource(R.plurals.insights_undated, undated, undated),
                style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun InsightsShortcut(@StringRes title: Int, icon: ImageVector, onOpen: () -> Unit) {
    Card(onClick = onOpen, modifier = Modifier.fillMaxWidth(), shape = insightsCardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
            InsightsText(stringResource(title), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold)
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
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
