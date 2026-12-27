package com.brixavier.tskr.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.*
import androidx.glance.text.FontStyle
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.brixavier.tskr.MainActivity
import com.brixavier.tskr.R
import com.brixavier.tskr.data.ReminderDatabase
import java.util.Date

class TskRWidget : GlanceAppWidget() {

    companion object {
        val SMALL_SQUARE = DpSize(120.dp, 120.dp)
        val MEDIUM_RECTANGLE = DpSize(220.dp, 120.dp)
        val LARGE_RECTANGLE = DpSize(260.dp, 200.dp)

        val OpenAddSheetKey = ActionParameters.Key<Boolean>(MainActivity.EXTRA_OPEN_ADD_SHEET)
        val ReminderIdKey = ActionParameters.Key<String>(MainActivity.EXTRA_OPEN_REMINDER_ID)
        val OccurrenceIdKey = ActionParameters.Key<String>("EXTRA_OCCURRENCE_ID")

        private const val LARGE_QUERY_LIMIT = 12
    }

    override val sizeMode = SizeMode.Responsive(
        setOf(SMALL_SQUARE, MEDIUM_RECTANGLE, LARGE_RECTANGLE)
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val database = ReminderDatabase.getDatabase(context)
        val initialState = WidgetDataResolver.resolveWidgetState(database, limit = LARGE_QUERY_LIMIT)
        val widgetStates = WidgetDataResolver.observeWidgetState(database, limit = LARGE_QUERY_LIMIT)

        provideContent {
            val widgetState by widgetStates.collectAsState(initialState)
            GlanceTheme {
                TskRWidgetContent(widgetState)
            }
        }
    }

    @Composable
    private fun TskRWidgetContent(state: WidgetUiState) {
        val size = LocalSize.current
        val now = Date()

        when {
            size.height >= LARGE_RECTANGLE.height -> LargeWidgetLayout(state, now)
            size.width >= MEDIUM_RECTANGLE.width -> MediumWidgetLayout(state, now)
            else -> SmallWidgetLayout(state, now)
        }
    }

