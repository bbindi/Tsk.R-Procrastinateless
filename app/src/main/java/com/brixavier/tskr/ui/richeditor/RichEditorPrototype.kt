package com.brixavier.tskr.ui.richeditor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.brixavier.tskr.model.document.PlanDocument
import com.mohamedrejeb.richeditor.model.RichTextState
import com.mohamedrejeb.richeditor.model.rememberRichTextState
import com.mohamedrejeb.richeditor.ui.material3.RichTextEditor
import kotlinx.coroutines.delay

/**
 * Lightweight, bounded Undo/Redo history manager decoupled from Room persistence debounce.
 * Tracks editor snapshots immediately so Undo/Redo never lags behind autosave timing.
 */
@Stable
class RichEditorHistoryManager(
    val maxHistorySize: Int = 50
) {
    private val history = mutableStateListOf<String>()
    private var historyIndex by mutableIntStateOf(-1)
    private var isReplaying by mutableStateOf(false)

    val size: Int
        get() = history.size

    val currentIndex: Int
        get() = historyIndex

    val currentSnapshot: String?
        get() = history.getOrNull(historyIndex)

    val canUndo: Boolean
        get() = historyIndex > 0

    val canRedo: Boolean
        get() = historyIndex >= 0 && historyIndex < history.size - 1

    fun reset(initialSnapshot: String) {
        history.clear()
        history.add(initialSnapshot)
        historyIndex = 0
        isReplaying = false
    }

    fun record(snapshot: String): Boolean {
        if (isReplaying) {
            isReplaying = false
            return false
        }
        if (historyIndex < 0) {
            reset(snapshot)
            return false
        }
        if (history[historyIndex] == snapshot) {
            return false
        }
        while (history.size > historyIndex + 1) {
            history.removeAt(history.lastIndex)
        }
        history.add(snapshot)
        if (history.size > maxHistorySize) {
            history.removeAt(0)
        }
        historyIndex = history.size - 1
        return true
    }

    fun undo(liveSnapshot: String? = null): String? {
        if (liveSnapshot != null && historyIndex >= 0 && history[historyIndex] != liveSnapshot && !isReplaying) {
            record(liveSnapshot)
        }
        if (!canUndo) return null
        isReplaying = true
        historyIndex--
        return history[historyIndex]
    }

    fun redo(): String? {
        if (!canRedo) return null
        isReplaying = true
        historyIndex++
        return history[historyIndex]
    }
}

/**
 * State holder for a rich-text note section so the formatting toolbar can be pinned
 * independently of the scrolling document viewport without duplicating editor state.
 */
@Stable
class RichEditorController(
    val richTextState: RichTextState,
    val focusRequester: FocusRequester,
    maxHistorySize: Int = 50
) {
    val historyManager = RichEditorHistoryManager(maxHistorySize = maxHistorySize)
    internal var loadedSectionId by mutableStateOf<String?>(null)
    private var lastSubmittedHtml: String? = null

    val canUndo: Boolean
        get() = historyManager.canUndo

    val canRedo: Boolean
        get() = historyManager.canRedo

    fun loadSection(sectionId: String, document: PlanDocument, isPendingSave: Boolean = false) {
        if (loadedSectionId == sectionId) return
        val html = RichEditorAdapter.documentToHtml(document)
        richTextState.setHtml(html)
        historyManager.reset(html)
        lastSubmittedHtml = if (isPendingSave) null else html
        loadedSectionId = sectionId
    }

    /**
     * Immediately records the current editor snapshot into the Undo/Redo history
     * without running expensive HTML->PlanDocument->JSON serialization or Room writes.
     */
    fun syncHistoryImmediate() {
        if (loadedSectionId == null) return
        historyManager.record(richTextState.toHtml())
    }

    /**
     * Returns the current HTML if it differs from the last submitted persistence snapshot.
     * Note: Does not mutate Undo/Redo history (history is already kept up-to-date immediately).
     */
    fun consumePendingHtmlForSave(): String? {
        if (loadedSectionId == null) return null
        val html = richTextState.toHtml()
        return if (html != lastSubmittedHtml) {
            lastSubmittedHtml = html
            html
        } else {
            null
        }
    }

    fun markSaveFailed(failedHtml: String) {
        if (lastSubmittedHtml == failedHtml) {
            lastSubmittedHtml = null
        }
    }

    fun flushPendingChanges(onDocumentChanged: (PlanDocument) -> Unit) {
        val pendingHtml = consumePendingHtmlForSave() ?: return
        onDocumentChanged(RichEditorAdapter.htmlToDocument(pendingHtml))
    }

    fun flushPendingChangesWithTracking(
        onDocumentChanged: (PlanDocument, onSaveResult: (Boolean) -> Unit) -> Unit
    ) {
        val pendingHtml = consumePendingHtmlForSave() ?: return
        onDocumentChanged(RichEditorAdapter.htmlToDocument(pendingHtml)) { success ->
            if (!success) {
                markSaveFailed(pendingHtml)
            }
        }
    }

    fun undo() {
        val targetHtml = historyManager.undo(liveSnapshot = richTextState.toHtml()) ?: return
        richTextState.setHtml(targetHtml)
    }

    fun redo() {
        val targetHtml = historyManager.redo() ?: return
        richTextState.setHtml(targetHtml)
    }
}

