package com.brixavier.tskr.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.brixavier.tskr.R
import com.brixavier.tskr.captureIntent
import com.brixavier.tskr.data.PendingUnscheduledTask
import com.brixavier.tskr.data.ReminderDatabase
import com.brixavier.tskr.personality.ActionType
import com.brixavier.tskr.personality.PersonalityContext
import com.brixavier.tskr.personality.PersonalityEngine
import com.brixavier.tskr.personality.PersonalityRandomizer
import com.brixavier.tskr.ui.commitmentAgeDays
import com.brixavier.tskr.ui.homeCommitmentPreview
import com.brixavier.tskr.widgetReviewIntent
import java.time.ZonedDateTime
import kotlinx.coroutines.flow.first

private val showTitlesKey = booleanPreferencesKey("loose_ends_show_titles")

internal fun looseEndsPreviewLimit(width: Float, height: Float, scale: Float, showTitles: Boolean): Int =
    when {
        !showTitles || width < 220 -> 0
        height >= 306 && scale <= 1.15f -> 3
        height >= 258 && scale <= 1.25f -> 2
        height >= 224 -> 1
        height >= 120 && scale <= 1.15f -> 1
        else -> 0
    }

internal fun looseEndsMessage(count: Int, oldestAgeDays: Int? = null): String = PersonalityEngine(randomizer = object : PersonalityRandomizer {
    override fun <T> shuffle(list: List<T>): List<T> = list
}).getMessage(
    PersonalityContext(
        actionType = ActionType.UNSCHEDULED_COMMITMENTS,
        outstandingCommitments = count,
        oldestCommitmentAgeDays = oldestAgeDays
    )
).text

class LooseEndsWidget : GlanceAppWidget() {
    override val stateDefinition = PreferencesGlanceStateDefinition
    override val sizeMode = SizeMode.Responsive(
        setOf(DpSize(112.dp, 106.dp), DpSize(112.dp, 176.dp), DpSize(220.dp, 120.dp), DpSize(220.dp, 224.dp), DpSize(220.dp, 258.dp), DpSize(220.dp, 306.dp))
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val tasksFlow = ReminderDatabase.getDatabase(context).reminderDao().observePendingUnscheduledTasks()
        val initial = tasksFlow.first()
        provideContent {
            val tasks by tasksFlow.collectAsState(initial)
            val now = ZonedDateTime.now()
            val showTitles = currentState<Preferences>()[showTitlesKey] == true
            GlanceTheme { LooseEndsContent(tasks, now, showTitles) }
        }
    }
}

class LooseEndsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = LooseEndsWidget()
}

class ToggleLooseEndsTitles : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        updateAppWidgetState(context, glanceId) { preferences ->
            preferences[showTitlesKey] = preferences[showTitlesKey] != true
        }
        LooseEndsWidget().update(context, glanceId)
    }
}