    @Composable
    private fun AddPill(compact: Boolean) {
        val colors = GlanceTheme.colors
        Box(
            modifier = GlanceModifier
                .background(colors.primaryContainer)
                .cornerRadius(if (compact) 12.dp else 16.dp)
                .padding(horizontal = if (compact) 8.dp else 12.dp, vertical = if (compact) 6.dp else 6.dp)
                .clickable(actionStartActivity<MainActivity>(actionParametersOf(OpenAddSheetKey to true))),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.Vertical.CenterVertically) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_add),
                    contentDescription = "Add Task",
                    modifier = GlanceModifier.size(if (compact) 14.dp else 16.dp),
                    colorFilter = ColorFilter.tint(colors.onPrimaryContainer)
                )
                if (!compact) {
                    Spacer(modifier = GlanceModifier.width(4.dp))
                    Text(
                        text = "Add",
                        style = TextStyle(
                            color = colors.onPrimaryContainer,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    )
                }
            }
        }
    }

    @Composable
    private fun HeroCompletePill(occurrenceId: String, compact: Boolean = false) {
        val colors = GlanceTheme.colors
        Row(
            modifier = GlanceModifier
                .background(colors.primary)
                .cornerRadius(if (compact) 8.dp else 10.dp)
                .padding(horizontal = if (compact) 8.dp else 10.dp, vertical = if (compact) 4.dp else 6.dp)
                .clickable(
                    actionRunCallback<CompleteTaskActionCallback>(
                        actionParametersOf(CompleteTaskActionCallback.TargetOccurrenceIdKey to occurrenceId)
                    )
                ),
            verticalAlignment = Alignment.Vertical.CenterVertically
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_widget_check),
                contentDescription = null,
                modifier = GlanceModifier.size(if (compact) 12.dp else 13.dp),
                colorFilter = ColorFilter.tint(colors.onPrimary)
            )
            Spacer(modifier = GlanceModifier.width(4.dp))
            Text(
                text = "Complete",
                style = TextStyle(
                    color = colors.onPrimary,
                    fontSize = if (compact) 10.sp else 11.sp,
                    fontWeight = FontWeight.Bold
                )
            )
        }
    }

    @Composable
    private fun SecondaryTaskRow(task: WidgetTaskItem, now: Date, showPlanName: Boolean) {
        val colors = GlanceTheme.colors
        val timeColor = if (task.isOverdue) colors.error else colors.onSurfaceVariant
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.Vertical.CenterVertically
        ) {
            Row(
                modifier = GlanceModifier
                    .defaultWeight()
                    .clickable(
                        actionStartActivity<MainActivity>(
                            actionParametersOf(
                                ReminderIdKey to task.reminderId,
                                OccurrenceIdKey to task.occurrenceId
                            )
                        )
                    ),
                verticalAlignment = Alignment.Vertical.CenterVertically
            ) {
                if (task.isImportant()) {
                    Image(
                        provider = ImageProvider(R.drawable.ic_widget_flag),
                        contentDescription = "Important",
                        modifier = GlanceModifier.size(14.dp),
                        colorFilter = ColorFilter.tint(colors.error)
                    )
                    Spacer(modifier = GlanceModifier.width(6.dp))
                }
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = task.title,
                        style = TextStyle(
                            color = colors.onSurface,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 1
                    )
                    if (showPlanName && !task.planName.isNullOrBlank()) {
                        Text(
                            text = task.planName,
                            style = TextStyle(
                                color = colors.onSurfaceVariant,
                                fontSize = 11.sp
                            ),
                            maxLines = 1
                        )
                    }
                }
                Spacer(modifier = GlanceModifier.width(6.dp))
                Text(
                    text = formatWidgetTaskSchedule(task, now),
                    style = TextStyle(
                        color = timeColor,
                        fontSize = 11.sp,
                        fontWeight = if (task.isOverdue) FontWeight.Bold else FontWeight.Normal
                    ),
                    maxLines = 1
                )
            }

            Spacer(modifier = GlanceModifier.width(6.dp))
            Box(
                modifier = GlanceModifier
                    .size(32.dp)
                    .cornerRadius(16.dp)
                    .clickable(
                        actionRunCallback<CompleteTaskActionCallback>(
                            actionParametersOf(CompleteTaskActionCallback.TargetOccurrenceIdKey to task.occurrenceId)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_circle),
                    contentDescription = "Complete ${task.title}",
                    modifier = GlanceModifier.size(20.dp),
                    colorFilter = ColorFilter.tint(if (task.isOverdue) colors.error else colors.onSurfaceVariant)
                )
            }
        }
    }

    /**
     * Small 2x2 widget layout focusing on quick accountability glance.
     */
    @Composable
    private fun SmallWidgetLayout(state: WidgetUiState, now: Date) {
        val tasks = state.pendingTasks
        val colors = GlanceTheme.colors

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(colors.surface)
                .cornerRadius(22.dp)
                .padding(10.dp),
            verticalAlignment = Alignment.Vertical.Top
        ) {
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                verticalAlignment = Alignment.Vertical.CenterVertically
            ) {
                Text(
                    text = "Tsk.R",
                    style = TextStyle(
                        color = colors.onSurface,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    modifier = GlanceModifier
                        .defaultWeight()
                        .clickable(actionStartActivity<MainActivity>())
                )

                AddPill(compact = true)
            }

            if (tasks.isNotEmpty()) {
                val primaryTask = tasks[0]
                val scheduleColor = if (primaryTask.isOverdue) colors.error else colors.primary
                Column(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .background(colors.surfaceVariant)
                        .cornerRadius(14.dp)
                        .padding(10.dp)
                ) {
                    Column(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .clickable(
                                actionStartActivity<MainActivity>(
                                    actionParametersOf(
                                        ReminderIdKey to primaryTask.reminderId,
                                        OccurrenceIdKey to primaryTask.occurrenceId
                                    )
                                )
                            )
                    ) {
                        Text(
                            text = formatWidgetTaskSchedule(primaryTask, now),
                            style = TextStyle(
                                color = scheduleColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                        Spacer(modifier = GlanceModifier.height(2.dp))
                        Row(verticalAlignment = Alignment.Vertical.CenterVertically) {
                            if (primaryTask.isImportant()) {
                                Image(
                                    provider = ImageProvider(R.drawable.ic_widget_flag),
                                    contentDescription = "Important",
                                    modifier = GlanceModifier.size(13.dp),
                                    colorFilter = ColorFilter.tint(colors.error)
                                )
                                Spacer(modifier = GlanceModifier.width(4.dp))
                            }
                            Text(
                                text = primaryTask.title,
                                style = TextStyle(
                                    color = colors.onSurfaceVariant,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1
                            )
                        }
                    }

                    Spacer(modifier = GlanceModifier.defaultWeight())

                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Vertical.CenterVertically
                    ) {
                        HeroCompletePill(primaryTask.occurrenceId, compact = true)
                    }
                }
            } else {
                Box(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .clickable(actionStartActivity<MainActivity>()),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "All clear",
                        style = TextStyle(
                            color = colors.onSurface,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
        }
    }

    /**
     * Medium 3x2 / 4x2 productivity layout with compact personality.
     */
    @Composable
    private fun MediumWidgetLayout(state: WidgetUiState, now: Date) {
        val tasks = state.pendingTasks
        val colors = GlanceTheme.colors

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(colors.surface)
                .cornerRadius(22.dp)
                .padding(12.dp),
            verticalAlignment = Alignment.Vertical.Top
        ) {
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                verticalAlignment = Alignment.Vertical.CenterVertically
            ) {
                Text(
                    text = "Tsk.R",
                    style = TextStyle(
                        color = colors.onSurface,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    modifier = GlanceModifier
                        .defaultWeight()
                        .clickable(actionStartActivity<MainActivity>())
                )

                AddPill(compact = false)
            }

            if (tasks.isNotEmpty()) {
                val primaryTask = tasks[0]
                val remainingTasks = tasks.drop(1).take(1)
                val scheduleColor = if (primaryTask.isOverdue) colors.error else colors.primary

                Column(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .background(colors.surfaceVariant)
                        .cornerRadius(14.dp)
                        .padding(10.dp)
                ) {
                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Vertical.CenterVertically
                    ) {
                        Column(
                            modifier = GlanceModifier
                                .defaultWeight()
                                .clickable(
                                    actionStartActivity<MainActivity>(
                                        actionParametersOf(
                                            ReminderIdKey to primaryTask.reminderId,
                                            OccurrenceIdKey to primaryTask.occurrenceId
                                        )
                                    )
                                )
                        ) {
                            Text(
                                text = formatWidgetTaskSchedule(primaryTask, now),
                                style = TextStyle(
                                    color = scheduleColor,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1
                            )
                            Row(verticalAlignment = Alignment.Vertical.CenterVertically) {
                                if (primaryTask.isImportant()) {
                                    Image(
                                        provider = ImageProvider(R.drawable.ic_widget_flag),
                                        contentDescription = "Important",
                                        modifier = GlanceModifier.size(14.dp),
                                        colorFilter = ColorFilter.tint(colors.error)
                                    )
                                    Spacer(modifier = GlanceModifier.width(4.dp))
                                }
                                Text(
                                    text = primaryTask.title,
                                    style = TextStyle(
                                        color = colors.onSurfaceVariant,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    maxLines = 1
                                )
                            }
                        }

                        Spacer(modifier = GlanceModifier.width(8.dp))
                        HeroCompletePill(primaryTask.occurrenceId)
                    }
                }

                remainingTasks.forEach { task ->
                    Spacer(modifier = GlanceModifier.height(4.dp))
                    SecondaryTaskRow(task, now, showPlanName = false)
                }

                Spacer(modifier = GlanceModifier.defaultWeight())
                Text(
                    text = "\"${state.personalityQuote}\"",
                    style = TextStyle(
                        color = colors.onSurfaceVariant,
                        fontSize = 11.sp,
                        fontStyle = FontStyle.Italic
                    ),
                    maxLines = 1
                )
            } else {
                Box(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .clickable(actionStartActivity<MainActivity>()),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.Horizontal.CenterHorizontally) {
                        Text(
                            text = "All caught up",
                            style = TextStyle(
                                color = colors.onSurface,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Spacer(modifier = GlanceModifier.height(4.dp))
                        Text(
                            text = "\"${state.personalityQuote}\"",
                            style = TextStyle(
                                color = colors.onSurfaceVariant,
                                fontSize = 12.sp,
                                fontStyle = FontStyle.Italic
                            ),
                            maxLines = 2
                        )
                    }
                }
            }
        }
    }

    /**
     * Large 4x3 / 4x4 expanded productivity layout with Plan progress, Personality,
     * and a scrollable list of all upcoming pending tasks.
     */
    @Composable
    private fun LargeWidgetLayout(state: WidgetUiState, now: Date) {
        val tasks = state.pendingTasks
        val colors = GlanceTheme.colors

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(colors.surface)
                .cornerRadius(22.dp)
                .padding(14.dp),
            verticalAlignment = Alignment.Vertical.Top
        ) {
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                verticalAlignment = Alignment.Vertical.CenterVertically
            ) {
                Column(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .clickable(actionStartActivity<MainActivity>())
                ) {
                    Text(
                        text = "Tsk.R Dashboard",
                        style = TextStyle(
                            color = colors.onSurface,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = if (state.overdueCount > 0) {
                            "${state.totalPendingCount} pending (${state.overdueCount} overdue)"
                        } else {
                            "${state.totalPendingCount} pending tasks"
                        },
                        style = TextStyle(
                            color = if (state.overdueCount > 0) colors.error else colors.onSurfaceVariant,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    )
                }

                AddPill(compact = false)
            }

            // Active Plan Progress Badge (combines steps + connected tasks, clean vector icon)
            if (state.hasActivePlan()) {
                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .background(colors.secondaryContainer)
                        .cornerRadius(12.dp)
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                        .clickable(actionStartActivity<MainActivity>()),
                    verticalAlignment = Alignment.Vertical.CenterVertically
                ) {
                    Image(
                        provider = ImageProvider(R.drawable.ic_widget_flag),
                        contentDescription = null,
                        modifier = GlanceModifier.size(14.dp),
                        colorFilter = ColorFilter.tint(colors.onSecondaryContainer)
                    )
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    Text(
                        text = state.activePlanName.orEmpty(),
                        style = TextStyle(
                            color = colors.onSecondaryContainer,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1,
                        modifier = GlanceModifier.defaultWeight()
                    )
                    Spacer(modifier = GlanceModifier.width(8.dp))
                    Text(
                        text = "${state.activePlanCompletedTasks}/${state.activePlanTotalTasks} (${state.getPlanProgressPercent()}%)",
                        style = TextStyle(
                            color = colors.onSecondaryContainer,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 1
                    )
                }
                Spacer(modifier = GlanceModifier.height(6.dp))
            }

            // Personality Quote Card
            Box(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .background(colors.surfaceVariant)
                    .cornerRadius(12.dp)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "\"${state.personalityQuote}\"",
                    style = TextStyle(
                        color = colors.onSurfaceVariant,
                        fontSize = 12.sp,
                        fontStyle = FontStyle.Italic,
                        fontWeight = FontWeight.Medium
                    ),
                    maxLines = 2
                )
            }
            Spacer(modifier = GlanceModifier.height(8.dp))

            if (tasks.isNotEmpty()) {
                val primaryTask = tasks[0]
                val remainingTasks = tasks.drop(1)
                val primaryScheduleColor = if (primaryTask.isOverdue) colors.error else colors.primary

                LazyColumn(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
                    item {
                        Column(
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp)
                        ) {
                            Column(
                                modifier = GlanceModifier
                                    .fillMaxWidth()
                                    .background(colors.surfaceVariant)
                                    .cornerRadius(14.dp)
                                    .padding(12.dp)
                            ) {
                                Row(
                                    modifier = GlanceModifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.Vertical.CenterVertically
                                ) {
                                    Column(
                                        modifier = GlanceModifier
                                            .defaultWeight()
                                            .clickable(
                                                actionStartActivity<MainActivity>(
                                                    actionParametersOf(
                                                        ReminderIdKey to primaryTask.reminderId,
                                                        OccurrenceIdKey to primaryTask.occurrenceId
                                                    )
                                                )
                                            )
                                    ) {
                                        Text(
                                            text = formatWidgetTaskSchedule(primaryTask, now),
                                            style = TextStyle(
                                                color = primaryScheduleColor,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            maxLines = 1
                                        )
                                        Spacer(modifier = GlanceModifier.height(2.dp))
                                        Row(verticalAlignment = Alignment.Vertical.CenterVertically) {
                                            if (primaryTask.isImportant()) {
                                                Image(
                                                    provider = ImageProvider(R.drawable.ic_widget_flag),
                                                    contentDescription = "Important",
                                                    modifier = GlanceModifier.size(15.dp),
                                                    colorFilter = ColorFilter.tint(colors.error)
                                                )
                                                Spacer(modifier = GlanceModifier.width(5.dp))
                                            }
                                            Text(
                                                text = primaryTask.title,
                                                style = TextStyle(
                                                    color = colors.onSurfaceVariant,
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                maxLines = 1
                                            )
                                        }
                                        if (!primaryTask.planName.isNullOrBlank()) {
                                            Spacer(modifier = GlanceModifier.height(2.dp))
                                            Text(
                                                text = primaryTask.planName,
                                                style = TextStyle(
                                                    color = colors.onSurfaceVariant,
                                                    fontSize = 11.sp
                                                ),
                                                maxLines = 1
                                            )
                                        }
                                    }

                                    Spacer(modifier = GlanceModifier.width(8.dp))
                                    HeroCompletePill(primaryTask.occurrenceId)
                                }
                            }
                        }
                    }

                    items(remainingTasks, itemId = { stableWidgetItemId(it.occurrenceId) }) { task ->
                        SecondaryTaskRow(task, now, showPlanName = true)
                    }

                    val hiddenCount = state.totalPendingCount - tasks.size
                    if (hiddenCount > 0) {
                        item {
                            Text(
                                text = "+$hiddenCount more in Tsk.R",
                                style = TextStyle(
                                    color = colors.primary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                modifier = GlanceModifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 6.dp)
                                    .clickable(actionStartActivity<MainActivity>())
                            )
                        }
                    }
                }
            } else {
                Box(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .clickable(actionStartActivity<MainActivity>()),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.Horizontal.CenterHorizontally) {
                        Text(
                            text = "All clear on your schedule",
                            style = TextStyle(
                                color = colors.onSurface,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Spacer(modifier = GlanceModifier.height(4.dp))
                        Text(
                            text = "No pending tasks right now.",
                            style = TextStyle(
                                color = colors.onSurfaceVariant,
                                fontSize = 13.sp
                            )
                        )
                    }
                }
            }
        }
    }
}

internal fun stableWidgetItemId(id: String): Long = try {
    val bytes = java.security.MessageDigest.getInstance("SHA-256").digest(id.toByteArray(Charsets.UTF_8))
    var value = 0L
    for (i in 0 until 8) {
        value = (value shl 8) or (bytes[i].toLong() and 0xFFL)
    }
    // Mask to nonnegative 63-bit range so Glance never rejects reserved negative IDs.
    value and Long.MAX_VALUE
} catch (_: Exception) {
    ((id.hashCode().toLong() shl 32) or (id.reversed().hashCode().toLong() and 0xFFFFFFFFL)) and Long.MAX_VALUE
}

class TskRWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TskRWidget()
}
