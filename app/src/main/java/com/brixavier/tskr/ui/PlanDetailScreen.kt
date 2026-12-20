package com.brixavier.tskr.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import com.brixavier.tskr.bloc.ReminderEvent
import com.brixavier.tskr.bloc.ReminderState
import com.brixavier.tskr.model.Plan
import com.brixavier.tskr.model.PlanColor
import com.brixavier.tskr.model.planConnectedTasks
import androidx.compose.ui.graphics.luminance
import com.brixavier.tskr.model.Reminder
import com.brixavier.tskr.model.document.DocumentBlock
import com.brixavier.tskr.model.document.PlanDocument
import com.brixavier.tskr.model.document.PlanDocumentEditor
import com.brixavier.tskr.model.document.PlanDocumentSerializer
import com.brixavier.tskr.model.document.TextRun
import com.brixavier.tskr.personality.PersonalityEngine
import com.brixavier.tskr.ui.TskRPlanIcons
import com.brixavier.tskr.ui.PlanColorResolver
import com.brixavier.tskr.ui.richeditor.RichEditorContent
import com.brixavier.tskr.ui.richeditor.RichEditorToolbar
import com.brixavier.tskr.ui.richeditor.calculatePinnedToolbarOffsetPx
import com.brixavier.tskr.ui.richeditor.rememberRichEditorController
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import com.brixavier.tskr.ui.theme.TskRMotion

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanDetailScreen(
    planId: String,
    state: ReminderState,
    onEvent: (ReminderEvent) -> Unit,
    onEditPlan: (Plan) -> Unit,
    onCreateTaskForPlan: (String) -> Unit,
    onReminderClick: (Reminder) -> Unit = {},
    onOpenOccurrence: ((String) -> Unit)? = null,
    personalityEngine: PersonalityEngine? = null,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val scrollState = rememberScrollState()
    val plan = state.plans.find { it.id == planId }
    val associatedTasks = remember(planId, state.reminders, state.uiItems, state.workPeriods) {
        planConnectedTasks(planId, state.reminders, state.uiItems, state.workPeriods)
    }
    val totalConnectedTasks = associatedTasks.size
    val completedConnectedTasks = associatedTasks.count { it.completed }
    val connectedTaskProgressRatio = if (totalConnectedTasks > 0) completedConnectedTasks.toFloat() / totalConnectedTasks.toFloat() else 0f

    val sections = remember(planId, state.noteSections) {
        state.noteSections.filter { it.planId == planId }.sortedBy { it.sortOrder }
    }

    val steps = remember(planId, state.planSteps) {
        state.planSteps.filter { it.planId == planId }.sortedBy { it.sortOrder }
    }
    val completedStepCount = remember(steps) { steps.count { it.isCompleted } }
    var newStepText by remember { mutableStateOf("") }

    var isStepsExpanded by rememberSaveable(planId) { mutableStateOf(steps.isNotEmpty()) }
    var isTasksExpanded by rememberSaveable(planId) { mutableStateOf(associatedTasks.isNotEmpty()) }

    // Bootstrap default "Notes" section for newly created or empty plans
    LaunchedEffect(planId, sections.isEmpty()) {
        if (plan != null && sections.isEmpty()) {
            onEvent(ReminderEvent.AddNoteSection(planId = planId, title = "Notes", content = ""))
        }
    }

    var selectedSectionId by remember { mutableStateOf("") }
    var prevSectionIds by remember { mutableStateOf(emptySet<String>()) }

    LaunchedEffect(sections) {
        val currentIds = sections.map { it.id }.toSet()
        val newIds = currentIds - prevSectionIds
        if (prevSectionIds.isNotEmpty() && newIds.isNotEmpty()) {
            selectedSectionId = newIds.first()
        } else if (selectedSectionId.isEmpty() || sections.none { it.id == selectedSectionId }) {
            selectedSectionId = sections.firstOrNull()?.id ?: ""
        }
        prevSectionIds = currentIds
    }

    val activeSection = remember(sections, selectedSectionId) {
        sections.find { it.id == selectedSectionId } ?: sections.firstOrNull()
    }

    val parsedDoc = remember(activeSection?.id, activeSection?.content) {
        PlanNoteEditorAdapter.loadDocument(activeSection)
    }

    var showAddSectionDialog by remember { mutableStateOf(false) }
    var showRenameSectionDialog by remember { mutableStateOf(false) }
    var showDeleteSectionDialog by remember { mutableStateOf(false) }
    var showDeletePlanDialog by remember { mutableStateOf(false) }
    var showCompletePlanDialog by remember { mutableStateOf(false) }
    var showReopenPlanDialog by remember { mutableStateOf(false) }
    var pendingCompletionNavBack by remember { mutableStateOf(false) }

    var newSectionTitle by remember { mutableStateOf("") }
    var renameSectionTitle by remember { mutableStateOf("") }
    var flushEditorCallback by remember { mutableStateOf<(() -> Unit)?>(null) }

    val isProcessingPlanLifecycle = plan != null && plan.id in state.processingPlanIds
    val unfinishedStepsCount = remember(steps) { steps.count { !it.isCompleted } }
    val incompleteTasksCount = totalConnectedTasks - completedConnectedTasks

    LaunchedEffect(plan?.status, state.errorMessage, pendingCompletionNavBack) {
        if (pendingCompletionNavBack) {
            if (plan?.isCompleted() == true) {
                pendingCompletionNavBack = false
                onBack()
            } else if (state.errorMessage != null) {
                pendingCompletionNavBack = false
            }
        }
    }

    if (plan == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Plan not found")
        }
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Plan Details", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { onEditPlan(plan) }) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit Plan")
                    }
                    IconButton(onClick = { showDeletePlanDialog = true }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete Plan", tint = MaterialTheme.colorScheme.error)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        val density = LocalDensity.current
        var boxTopInRoot by remember { mutableFloatStateOf(0f) }
        var toolbarSlotYInContent by remember { mutableIntStateOf(Int.MAX_VALUE) }
        var toolbarHeightPx by remember { mutableIntStateOf(0) }
        val toolbarHeightDp = if (toolbarHeightPx > 0) with(density) { toolbarHeightPx.toDp() } else 56.dp
        val isToolbarPinned by remember {
            derivedStateOf {
                toolbarSlotYInContent != Int.MAX_VALUE && scrollState.value > toolbarSlotYInContent
            }
        }

        val editorController = if (activeSection != null) {
            key(activeSection.id) {
                rememberRichEditorController(
                    sectionId = activeSection.id,
                    document = parsedDoc,
                    isPendingSave = activeSection.id in state.pendingNoteSectionIds,
                    onDocumentChanged = { newDoc ->
                        val serialized = PlanDocumentSerializer.serialize(newDoc)
                        val isUncommitted = activeSection.id in state.pendingNoteSectionIds
                        if (isUncommitted || activeSection.content != serialized) {
                            onEvent(ReminderEvent.UpdateNoteSection(activeSection.copy(content = serialized)))
                        }
                    },
                    onDocumentChangedWithResult = { newDoc, onResult ->
                        val serialized = PlanDocumentSerializer.serialize(newDoc)
                        val isUncommitted = activeSection.id in state.pendingNoteSectionIds
                        if (isUncommitted || activeSection.content != serialized) {
                            onEvent(
                                ReminderEvent.UpdateNoteSection(
                                    section = activeSection.copy(content = serialized),
                                    onResult = onResult
                                )
                            )
                        } else {
                            onResult(true)
                        }
                    }
                )
            }
        } else {
            null
        }

        val flushActiveEditor = {
            if (activeSection != null && editorController != null) {
                editorController.flushPendingChangesWithTracking { newDoc, onResult ->
                    val serialized = PlanDocumentSerializer.serialize(newDoc)
                    val isUncommitted = activeSection.id in state.pendingNoteSectionIds
                    if (isUncommitted || activeSection.content != serialized) {
                        onEvent(
                            ReminderEvent.UpdateNoteSection(
                                section = activeSection.copy(content = serialized),
                                onResult = onResult
                            )
                        )
                    } else {
                        onResult(true)
                    }
                }
            }
        }

        SideEffect {
            flushEditorCallback = flushActiveEditor
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .imePadding()
                .clipToBounds()
                .onGloballyPositioned { coords ->
                    boxTopInRoot = coords.positionInRoot().y
                }
        ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .testTag("plan_detail_scroll")
                .verticalScroll(scrollState)
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(plan.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            val locale = LocalConfiguration.current.locales[0]
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    TskRPlanIcons.getIcon(plan.getPlanCategory()), null,
                    tint = PlanColorResolver.resolve(plan.resolveEffectiveColor(), isSystemInDarkTheme()),
                    modifier = Modifier.size(20.dp)
                )
                val category = plan.getPlanCategory().displayName
                val deadline = plan.deadline?.takeIf { it.isNotBlank() }?.let { formatPlanDeadline(it, locale) }
                Text(if (deadline == null) category else "$category · Due $deadline",
                    style = MaterialTheme.typography.bodyMedium)
            }
            if (plan.description.isNotBlank()) {
                Text(
                    text = plan.description,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f)
                )
            }

            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    PlanProgressMeasure("Plan steps", completedStepCount, steps.size, "No steps yet")
                    PlanProgressMeasure("Connected tasks", completedConnectedTasks, totalConnectedTasks, "No connected tasks yet")
                }
            }
            val personalityAction = when {
                plan.isCompleted() -> com.brixavier.tskr.personality.ActionType.PLAN_COMPLETED
                completedConnectedTasks > 0 -> com.brixavier.tskr.personality.ActionType.PLAN_PROGRESS_MILESTONE
                totalConnectedTasks == 0 -> com.brixavier.tskr.personality.ActionType.PLAN_NO_TASKS
                else -> null
            }
            val message = remember(personalityEngine, planId, personalityAction, completedConnectedTasks, totalConnectedTasks) {
                personalityAction?.let {
                    personalityEngine?.getMessage(com.brixavier.tskr.personality.PersonalityContext(
                        actionType = it,
                        planProgressRatio = connectedTaskProgressRatio,
                        planCompletedTasks = completedConnectedTasks,
                        planTotalTasks = totalConnectedTasks
                    ))?.text
                }
            }
            if (!message.isNullOrBlank()) Text(message, style = MaterialTheme.typography.bodySmall)

            // Plan Lifecycle Status & Action Area (always near top, accessible without scrolling notes)
            if (plan.isCompleted()) {
                val formattedCompletionDate = remember(plan.completedAtMs) {
                    formatPlanCompletionDate(plan.completedAtMs)
                }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Completed",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Completed Plan",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                if (formattedCompletionDate != null) {
                                    Text(
                                        text = "Completed on $formattedCompletionDate",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                                    )
                                }
                            }
                        }

                        FilledTonalButton(
                            onClick = { showReopenPlanDialog = true },
                            enabled = !isProcessingPlanLifecycle,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Default.Replay,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Reopen Plan",
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Start,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalButton(
                        onClick = { showCompletePlanDialog = true },
                        enabled = !isProcessingPlanLifecycle,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircleOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Complete Plan",
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Plan Goal / Overview Header Snippet
            // Collapsible Connected Tasks Section
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f)
                )
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { isTasksExpanded = !isTasksExpanded },
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Flag,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Connected Tasks",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = if (totalConnectedTasks == 0) "No tasks yet" else "$completedConnectedTasks of $totalConnectedTasks completed",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Icon(
                            imageVector = if (isTasksExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = "Toggle Tasks",
                            tint = MaterialTheme.colorScheme.outline
                        )
                    }

                        TextButton(
                            onClick = { onCreateTaskForPlan(plan.id) },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = MaterialTheme.colorScheme.tertiary
                            ),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add Connected Task", fontWeight = FontWeight.SemiBold)
                        }
                    if (isTasksExpanded) {
                        if (totalConnectedTasks > 0) {
                            val animatedConnectedTaskProgress by animateFloatAsState(
                                targetValue = connectedTaskProgressRatio,
                                animationSpec = tween(durationMillis = TskRMotion.DURATION_STANDARD, easing = TskRMotion.EasingStandard),
                                label = "ConnectedTaskProgressAnimation"
                            )
                            LinearProgressIndicator(
                                progress = { animatedConnectedTaskProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                                strokeCap = StrokeCap.Round
                            )
                        }

                        if (associatedTasks.isEmpty()) {
                            Text(
                                text = "No tasks assigned to this plan yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        } else {
                            val accent = PlanColorResolver.resolve(PlanColor.fromString(plan.color),
                                MaterialTheme.colorScheme.surface.luminance() < 0.5f)
                            associatedTasks.forEach { task ->
                                key(task.template.id) {
                                    val reminder = task.template
                                    val exactPeriod = task.occurrence?.takeIf { task.workPeriod != null }
                                    ReminderCard(
                                        reminder = if (exactPeriod == null) reminder else reminder.copy(
                                            isActive = !task.completed, subTasksRaw = exactPeriod.subTasksRaw
                                        ),
                                        workPeriod = task.workPeriod,
                                        showPlanTaskStatus = true,
                                        workPeriodPlanAccent = accent.takeIf { exactPeriod != null },
                                        onClick = {
                                            val exact = task.occurrence?.occurrenceId
                                            if (exact != null && onOpenOccurrence != null) onOpenOccurrence(exact)
                                            else onReminderClick(reminder)
                                        },
                                        onToggle = { isActive ->
                                            onEvent(ReminderEvent.ToggleReminder(exactPeriod?.occurrenceId ?: reminder.id, isActive))
                                        },
                                        onDelete = { onEvent(ReminderEvent.DeleteReminder(reminder.id)) }
                                    )
                                }
                            }
                        }

                    }
                }
            }

            // Collapsible Plan Steps Checklist Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f)
                )
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { isStepsExpanded = !isStepsExpanded },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Checklist,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Plan Steps",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (steps.isEmpty()) "0 steps" else "$completedStepCount of ${steps.size} completed",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.tertiary,
                                fontWeight = FontWeight.Bold
                            )
                            Icon(
                                imageVector = if (isStepsExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = "Toggle Steps",
                                tint = MaterialTheme.colorScheme.outline
                            )
                        }
                    }

                    if (isStepsExpanded) {
                        if (steps.isNotEmpty()) {
                            val targetStepProgress = completedStepCount.toFloat() / steps.size.toFloat()
                            val animatedStepProgress by animateFloatAsState(
                                targetValue = targetStepProgress,
                                animationSpec = tween(durationMillis = TskRMotion.DURATION_STANDARD, easing = TskRMotion.EasingStandard),
                                label = "PlanStepProgressAnimation"
                            )
                            LinearProgressIndicator(
                                progress = { animatedStepProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp),
                                color = MaterialTheme.colorScheme.tertiary,
                                trackColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.4f),
                                strokeCap = StrokeCap.Round
                            )
                        }

                        steps.forEach { step ->
                            key(step.id) {
                                val stepCompleted = step.isCompleted
                                val animatedStepAlpha by animateFloatAsState(
                                    targetValue = if (stepCompleted) 0.6f else 1.0f,
                                    animationSpec = tween(durationMillis = TskRMotion.DURATION_MICRO, easing = TskRMotion.EasingStandard),
                                    label = "PlanStepAlphaAnimation"
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .graphicsLayer { alpha = animatedStepAlpha },
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Checkbox(
                                        checked = step.isCompleted,
                                        onCheckedChange = { checked ->
                                            onEvent(ReminderEvent.UpdatePlanStep(step.copy(isCompleted = checked)))
                                        }
                                    )
                                    Text(
                                        text = step.text,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            textDecoration = if (step.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                                        ),
                                        color = if (step.isCompleted) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f) else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = { onEvent(ReminderEvent.DeletePlanStep(step)) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Remove step",
                                            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.7f),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Add Step Input Field
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = newStepText,
                                onValueChange = { newStepText = it },
                                placeholder = { Text("Add a lightweight plan step...") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        if (newStepText.isNotBlank()) {
                                            onEvent(ReminderEvent.AddPlanStep(planId = plan.id, text = newStepText.trim()))
                                            newStepText = ""
                                        }
                                    }
                                ),
                                shape = RoundedCornerShape(12.dp)
                            )
                            IconButton(
                                onClick = {
                                    if (newStepText.isNotBlank()) {
                                        onEvent(ReminderEvent.AddPlanStep(planId = plan.id, text = newStepText.trim()))
                                        newStepText = ""
                                    }
                                },
                                enabled = newStepText.isNotBlank()
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Add step",
                                    tint = if (newStepText.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                )
                            }
                        }
                    }
                }
            }

            // Notes & Document Workspace
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Notes & Document Workspace",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    if (activeSection != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(
                                onClick = {
                                    renameSectionTitle = activeSection.title
                                    showRenameSectionDialog = true
                                },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "Rename Section", modifier = Modifier.size(16.dp))
                            }
                            if (sections.size > 1) {
                                IconButton(
                                    onClick = { showDeleteSectionDialog = true },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete Section", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(sections, key = { it.id }) { sec ->
                        val isSelected = activeSection?.id == sec.id
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                selectedSectionId = sec.id
                            },
                            label = { Text(sec.title, fontWeight = FontWeight.Bold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }

                    item {
                        IconButton(
                            onClick = {
                                newSectionTitle = ""
                                showAddSectionDialog = true
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add Section", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            }

            // Rich Text Editor
            if (activeSection != null && editorController != null) {
                key(activeSection.id) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 150.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(8.dp)
                                .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(8.dp))
                                .padding(8.dp)
                        ) {
                            // Inline placeholder slot matching the single pinned toolbar overlay
                            Spacer(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(toolbarHeightDp)
                                    .onGloballyPositioned { coords ->
                                        val yInBox = coords.positionInRoot().y - boxTopInRoot
                                        toolbarSlotYInContent = (yInBox + scrollState.value).roundToInt()
                                    }
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            RichEditorContent(
                                controller = editorController,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(4.dp)
                            )
                        }
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
        }

        // Single persistent rich-text formatting toolbar overlay
        if (editorController != null && toolbarSlotYInContent != Int.MAX_VALUE) {
            SideEffect {
            flushEditorCallback = flushActiveEditor
        }

        Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .zIndex(2f)
                    .offset {
                        val yOffset = calculatePinnedToolbarOffsetPx(
                            slotYInContentPx = toolbarSlotYInContent,
                            scrollOffsetPx = scrollState.value
                        )
                        IntOffset(0, yOffset)
                    }
                    .padding(horizontal = if (isToolbarPinned) 12.dp else 40.dp)
                    .onSizeChanged { size ->
                        if (size.height > 0) {
                            toolbarHeightPx = size.height
                        }
                    }
            ) {
                RichEditorToolbar(
                    state = editorController.richTextState,
                    canUndo = editorController.canUndo,
                    canRedo = editorController.canRedo,
                    onUndo = { editorController.undo() },
                    onRedo = { editorController.redo() },
                    isPinned = isToolbarPinned,
                    onRequestEditorFocus = {
                        try {
                            editorController.focusRequester.requestFocus()
                        } catch (_: Exception) {
                            // Ignore if editor is not attached
                        }
                    }
                )
            }
        }
        }
    }

    // Add Section Dialog
    if (showAddSectionDialog) {
        AlertDialog(
            onDismissRequest = { showAddSectionDialog = false },
            title = { Text("Add Note Section") },
            text = {
                OutlinedTextField(
                    value = newSectionTitle,
                    onValueChange = { newSectionTitle = it },
                    label = { Text("Section Title") },
                    placeholder = { Text("e.g. Discussion, Decisions, Ideas") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newSectionTitle.isNotBlank()) {
                            onEvent(ReminderEvent.AddNoteSection(planId = plan.id, title = newSectionTitle.trim()))
                            newSectionTitle = ""
                            showAddSectionDialog = false
                        }
                    },
                    enabled = newSectionTitle.isNotBlank()
                ) {
                    Text("Add")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddSectionDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Rename Section Dialog
    if (showRenameSectionDialog && activeSection != null) {
        AlertDialog(
            onDismissRequest = { showRenameSectionDialog = false },
            title = { Text("Rename Section") },
            text = {
                OutlinedTextField(
                    value = renameSectionTitle,
                    onValueChange = { renameSectionTitle = it },
                    label = { Text("Section Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (renameSectionTitle.isNotBlank()) {
                            onEvent(ReminderEvent.UpdateNoteSection(activeSection.copy(title = renameSectionTitle.trim())))
                            showRenameSectionDialog = false
                        }
                    },
                    enabled = renameSectionTitle.isNotBlank()
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameSectionDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Delete Section Dialog
    if (showDeleteSectionDialog && activeSection != null) {
        AlertDialog(
            onDismissRequest = { showDeleteSectionDialog = false },
            title = { Text("Delete Section?") },
            text = { Text("Are you sure you want to delete section \"${activeSection.title}\"? Notes in this section will be removed.") },
            confirmButton = {
                TextButton(onClick = {
                    onEvent(ReminderEvent.DeleteNoteSection(activeSection))
                    showDeleteSectionDialog = false
                }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteSectionDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Complete Plan Confirmation Dialog
    if (showCompletePlanDialog) {
        val incompleteWarning = remember(unfinishedStepsCount, incompleteTasksCount) {
            buildIncompletePlanWarning(unfinishedStepsCount, incompleteTasksCount)
        }
        AlertDialog(
            onDismissRequest = { showCompletePlanDialog = false },
            title = { Text("Complete this plan?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "This plan will be moved to Completed Plans. Your notes, documents, steps, and connected tasks will be preserved. You can reopen the plan at any time.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (incompleteWarning != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = incompleteWarning,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (!isProcessingPlanLifecycle) {
                            flushEditorCallback?.invoke()
                            showCompletePlanDialog = false
                            pendingCompletionNavBack = true
                            onEvent(ReminderEvent.CompletePlan(plan.id))
                        }
                    },
                    enabled = !isProcessingPlanLifecycle
                ) {
                    Text("Complete Plan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCompletePlanDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Reopen Plan Confirmation Dialog
    if (showReopenPlanDialog) {
        AlertDialog(
            onDismissRequest = { showReopenPlanDialog = false },
            title = { Text("Reopen this plan?") },
            text = {
                Text(
                    text = "This plan will return to your active plans. Its existing steps, tasks, notes, and documents will remain unchanged.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (!isProcessingPlanLifecycle) {
                            flushEditorCallback?.invoke()
                            showReopenPlanDialog = false
                            onEvent(ReminderEvent.ReopenPlan(plan.id))
                        }
                    },
                    enabled = !isProcessingPlanLifecycle
                ) {
                    Text("Reopen Plan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showReopenPlanDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Delete Plan Dialog
    if (showDeletePlanDialog) {
        AlertDialog(
            onDismissRequest = { showDeletePlanDialog = false },
            title = { Text("Delete Plan?") },
            text = { Text("Deleting this plan will remove its notes and detach its tasks, but your tasks will not be deleted.") },
            confirmButton = {
                TextButton(onClick = {
                    onEvent(ReminderEvent.DeletePlan(plan.id))
                    showDeletePlanDialog = false
                    onBack()
                }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeletePlanDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

internal fun formatPlanCompletionDate(completedAtMs: Long?): String? {
    if (completedAtMs == null || completedAtMs <= 0L) return null
    val formatter = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
    return formatter.format(Date(completedAtMs))
}

internal fun buildIncompletePlanWarning(unfinishedSteps: Int, incompleteTasks: Int): String? {
    if (unfinishedSteps <= 0 && incompleteTasks <= 0) return null
    val stepsPart = if (unfinishedSteps > 0) {
        "$unfinishedSteps unfinished ${if (unfinishedSteps == 1) "step" else "steps"}"
    } else null
    val tasksPart = if (incompleteTasks > 0) {
        "$incompleteTasks incomplete connected ${if (incompleteTasks == 1) "task" else "tasks"}"
    } else null

    val combined = listOfNotNull(stepsPart, tasksPart).joinToString(" and ")
    return "This plan contains $combined. Completing the plan will not automatically complete them."
}