@Composable
private fun LooseEndsContent(tasks: List<PendingUnscheduledTask>, now: ZonedDateTime, showTitles: Boolean) {
    val context = LocalContext.current
    val size = LocalSize.current
    val compact = size.width < 220.dp
    val expanded = size.height >= 224.dp && !compact
    val limit = looseEndsPreviewLimit(size.width.value, size.height.value, context.resources.configuration.fontScale, showTitles)
    val preview = homeCommitmentPreview(tasks, now, limit)
    val oldestAgeDays = tasks.mapNotNull { commitmentAgeDays(it, now) }.maxOrNull()
    val capture = actionStartActivity(captureIntent(context))
    val review = actionStartActivity(widgetReviewIntent(context))
    val captureLabel = context.getString(R.string.quick_capture)
    val reviewLabel = context.getString(R.string.home_review_commitments)
    val colors = GlanceTheme.colors

    Column(
        GlanceModifier
            .fillMaxSize()
            .background(colors.surface)
            .cornerRadius(22.dp)
            .padding(if (compact) 10.dp else 14.dp)
    ) {
        if (compact) {
            Column(GlanceModifier.fillMaxWidth().clickable(review)) {
                LooseEndsTitle()
                LooseEndsCount(tasks.size, compact = true)
            }
            Spacer(GlanceModifier.defaultWeight())
            if (size.height >= 176.dp) {
                LooseEndsMessage(tasks.size, oldestAgeDays)
                Spacer(GlanceModifier.defaultWeight())
            }
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                LooseEndsIconAction(captureLabel, R.drawable.ic_quick_capture, capture, true, GlanceModifier.defaultWeight())
                Spacer(GlanceModifier.width(6.dp))
                LooseEndsIconAction(reviewLabel, R.drawable.ic_loose_ends_review, review, false, GlanceModifier.defaultWeight())
            }
        } else if (!expanded) {
            Row(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Column(GlanceModifier.defaultWeight()) {
                    LooseEndsHeading(showTitles, tasks.isNotEmpty(), review)
                    LooseEndsCount(tasks.size, compact = true)
                    LooseEndsMessage(tasks.size, oldestAgeDays)
                    if (preview.isNotEmpty()) {
                        Spacer(GlanceModifier.height(4.dp))
                        Column(GlanceModifier.fillMaxWidth()) {
                            preview.forEach { LooseEndsPreview(it, null, expanded = false) }
                            LooseEndsRemainder(tasks.size - preview.size)
                        }
                    }
                }
                Spacer(GlanceModifier.width(8.dp))
                Column(GlanceModifier.width(48.dp)) {
                    LooseEndsIconAction(captureLabel, R.drawable.ic_quick_capture, capture, true)
                    Spacer(GlanceModifier.height(6.dp))
                    LooseEndsIconAction(reviewLabel, R.drawable.ic_loose_ends_review, review, false)
                }
            }
        } else {
            Column(GlanceModifier.defaultWeight()) {
                LooseEndsHeading(showTitles, tasks.isNotEmpty(), review)
                LooseEndsCount(tasks.size)
                Spacer(GlanceModifier.height(2.dp))
                LooseEndsMessage(tasks.size, oldestAgeDays)
                Spacer(GlanceModifier.height(10.dp))
                if (preview.isNotEmpty()) {
                    // Nest preview rows + remainder in a single child Column so the outer Column
                    // stays well below Glance's 10-direct-children RemoteViews limit.
                    Column(GlanceModifier.fillMaxWidth()) {
                        preview.forEachIndexed { index, task ->
                            if (index > 0) Spacer(GlanceModifier.height(6.dp))
                            LooseEndsPreview(task, commitmentAgeDays(task, now), expanded = true)
                        }
                        if (tasks.size > preview.size) {
                            Spacer(GlanceModifier.height(6.dp))
                            LooseEndsRemainder(tasks.size - preview.size)
                        }
                    }
                } else if (tasks.isNotEmpty() && !showTitles) {
                    Box(
                        GlanceModifier
                            .fillMaxWidth()
                            .background(colors.surfaceVariant)
                            .cornerRadius(12.dp)
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .clickable(actionRunCallback<ToggleLooseEndsTitles>()),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = "Titles hidden · Tap the eye to preview",
                            maxLines = 2,
                            style = TextStyle(color = colors.onSurfaceVariant, fontSize = 12.sp)
                        )
                    }
                }
            }
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                LooseEndsTextAction(context.getString(R.string.loose_ends_capture), capture, true, GlanceModifier.defaultWeight())
                Spacer(GlanceModifier.width(8.dp))
                LooseEndsTextAction(context.getString(R.string.loose_ends_review), review, false, GlanceModifier.defaultWeight())
            }
        }
    }
}

@Composable
private fun LooseEndsHeading(showTitles: Boolean, hasTasks: Boolean, onHeaderClick: Action) {
    val context = LocalContext.current
    val colors = GlanceTheme.colors
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(GlanceModifier.defaultWeight().clickable(onHeaderClick)) { LooseEndsTitle() }
        if (hasTasks) {
            val label = context.getString(if (showTitles) R.string.loose_ends_hide_titles else R.string.loose_ends_show_titles)
            val iconRes = if (showTitles) R.drawable.ic_loose_ends_privacy else R.drawable.ic_loose_ends_privacy_off
            val iconTint = if (showTitles) colors.primary else colors.onSurfaceVariant
            Box(
                GlanceModifier
                    .height(32.dp)
                    .width(40.dp)
                    .cornerRadius(12.dp)
                    .clickable(actionRunCallback<ToggleLooseEndsTitles>()),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    ImageProvider(iconRes),
                    label,
                    GlanceModifier.size(19.dp),
                    colorFilter = ColorFilter.tint(iconTint)
                )
            }
        }
    }
}

