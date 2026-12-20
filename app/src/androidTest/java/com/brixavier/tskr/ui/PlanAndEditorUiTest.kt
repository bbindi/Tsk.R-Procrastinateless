package com.brixavier.tskr.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import com.brixavier.tskr.model.document.TextRun
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.brixavier.tskr.bloc.ReminderEvent
import com.brixavier.tskr.bloc.ReminderState
import com.brixavier.tskr.model.Plan
import com.brixavier.tskr.model.PlanNoteSection
import com.brixavier.tskr.model.PlanStep
import com.brixavier.tskr.model.Reminder
import com.brixavier.tskr.model.document.DocumentBlock
import com.brixavier.tskr.model.document.PlanDocument
import com.brixavier.tskr.model.document.PlanDocumentSerializer
import com.brixavier.tskr.personality.PersonalityEngine
import com.brixavier.tskr.ui.theme.ReminderAppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlanAndEditorUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun planCompletionDialog_displaysIncompleteWarningAndHandlesCancelAndConfirm() {
        val plan = Plan(id = "p-wed", name = "Test Wedding Plan", description = "Venue and guests")
        val steps = listOf(
            PlanStep(id = "s1", planId = plan.id, text = "Book venue", isCompleted = false, sortOrder = 0),
            PlanStep(id = "s2", planId = plan.id, text = "Order cake", isCompleted = false, sortOrder = 1)
        )
        val tasks = listOf(
            Reminder(id = "r1", title = "Pay deposit", date = "2026-12-20", time = "10:00", isActive = true, planId = plan.id)
        )
        val note = PlanNoteSection(id = "n1", planId = plan.id, title = "Notes", content = "Wedding details")
        var uiState by mutableStateOf(
            ReminderState(
                plans = listOf(plan),
                planSteps = steps,
                reminders = tasks,
                noteSections = listOf(note)
            )
        )
        val dispatchedEvents = mutableListOf<ReminderEvent>()
        var navigatedBack = false

        composeRule.setContent {
            ReminderAppTheme {
                PlanDetailScreen(
                    planId = plan.id,
                    state = uiState,
                    onEvent = { event ->
                        dispatchedEvents.add(event)
                        if (event is ReminderEvent.CompletePlan) {
                            uiState = uiState.copy(
                                plans = uiState.plans.map {
                                    if (it.id == event.planId) it.copy(status = Plan.STATUS_COMPLETED, completedAtMs = 1765000000000L) else it
                                }
                            )
                        }
                    },
                    onEditPlan = {},
                    onCreateTaskForPlan = {},
                    onBack = { navigatedBack = true }
                )
            }
        }

        // Complete Plan button is immediately visible without scrolling
        composeRule.onNodeWithText("Complete Plan").assertIsDisplayed().performClick()

        // Confirmation dialog + incomplete warning
        composeRule.onNodeWithText("Complete this plan?").assertIsDisplayed()
        composeRule.onNodeWithText(
            "This plan contains 2 unfinished steps and 1 incomplete connected task. Completing the plan will not automatically complete them."
        ).assertIsDisplayed()

        // Cancel makes no changes
        composeRule.onNodeWithText("Cancel").performClick()
        assertTrue(dispatchedEvents.none { it is ReminderEvent.CompletePlan })

        // Confirm completes the plan and navigates back after state updates
        composeRule.onNodeWithText("Complete Plan").performClick()
        composeRule.onNodeWithText("Complete this plan?").assertIsDisplayed()
        composeRule.onNodeWithText("Complete Plan", useUnmergedTree = true)
        composeRule.onAllNodes(androidx.compose.ui.test.hasText("Complete Plan"))[1].performClick()

        composeRule.waitForIdle()
        assertTrue(dispatchedEvents.any { it is ReminderEvent.CompletePlan && it.planId == plan.id })
        assertTrue(navigatedBack)
    }

    @Test
    fun planMetadataDraftProtectsChangesAndLetsAnUnchangedDraftClose() {
        var shown by mutableStateOf(true)
        var saves = 0
        composeRule.setContent {
            ReminderAppTheme {
                if (shown) {
                    AddPlanBottomSheet(
                        onDismiss = { shown = false },
                        onSave = { _, _, _, _, _, _, _, _ -> saves++; shown = false }
                    )
                }
            }
        }

        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.onNodeWithText("Discard unsaved changes?").assertDoesNotExist()
        composeRule.runOnIdle { shown = true }
        val field = hasSetTextAction() and hasText("What are you trying to accomplish?")
        composeRule.onNode(field).performTextReplacement("Workshop preparation")
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.onNodeWithText("Discard unsaved changes?").assertIsDisplayed()
        composeRule.onNodeWithText("Keep editing").performClick()
        composeRule.onNodeWithText("Workshop preparation").assertExists()
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.onNodeWithText("Discard").performClick()
        composeRule.runOnIdle {
            assertEquals(0, saves)
            shown = true
        }

        composeRule.onNode(field).performTextReplacement("Workshop schedule")
        composeRule.onNodeWithText("Create Plan").performClick()
        composeRule.onNodeWithText("Discard unsaved changes?").assertDoesNotExist()
        composeRule.runOnIdle { assertEquals(1, saves) }
    }

    @Test
    fun plansPage_switchesBetweenActiveAndCompletedFiltersAndShowsEmptyStates() {
        val activePlan = Plan(id = "p-act", name = "Active Goal")
        val completedPlan = Plan(
            id = "p-done",
            name = "Finished Wedding",
            status = Plan.STATUS_COMPLETED,
            completedAtMs = 1765000000000L
        )
        var selectedFilter by mutableStateOf(PlanFilter.ACTIVE)
        var uiState by mutableStateOf(ReminderState(plans = listOf(activePlan, completedPlan)))

        composeRule.setContent {
            ReminderAppTheme {
                PlansPage(
                    state = uiState,
                    personalityEngine = PersonalityEngine(),
                    selectedFilter = selectedFilter,
                    onFilterSelected = { selectedFilter = it },
                    onEvent = {},
                    onPlanClick = {},
                    onCreatePlanClick = {},
                    onEditPlanClick = {},
                    onOpenSettings = {}
                )
            }
        }

        // Default Active filter shows only active plan
        composeRule.onNodeWithText("Active (1)").assertIsDisplayed()
        composeRule.onNodeWithText("Completed (1)").assertIsDisplayed()
        composeRule.onNodeWithText("Active Goal").assertIsDisplayed()

        // Switch to Completed filter
        composeRule.onNodeWithText("Completed (1)").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Finished Wedding").assertIsDisplayed()
        composeRule.onNodeWithText("Completed").assertIsDisplayed()

        // Empty state for Completed filter
        uiState = ReminderState(plans = emptyList())
        composeRule.waitForIdle()
        composeRule.onNodeWithText("No completed plans yet").assertIsDisplayed()
        composeRule.onNodeWithText("Plans you complete will appear here.").assertIsDisplayed()

        // Empty state for Active filter
        composeRule.onNodeWithText("Active (0)").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("No active plans").assertIsDisplayed()
        composeRule.onNodeWithText("Create a plan to start working toward your next goal.").assertIsDisplayed()
    }

    @Test
    fun completedPlanDetail_showsReopenActionAndConfirmsReactivation() {
        val completedPlan = Plan(
            id = "p-reopen",
            name = "Past Wedding",
            status = Plan.STATUS_COMPLETED,
            completedAtMs = 1765000000000L
        )
        val note = PlanNoteSection(id = "n1", planId = completedPlan.id, title = "Notes", content = "Saved memories")
        var uiState by mutableStateOf(ReminderState(plans = listOf(completedPlan), noteSections = listOf(note)))
        val events = mutableListOf<ReminderEvent>()

        composeRule.setContent {
            ReminderAppTheme {
                PlanDetailScreen(
                    planId = completedPlan.id,
                    state = uiState,
                    onEvent = { ev ->
                        events.add(ev)
                        if (ev is ReminderEvent.ReopenPlan) {
                            uiState = uiState.copy(
                                plans = uiState.plans.map {
                                    if (it.id == ev.planId) it.copy(status = Plan.STATUS_ACTIVE, completedAtMs = null) else it
                                }
                            )
                        }
                    },
                    onEditPlan = {},
                    onCreateTaskForPlan = {},
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithText("Completed Plan").assertIsDisplayed()
        composeRule.onNodeWithText("Reopen Plan").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Reopen this plan?").assertIsDisplayed()
        composeRule.onAllNodes(androidx.compose.ui.test.hasText("Reopen Plan"))[1].performClick()

        composeRule.waitForIdle()
        assertTrue(events.any { it is ReminderEvent.ReopenPlan && it.planId == completedPlan.id })
        composeRule.onNodeWithText("Complete Plan").assertIsDisplayed()
    }

    @Test
    fun richEditorToolbar_remainsVisibleAndPinnedWhileScrollingLong100ParagraphDocument() {
        val longBlocks = (1..100).map { i ->
            DocumentBlock.Paragraph(text = "Paragraph $i: Planning details and notes for the long document test.")
        }
        val serializedLongDoc = PlanDocumentSerializer.serialize(PlanDocument(longBlocks))
        val plan = Plan(id = "p-long", name = "Long Document Plan")
        val sec1 = PlanNoteSection(id = "sec-1", planId = plan.id, title = "Notes", content = serializedLongDoc, sortOrder = 0)
        val sec2 = PlanNoteSection(id = "sec-2", planId = plan.id, title = "Budget", content = "Second tab content", sortOrder = 1)

        composeRule.setContent {
            ReminderAppTheme {
                PlanDetailScreen(
                    planId = plan.id,
                    state = ReminderState(plans = listOf(plan), noteSections = listOf(sec1, sec2)),
                    onEvent = {},
                    onEditPlan = {},
                    onCreateTaskForPlan = {},
                    onBack = {}
                )
            }
        }

        composeRule.waitForIdle()
        // Toolbar is visible on initial load
        composeRule.onNodeWithContentDescription("Bold").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Italic").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Bullet List").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Numbered List").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Insert Link").assertIsDisplayed()

        // Scroll far downward through the 100-paragraph document
        val initialBoldTop = composeRule.onNodeWithContentDescription("Bold").getUnclippedBoundsInRoot().top.value
        repeat(8) {
            composeRule.onNodeWithTag("plan_detail_scroll").performTouchInput {
                swipeUp(startY = bottom * 0.75f, endY = top + 120f)
            }
            composeRule.waitForIdle()
        }

        // Toolbar MUST remain displayed and pinned near the top of the viewport (moved up from initialBoldTop)
        composeRule.onNodeWithContentDescription("Bold").assertIsDisplayed()
        val boldBounds = composeRule.onNodeWithContentDescription("Bold").getUnclippedBoundsInRoot()
        assertTrue(
            "Expected pinned Bold button to move up into upper viewport (initial=$initialBoldTop, afterScroll=${boldBounds.top.value})",
            boldBounds.top.value < initialBoldTop - 100f && boldBounds.top.value < 220f
        )

        // Formatting buttons remain clickable while scrolled
        composeRule.onNodeWithContentDescription("Bold").performClick()
        composeRule.onNodeWithContentDescription("Italic").performClick()
        composeRule.waitForIdle()

        // Scroll back to top of Plan Details and switch document tabs
        repeat(8) {
            composeRule.onNodeWithTag("plan_detail_scroll").performTouchInput {
                swipeDown(startY = top + 200f, endY = bottom * 0.85f)
            }
            composeRule.waitForIdle()
        }
        composeRule.onNodeWithText("Budget").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Bold").assertIsDisplayed()
    }

    @Test
    fun richEditor_actualFormattingLinkDialogAndImmediateUndoRedoMutateDocument() {
        val plan = Plan(id = "p-fmt", name = "Formatting Plan")
        val initialDoc = PlanDocument(
            blocks = listOf(DocumentBlock.Paragraph(text = "Alpha", runs = listOf(TextRun("Alpha"))))
        )
        val sec = PlanNoteSection(
            id = "sec-fmt",
            planId = plan.id,
            title = "Notes",
            content = PlanDocumentSerializer.serialize(initialDoc)
        )
        val savedContents = mutableListOf<String>()
        var uiState by mutableStateOf(ReminderState(plans = listOf(plan), noteSections = listOf(sec)))

        composeRule.setContent {
            ReminderAppTheme(darkTheme = true) {
                PlanDetailScreen(
                    planId = plan.id,
                    state = uiState,
                    onEvent = { ev ->
                        if (ev is ReminderEvent.UpdateNoteSection) {
                            savedContents.add(ev.section.content)
                            uiState = uiState.copy(
                                noteSections = uiState.noteSections.map {
                                    if (it.id == ev.section.id) ev.section else it
                                }
                            )
                            ev.onResult?.invoke(true)
                        }
                    },
                    onEditPlan = {},
                    onCreateTaskForPlan = {},
                    onBack = {}
                )
            }
        }

        composeRule.waitForIdle()

        // 1. Apply Bold, Italic, Bullet List, and Numbered List and verify toolbar toggle + persistence
        composeRule.onNodeWithContentDescription("Bold").assertIsDisplayed().performClick()
        composeRule.onNodeWithContentDescription("Italic").assertIsDisplayed().performClick()
        composeRule.onNodeWithContentDescription("Bullet List").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(350L)
        composeRule.waitForIdle()
        assertTrue(
            "Expected Bullet List mutation to persist as BulletListItem (saved=${savedContents.lastOrNull()})",
            savedContents.any { content ->
                PlanDocumentSerializer.deserialize(content).blocks.any { it is DocumentBlock.BulletListItem }
            }
        )

        composeRule.onNodeWithContentDescription("Numbered List").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(350L)
        composeRule.waitForIdle()
        assertTrue(
            "Expected Numbered List mutation to persist as NumberedListItem (saved=${savedContents.lastOrNull()})",
            savedContents.any { content ->
                PlanDocumentSerializer.deserialize(content).blocks.any { it is DocumentBlock.NumberedListItem }
            }
        )
        // Toggle off numbered list back to paragraph before hyperlink insertion
        composeRule.onNodeWithContentDescription("Numbered List").performClick()
        composeRule.waitForIdle()

        // 2. Open Insert Link dialog, cancel it (no change), then reopen and insert an actual hyperlink
        composeRule.onNodeWithContentDescription("Insert Link").performClick()
        composeRule.onNodeWithText("Insert Link").assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.waitForIdle()
        val countBeforeLink = savedContents.size

        composeRule.onNodeWithContentDescription("Insert Link").performClick()
        composeRule.onNodeWithText("URL").performTextReplacement("https://tskr.app")
        composeRule.onNodeWithText("Add").performClick()
        composeRule.waitForIdle()
        // Verify link is present in editor immediately after Add
        val linkNodesAfterAdd = composeRule.onAllNodes(
            androidx.compose.ui.test.hasText("tskr.app", substring = true)
        ).fetchSemanticsNodes()
        assertTrue(
            "Expected inserted link to appear in editor after Add (saved=${savedContents.lastOrNull()})",
            linkNodesAfterAdd.isNotEmpty()
        )

        // 3. Undo reverts link immediately in editor UI and persists the undone state after debounce
        composeRule.onNodeWithContentDescription("Undo").performScrollTo().assertIsEnabled().performClick()
        composeRule.waitForIdle()
        val linkNodesAfterUndo = composeRule.onAllNodes(
            androidx.compose.ui.test.hasText("tskr.app", substring = true)
        ).fetchSemanticsNodes()
        assertTrue(
            "Expected Undo to remove inserted link from editor UI",
            linkNodesAfterUndo.isEmpty()
        )
        composeRule.mainClock.advanceTimeBy(350L)
        composeRule.waitForIdle()
        assertTrue(
            "Expected undone state persisted without link URL (saved=${savedContents.lastOrNull()})",
            !savedContents.lastOrNull().orEmpty().contains("tskr.app")
        )

        // 4. Redo restores the hyperlink -> verify restored in editor UI and persisted after debounce
        composeRule.onNodeWithContentDescription("Redo").performScrollTo().assertIsEnabled().performClick()
        composeRule.waitForIdle()
        val linkNodesAfterRedo = composeRule.onAllNodes(
            androidx.compose.ui.test.hasText("tskr.app", substring = true)
        ).fetchSemanticsNodes()
        composeRule.mainClock.advanceTimeBy(400L)
        composeRule.waitForIdle()
        assertTrue(
            "Expected Redo to restore inserted link in editor UI (savedContents=$savedContents)",
            linkNodesAfterRedo.isNotEmpty()
        )

        val finalSerialized = savedContents.lastOrNull() ?: ""
        assertTrue(
            "Expected persisted note content after Redo to contain inserted link URL, saved=$finalSerialized",
            finalSerialized.contains("tskr.app")
        )
        val parsedFinal = PlanDocumentSerializer.deserialize(finalSerialized)
        val hasLinkRun = parsedFinal.blocks.any { blk ->
            when (blk) {
                is DocumentBlock.Paragraph -> blk.runs.any { it.linkUrl?.contains("tskr.app") == true }
                is DocumentBlock.BulletListItem -> blk.runs.any { it.linkUrl?.contains("tskr.app") == true }
                is DocumentBlock.NumberedListItem -> blk.runs.any { it.linkUrl?.contains("tskr.app") == true }
                else -> false
            }
        }
        assertTrue("Expected deserialized PlanDocument to preserve link run: $parsedFinal", hasLinkRun)
        assertTrue("Expected save count to increase after link + Undo/Redo cycle", savedContents.size > countBeforeLink)
    }
}
