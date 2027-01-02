package com.brixavier.tskr.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.brixavier.tskr.R
import com.brixavier.tskr.bloc.ReminderEvent
import com.brixavier.tskr.model.ReminderUiItem
import com.brixavier.tskr.model.Plan
import com.brixavier.tskr.model.WorkPeriodStatus
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import com.brixavier.tskr.personality.ActionType
import com.brixavier.tskr.personality.PersonalityContext
import com.brixavier.tskr.personality.PersonalityEngine
import com.brixavier.tskr.personality.UrgencyLevel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReminderDetailScreen(
    item: ReminderUiItem,
    personalityEngine: PersonalityEngine,
    onEvent: (ReminderEvent) -> Unit,
    onEditTask: (String) -> Unit = {},
    schedulingControls: @Composable () -> Unit = {},
    activityControls: @Composable () -> Unit = {},
    skipControls: @Composable () -> Unit = {},
    onBack: () -> Unit,
    periodState: com.brixavier.tskr.model.WorkPeriodState? = null,
    periodSchedule: com.brixavier.tskr.model.WorkPeriodSchedule? = null,
    deliveryLimited: Boolean = false,
    plans: List<Plan> = emptyList()
) {
    BackHandler(onBack = onBack)

    val scrollState = rememberScrollState()
    var showDeleteConfirmation by remember { mutableStateOf(false) }
    var showPlanPicker by remember(item.occurrenceId) { mutableStateOf(false) }
    var expectedPlanId by remember(item.occurrenceId) { mutableStateOf<String?>(null) }

    val now = taskPresentationTime()
    val point = remember(item.date, item.time) { taskLocalDateTime(item.date, item.time) }
    val overdue = isLibraryTaskOverdue(item.isPending(), point, periodState, now)
    val action = when {
        item.isCompleted() -> ActionType.COMPLETION
        item.workPeriod == null && point == null -> ActionType.UNSCHEDULED_COMMITMENTS
        overdue -> ActionType.TASK_OVERDUE
        periodState?.status == WorkPeriodStatus.IN_PERIOD -> ActionType.TASK_PERIOD_IN_PROGRESS
        item.workPeriod == null && point?.atZone(now.zone)?.isAfter(now) == false -> ActionType.TASK_DUE
        else -> ActionType.TASK_APPROACHING
    }
    val workPeriodStage = remember(item.workPeriod, now) {
        val period = item.workPeriod ?: return@remember null
        val today = now.toLocalDate()
        val (startDay, endDay) = when (period) {
            is com.brixavier.tskr.model.WorkPeriod.DateOnly -> period.start to period.endInclusive
            is com.brixavier.tskr.model.WorkPeriod.Timed -> {
                val s = period.start.toLocalDate()
                val e = if (period.endExclusive.toLocalTime() == java.time.LocalTime.MIDNIGHT &&
                    period.endExclusive.toLocalDate().isAfter(s)
                ) period.endExclusive.toLocalDate().minusDays(1) else period.endExclusive.toLocalDate()
                s to e
            }
        }
        if (startDay == endDay) null else when {
            today <= startDay -> com.brixavier.tskr.personality.WorkPeriodStage.START
            today >= endDay -> com.brixavier.tskr.personality.WorkPeriodStage.FINAL_DAY
            else -> com.brixavier.tskr.personality.WorkPeriodStage.MID
        }
    }
    val companionMessage = remember(item.occurrenceId, action, item.priority, item.recurrenceType, workPeriodStage, personalityEngine) {
        personalityEngine.getMessage(PersonalityContext(
            actionType = action,
            urgency = if (item.isImportant()) UrgencyLevel.IMPORTANT else UrgencyLevel.NORMAL,
            isRecurring = item.isRecurring(),
            timeOfDayHour = now.hour,
            outstandingCommitments = if (action == ActionType.UNSCHEDULED_COMMITMENTS) 1 else 0,
            workPeriodStage = workPeriodStage
        )).text
    }

    if (showPlanPicker) {
        var destination by remember { mutableStateOf(expectedPlanId) }
        val available = plans.filter { it.isActive() || it.id == expectedPlanId }
        AlertDialog(
            onDismissRequest = { showPlanPicker = false },
            title = { Text("Change Plan") },
            text = {
                LazyColumn(Modifier.heightIn(max = 280.dp)) {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = destination == null, onClick = { destination = null })
                            TextButton(onClick = { destination = null }) { Text("No Plan") }
                        }
                    }
                    items(available, key = { it.id }) { plan ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = destination == plan.id, onClick = { destination = plan.id })
                            TextButton(onClick = { destination = plan.id }) { Text(plan.name) }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = destination != expectedPlanId && (destination == null || available.any { it.id == destination }),
                    onClick = {
                        onEvent(ReminderEvent.ChangeWorkPeriodPlan(item.occurrenceId, expectedPlanId, destination))
                        showPlanPicker = false
                    }
                ) { Text("Save Plan") }
            },
            dismissButton = { TextButton(onClick = { showPlanPicker = false }) { Text("Cancel") } }
        )
    }

    if (showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmation = false },
            title = {
                Text(
                    text = "Delete Task?",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = if (item.isRecurring()) {
                        "This will remove the task and its pending schedule. Completed historical occurrences will be preserved in your history."
                    } else {
                        "This will permanently remove this task and its pending reminder."
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirmation = false
                        onEvent(ReminderEvent.DeleteReminder(item.templateId ?: item.occurrenceId))
                        onBack()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Delete", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteConfirmation = false }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Task Details", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (item.workPeriod == null || item.isPending()) {
                        IconButton(onClick = { onEditTask(item.templateId ?: item.occurrenceId) }) {
                            Icon(Icons.Default.Edit, contentDescription =
                                if (item.workPeriod == null) "Edit Task" else "Edit Work Period")
                        }
                    }
                    IconButton(onClick = { showDeleteConfirmation = true }) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Delete Task",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 3.dp,
                shadowElevation = 8.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.55f).dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = TskRSpacing.ScreenMargin, vertical = 12.dp)
                ) {
                    if (item.isPending()) {
                        val useStackedFooter = LocalDensity.current.fontScale >= 1.3f ||
                            LocalConfiguration.current.screenWidthDp < 360
                        if (useStackedFooter) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    activityControls()
                                }
                                TskRPrimaryButton(
                                    text = "Complete Task",
                                    leadingIcon = Icons.Default.Check,
                                    onClick = {
                                        onEvent(ReminderEvent.ToggleReminder(item.occurrenceId, false))
                                        onBack()
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    activityControls()
                                }
                                TskRPrimaryButton(
                                    text = "Complete Task",
                                    leadingIcon = Icons.Default.Check,
                                    onClick = {
                                        onEvent(ReminderEvent.ToggleReminder(item.occurrenceId, false))
                                        onBack()
                                    },
                                    modifier = Modifier.weight(1.3f)
                                )
                            }
                        }
                        skipControls()
                    } else {
                        TskRSecondaryButton(
                            text = "Restore Task",
                            leadingIcon = Icons.Default.Restore,
                            onClick = {
                                onEvent(ReminderEvent.ToggleReminder(item.occurrenceId, true))
                                onBack()
                            },
                            height = TskRSpacing.PrimaryButtonHeight,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = TskRSpacing.ScreenMargin)
                .verticalScroll(scrollState)
                .padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = item.title,
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TaskPriorityLabel(item.isImportant())
                if (item.isCompleted()) {
                    TaskMetadataLine(Icons.Default.CheckCircle, stringResource(R.string.task_completed))
                }
                if (item.isRecurring()) {
                    TaskMetadataLine(Icons.Default.Repeat, item.getRecurrenceCleanName())
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val period = item.workPeriod
                    if (period != null) {
                        TaskMetadataLine(Icons.Default.DateRange, stringResource(R.string.task_work_period), overdue)
                        WorkPeriodDetails(periodState, period, periodSchedule)
                        if (deliveryLimited && item.isPending()) {
                            Text("Android may delay or suppress reminder notifications.",
                                style = MaterialTheme.typography.bodySmall)
                        }
                        if (item.isPending()) schedulingControls()
                    } else {
                        val label = taskScheduleLabel(point, null, now, item.isCompleted(), overdue)
                        BoxWithConstraints(Modifier.fillMaxWidth()) {
                            if (item.isPending() && item.date == null && item.time == null &&
                                maxWidth >= 286.dp * LocalDensity.current.fontScale
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Box(Modifier.weight(1f)) { TaskScheduleLine(label, overdue) }
                                    schedulingControls()
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    TaskScheduleLine(label, overdue)
                                    if (item.isPending()) schedulingControls()
                                }
                            }
                        }
                    }
                }
            }

            // Connected Plan Card
            if (item.workPeriod != null && item.isPending() && (plans.any { it.isActive() } || item.planId != null)) {
                TextButton(onClick = {
                    expectedPlanId = item.planId
                    showPlanPicker = true
                }) {
                    Text(if (item.planId == null) "Assign to Plan" else "Change Plan")
                }
            }
            if (!item.planName.isNullOrBlank()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Flag,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(text = "Connected Plan", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(text = item.planName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }

            // Checklist / Steps Breakdown
            if (item.subTasksRaw.isNotBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Checklist,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Steps / Task Breakdown",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    val steps = item.subTasksRaw.split("|")
                    steps.forEachIndexed { index, step ->
                        val trimmed = step.trim()
                        val isCompleted = trimmed.startsWith("[x] ")
                        val text = if (isCompleted) trimmed.substring(4) else if (trimmed.startsWith("[ ] ")) trimmed.substring(4) else trimmed

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Checkbox(
                                checked = isCompleted,
                                onCheckedChange = { checked ->
                                    onEvent(ReminderEvent.ToggleChecklistItem(item.occurrenceId, index, checked))
                                }
                            )
                            Text(
                                text = text,
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (isCompleted) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f) else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Notes Section
            if (item.notes.isNotBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Description,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(text = "Notes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f)
                        )
                    ) {
                        Text(
                            text = item.notes,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }

            // Custom Mission Quote
            if (item.motivation.isNotBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(text = "Custom Motivation", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Default.FormatQuote, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = item.motivation,
                                style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Row(
                    Modifier.padding(12.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.AutoAwesome, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.secondary)
                    Text(companionMessage, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