@Composable
private fun LooseEndsTitle() {
    Text(
        LocalContext.current.getString(R.string.home_commitments),
        maxLines = 1,
        style = TextStyle(color = GlanceTheme.colors.onSurface, fontWeight = FontWeight.Bold, fontSize = 17.sp)
    )
}

@Composable
private fun LooseEndsCount(count: Int, compact: Boolean = false) {
    val context = LocalContext.current
    val text = if (compact) context.resources.getQuantityString(R.plurals.loose_ends_count_compact, count, count)
        else context.resources.getQuantityString(R.plurals.loose_ends_count, count, count)
    Text(
        text,
        maxLines = 1,
        style = TextStyle(color = GlanceTheme.colors.primary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    )
}

@Composable
private fun LooseEndsMessage(count: Int, oldestAgeDays: Int? = null) {
    val text = if (count == 0) LocalContext.current.getString(R.string.unscheduled_empty)
        else looseEndsMessage(count, oldestAgeDays)
    Text(
        text,
        maxLines = 2,
        style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 12.sp)
    )
}

@Composable
private fun LooseEndsRemainder(remaining: Int) {
    if (remaining <= 0) return
    Text(
        LocalContext.current.resources.getQuantityString(R.plurals.home_commitments_remaining, remaining, remaining),
        maxLines = 1,
        style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 11.sp)
    )
}

@Composable
private fun LooseEndsPreview(task: PendingUnscheduledTask, age: Int?, expanded: Boolean) {
    val context = LocalContext.current
    val colors = GlanceTheme.colors
    if (expanded) {
        Box(
            GlanceModifier
                .fillMaxWidth()
                .background(colors.surfaceVariant)
                .cornerRadius(12.dp)
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .clickable(actionStartActivity(widgetReviewIntent(context, task.occurrenceId))),
            contentAlignment = Alignment.CenterStart
        ) {
            Column(GlanceModifier.fillMaxWidth()) {
                Text(
                    task.title,
                    maxLines = 1,
                    style = TextStyle(color = colors.onSurfaceVariant, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                )
                if (age != null) {
                    Spacer(GlanceModifier.height(2.dp))
                    val label = when (age) {
                        0 -> context.getString(R.string.home_captured_today)
                        1 -> context.getString(R.string.home_captured_yesterday)
                        else -> context.resources.getQuantityString(R.plurals.home_captured_days_ago, age, age)
                    }
                    Text(label, maxLines = 1, style = TextStyle(color = colors.onSurfaceVariant, fontSize = 11.sp))
                }
            }
        }
    } else {
        Box(
            GlanceModifier
                .fillMaxWidth()
                .height(26.dp)
                .clickable(actionStartActivity(widgetReviewIntent(context, task.occurrenceId))),
            contentAlignment = Alignment.CenterStart
        ) {
            Text(
                task.title,
                maxLines = 1,
                style = TextStyle(color = colors.onSurface, fontWeight = FontWeight.Medium, fontSize = 12.sp)
            )
        }
    }
}

@Composable
private fun LooseEndsIconAction(
    label: String,
    icon: Int,
    action: Action,
    primary: Boolean,
    modifier: GlanceModifier = GlanceModifier.width(48.dp)
) {
    val colors = GlanceTheme.colors
    Box(
        modifier
            .height(48.dp)
            .cornerRadius(14.dp)
            .background(if (primary) colors.primary else colors.surfaceVariant)
            .clickable(action),
        contentAlignment = Alignment.Center
    ) {
        Image(
            ImageProvider(icon),
            label,
            GlanceModifier.size(22.dp),
            colorFilter = ColorFilter.tint(if (primary) colors.onPrimary else colors.onSurfaceVariant)
        )
    }
}

@Composable
private fun LooseEndsTextAction(label: String, action: Action, primary: Boolean, modifier: GlanceModifier) {
    val colors = GlanceTheme.colors
    Box(
        modifier
            .height(48.dp)
            .cornerRadius(14.dp)
            .background(if (primary) colors.primary else colors.surfaceVariant)
            .clickable(action),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            maxLines = 1,
            style = TextStyle(
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = if (primary) colors.onPrimary else colors.onSurfaceVariant
            )
        )
    }
}