/**
 * Computes the vertical offset (in pixels) for the single formatting toolbar overlay so it:
 * - sits naturally inside its inline slot above the editor when the slot is visible (y >= 0), and
 * - pins cleanly at y = 0 (directly beneath the TopAppBar) while scrolling through long documents.
 */
internal fun calculatePinnedToolbarOffsetPx(
    slotYInContentPx: Int,
    scrollOffsetPx: Int
): Int {
    val naturalY = slotYInContentPx - scrollOffsetPx
    return naturalY.coerceAtLeast(0)
}

@Composable
fun rememberRichEditorController(
    sectionId: String,
    document: PlanDocument,
    onDocumentChanged: (PlanDocument) -> Unit,
    onDocumentChangedWithResult: ((PlanDocument, (Boolean) -> Unit) -> Unit)? = null,
    isPendingSave: Boolean = false
): RichEditorController {
    val richTextState = rememberRichTextState()
    val focusRequester = remember { FocusRequester() }
    val controller = remember(sectionId) {
        RichEditorController(
            richTextState = richTextState,
            focusRequester = focusRequester
        )
    }
    val latestOnDocumentChanged by rememberUpdatedState(onDocumentChanged)
    val latestOnDocumentChangedWithResult by rememberUpdatedState(onDocumentChangedWithResult)
    val lifecycleOwner = LocalLifecycleOwner.current

    fun dispatchFlush() {
        val trackedCallback = latestOnDocumentChangedWithResult
        if (trackedCallback != null) {
            controller.flushPendingChangesWithTracking(trackedCallback)
        } else {
            controller.flushPendingChanges(latestOnDocumentChanged)
        }
    }

    LaunchedEffect(sectionId, document) {
        controller.loadSection(sectionId, document, isPendingSave = isPendingSave)
    }

    // Immediate Undo/Redo history tracking (decoupled from 250ms persistence debounce)
    LaunchedEffect(sectionId, richTextState.annotatedString) {
        if (controller.loadedSectionId == sectionId) {
            controller.syncHistoryImmediate()
        }
    }

    // Debounced autosave avoids expensive HTML/JSON serialization on every keystroke in 100+ paragraph docs
    LaunchedEffect(sectionId, richTextState.annotatedString) {
        if (controller.loadedSectionId == sectionId) {
            delay(250L)
            dispatchFlush()
        }
    }

    // Lifecycle-aware flush on ON_PAUSE / ON_STOP (backgrounding) and onDispose (tab switch / navigation)
    DisposableEffect(sectionId, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                dispatchFlush()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            dispatchFlush()
        }
    }

    return controller
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RichEditorPrototype(
    document: PlanDocument,
    onDocumentChanged: (PlanDocument) -> Unit,
    modifier: Modifier = Modifier,
    sectionId: String = ""
) {
    val controller = rememberRichEditorController(
        sectionId = sectionId,
        document = document,
        onDocumentChanged = onDocumentChanged
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(8.dp))
            .padding(8.dp)
    ) {
        RichEditorToolbar(
            state = controller.richTextState,
            canUndo = controller.canUndo,
            canRedo = controller.canRedo,
            onUndo = { controller.undo() },
            onRedo = { controller.redo() },
            onRequestEditorFocus = {
                try {
                    controller.focusRequester.requestFocus()
                } catch (_: Exception) {
                    // Ignore if editor is not attached
                }
            }
        )

        Spacer(modifier = Modifier.height(8.dp))

        RichEditorContent(
            controller = controller,
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RichEditorContent(
    controller: RichEditorController,
    modifier: Modifier = Modifier
) {
    RichTextEditor(
        state = controller.richTextState,
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 140.dp)
            .focusRequester(controller.focusRequester)
    )
}

@Composable
fun RichEditorToolbar(
    state: RichTextState,
    canUndo: Boolean,
    canRedo: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    modifier: Modifier = Modifier,
    isPinned: Boolean = false,
    onRequestEditorFocus: () -> Unit = {}
) {
    var showLinkDialog by remember { mutableStateOf(false) }
    var capturedSelectedText by remember { mutableStateOf("") }
    val toolbarScrollState = rememberScrollState()

    val isBoldActive = state.currentSpanStyle.fontWeight == FontWeight.Bold
    val isItalicActive = state.currentSpanStyle.fontStyle == FontStyle.Italic
    val isBulletActive = state.isUnorderedList
    val isNumberedActive = state.isOrderedList
    val isLinkActive = state.isLink

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = if (isPinned) RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp) else RoundedCornerShape(10.dp),
        color = if (isPinned) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceVariant,
        tonalElevation = if (isPinned) 4.dp else 0.dp,
        shadowElevation = if (isPinned) 4.dp else 0.dp,
        border = if (isPinned) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)) else null
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(toolbarScrollState)
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Bold
            IconButton(
                onClick = { state.toggleSpanStyle(SpanStyle(fontWeight = FontWeight.Bold)) },
                modifier = Modifier.semantics { selected = isBoldActive },
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = if (isBoldActive) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                    contentColor = if (isBoldActive) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                )
            ) {
                Icon(Icons.Default.FormatBold, contentDescription = "Bold")
            }

            // Italic
            IconButton(
                onClick = { state.toggleSpanStyle(SpanStyle(fontStyle = FontStyle.Italic)) },
                modifier = Modifier.semantics { selected = isItalicActive },
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = if (isItalicActive) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                    contentColor = if (isItalicActive) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                )
            ) {
                Icon(Icons.Default.FormatItalic, contentDescription = "Italic")
            }

            VerticalDivider(
                modifier = Modifier
                    .height(24.dp)
                    .padding(horizontal = 4.dp),
                color = MaterialTheme.colorScheme.outlineVariant
            )

            // Bullet List
            IconButton(
                onClick = { state.toggleUnorderedList() },
                modifier = Modifier.semantics { selected = isBulletActive },
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = if (isBulletActive) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                    contentColor = if (isBulletActive) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                )
            ) {
                Icon(Icons.Default.FormatListBulleted, contentDescription = "Bullet List")
            }

            // Numbered List
            IconButton(
                onClick = { state.toggleOrderedList() },
                modifier = Modifier.semantics { selected = isNumberedActive },
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = if (isNumberedActive) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                    contentColor = if (isNumberedActive) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                )
            ) {
                Icon(Icons.Default.FormatListNumbered, contentDescription = "Numbered List")
            }

            VerticalDivider(
                modifier = Modifier
                    .height(24.dp)
                    .padding(horizontal = 4.dp),
                color = MaterialTheme.colorScheme.outlineVariant
            )

            // Link
            IconButton(
                onClick = {
                    val selMin = state.selection.min.coerceIn(0, state.annotatedString.length)
                    val selMax = state.selection.max.coerceIn(0, state.annotatedString.length)
                    capturedSelectedText = if (selMax > selMin) {
                        state.annotatedString.substring(selMin, selMax)
                    } else {
                        ""
                    }
                    showLinkDialog = true
                },
                modifier = Modifier.semantics { selected = isLinkActive },
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = if (isLinkActive) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                    contentColor = if (isLinkActive) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                )
            ) {
                Icon(Icons.Default.Link, contentDescription = "Insert Link")
            }

            VerticalDivider(
                modifier = Modifier
                    .height(24.dp)
                    .padding(horizontal = 4.dp),
                color = MaterialTheme.colorScheme.outlineVariant
            )

            // Undo
            IconButton(
                onClick = onUndo,
                enabled = canUndo
            ) {
                Icon(Icons.Default.Undo, contentDescription = "Undo")
            }

            // Redo
            IconButton(
                onClick = onRedo,
                enabled = canRedo
            ) {
                Icon(Icons.Default.Redo, contentDescription = "Redo")
            }
        }
    }

    if (showLinkDialog) {
        var url by remember { mutableStateOf("https://") }
        AlertDialog(
            onDismissRequest = {
                showLinkDialog = false
                onRequestEditorFocus()
            },
            title = { Text("Insert Link") },
            text = {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    val trimmedUrl = url.trim()
                    if (trimmedUrl.isNotBlank()) {
                        val textToLink = capturedSelectedText.ifEmpty { trimmedUrl }
                        state.addLink(
                            text = textToLink,
                            url = trimmedUrl
                        )
                    }
                    showLinkDialog = false
                    onRequestEditorFocus()
                }) {
                    Text("Add")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showLinkDialog = false
                    onRequestEditorFocus()
                }) {
                    Text("Cancel")
                }
            }
        )
    }
}
